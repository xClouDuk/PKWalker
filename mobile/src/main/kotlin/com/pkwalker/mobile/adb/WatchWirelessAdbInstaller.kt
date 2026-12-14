package com.pkwalker.mobile.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.conscrypt.Conscrypt
import java.io.ByteArrayInputStream
import java.io.File
import java.math.BigInteger
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class AdbDiscoveredEndpoint(
    val host: String,
    val port: Int,
    val serviceName: String,
    val isPairing: Boolean
)

/**
 * Persistent Wireless ADB connection manager storing an RSA-2048 + X.509 identity keypair
 * inside `<filesDir>/adb_keys/` so a paired Pixel Watch / Galaxy Watch stays paired across
 * PKWalker phone updates.
 */
class PkWalkerAdbConnectionManager private constructor(context: Context) : AbsAdbConnectionManager() {

    private val appContext = context.applicationContext
    private val keyPairCert: Pair<PrivateKey, Certificate> by lazy { loadOrCreateIdentity(appContext) }

    init {
        api = Build.VERSION.SDK_INT
    }

    override fun getPrivateKey(): PrivateKey = keyPairCert.first

    override fun getCertificate(): Certificate = keyPairCert.second

    override fun getDeviceName(): String = "PKWalkerPhone"

    companion object {
        @Volatile
        private var instance: PkWalkerAdbConnectionManager? = null

        @Volatile
        private var conscryptInstalled = false

        fun getInstance(context: Context): PkWalkerAdbConnectionManager {
            if (!conscryptInstalled) {
                synchronized(this) {
                    if (!conscryptInstalled) {
                        runCatching {
                            if (Security.getProvider("Conscrypt") == null) {
                                Security.insertProviderAt(Conscrypt.newProvider(), 1)
                            }
                        }
                        conscryptInstalled = true
                    }
                }
            }
            return instance ?: synchronized(this) {
                instance ?: PkWalkerAdbConnectionManager(context).also { instance = it }
            }
        }

        private fun loadOrCreateIdentity(context: Context): Pair<PrivateKey, Certificate> {
            val dir = File(context.filesDir, "adb_keys").apply { mkdirs() }
            val keyFile = File(dir, "adb_key.pk8")
            val certFile = File(dir, "adb_cert.der")

            if (keyFile.exists() && certFile.exists()) {
                val loaded = runCatching {
                    val keyBytes = keyFile.readBytes()
                    val certBytes = certFile.readBytes()
                    val privateKey = KeyFactory.getInstance("RSA")
                        .generatePrivate(PKCS8EncodedKeySpec(keyBytes))
                    val cert = CertificateFactory.getInstance("X.509")
                        .generateCertificate(ByteArrayInputStream(certBytes))
                    privateKey to cert
                }.getOrNull()
                if (loaded != null) return loaded
            }

            val gen = KeyPairGenerator.getInstance("RSA").apply { initialize(2048, SecureRandom()) }
            val keyPair = gen.generateKeyPair()
            val now = System.currentTimeMillis()
            val notBefore = Date(now - 24L * 3600_000L)
            val notAfter = Date(now + 25L * 365L * 24L * 3600_000L)
            val subject = X500Name("CN=PKWalker")
            val serial = BigInteger(64, SecureRandom()).abs().max(BigInteger.ONE)

            val builder = JcaX509v3CertificateBuilder(
                subject,
                serial,
                notBefore,
                notAfter,
                subject,
                keyPair.public
            )
            val signer = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
            val holder = builder.build(signer)
            val cert = JcaX509CertificateConverter().getCertificate(holder)

            keyFile.writeBytes(keyPair.private.encoded)
            certFile.writeBytes(cert.encoded)
            return keyPair.private to cert
        }
    }
}

/**
 * Discovers & pushes bundled Watch Face / Watch App APKs directly over Android 11+
 * Wireless Debugging (TLS) with zero PC required and strict per-step timeouts.
 */
object WatchWirelessAdbInstaller {

    private const val SERVICE_CONNECT = "_adb-tls-connect._tcp."
    private const val SERVICE_PAIRING = "_adb-tls-pairing._tcp."

    private fun localPhoneIpv4Addresses(): Set<String> = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .mapNotNull { it.hostAddress }
            .toSet()
    }.getOrDefault(emptySet())

    @Suppress("DEPRECATION")
    fun discoverWatchEndpoints(
        context: Context,
        onDiscovered: (AdbDiscoveredEndpoint) -> Unit
    ): () -> Unit {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            ?: return {}
        val wifiLock = runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wm?.createMulticastLock("pkwalker_adb_mdns")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        val localIps = localPhoneIpv4Addresses()
        val stopped = AtomicBoolean(false)
        val resolving = AtomicBoolean(false)
        val pendingQueue = ConcurrentLinkedQueue<Pair<NsdServiceInfo, Boolean>>()

        fun drainQueue() {
            if (stopped.get() || !resolving.compareAndSet(false, true)) return
            val next = pendingQueue.poll()
            if (next == null) {
                resolving.set(false)
                return
            }
            val (serviceInfo, isPairing) = next
            runCatching {
                nsdManager.resolveService(
                    serviceInfo,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                            resolving.set(false)
                            drainQueue()
                        }

                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            val host = resolved.host?.hostAddress.orEmpty()
                            val port = resolved.port
                            if (!stopped.get() && host.isNotBlank() && port > 0 && host !in localIps) {
                                onDiscovered(
                                    AdbDiscoveredEndpoint(
                                        host = host,
                                        port = port,
                                        serviceName = resolved.serviceName.orEmpty(),
                                        isPairing = isPairing
                                    )
                                )
                            }
                            resolving.set(false)
                            drainQueue()
                        }
                    }
                )
            }.onFailure {
                resolving.set(false)
                drainQueue()
            }
        }

        fun makeDiscoveryListener(isPairing: Boolean) = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (stopped.get()) return
                pendingQueue.offer(serviceInfo to isPairing)
                drainQueue()
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }
        }

        val connectListener = makeDiscoveryListener(isPairing = false)
        val pairingListener = makeDiscoveryListener(isPairing = true)

        runCatching {
            nsdManager.discoverServices(SERVICE_CONNECT, NsdManager.PROTOCOL_DNS_SD, connectListener)
        }
        runCatching {
            nsdManager.discoverServices(SERVICE_PAIRING, NsdManager.PROTOCOL_DNS_SD, pairingListener)
        }

        return {
            if (stopped.compareAndSet(false, true)) {
                pendingQueue.clear()
                runCatching { nsdManager.stopServiceDiscovery(connectListener) }
                runCatching { nsdManager.stopServiceDiscovery(pairingListener) }
                runCatching { if (wifiLock?.isHeld == true) wifiLock.release() }
            }
        }
    }

    suspend fun pairWatch(
        context: Context,
        host: String,
        pairingPort: Int,
        pairingCode: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanHost = host.trim()
            val cleanCode = pairingCode.trim()
            require(cleanHost.isNotEmpty()) { "Enter your watch Wi-Fi IP address." }
            require(pairingPort in 1..65535) { "Enter a valid pairing port (1–65535)." }
            require(cleanCode.length == 6 && cleanCode.all { it.isDigit() }) {
                "Enter the 6-digit pairing code shown on your watch."
            }

            withTimeout(25_000L) {
                val manager = PkWalkerAdbConnectionManager.getInstance(context)
                val ok = manager.pair(cleanHost, pairingPort, cleanCode)
                check(ok) {
                    "Pairing was rejected by the watch. Double-check the IP, pairing port, and 6-digit code."
                }
            }
        }
    }

    suspend fun installApksOverWirelessAdb(
        context: Context,
        host: String,
        connectPort: Int,
        apks: List<Pair<String, File>>,
        onProgress: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter your watch Wi-Fi IP address."))
        if (connectPort !in 1..65535) return@withContext Result.failure(IllegalArgumentException("Enter a valid Wireless debugging port (1–65535)."))
        if (apks.isEmpty()) return@withContext Result.failure(IllegalArgumentException("No APKs to install."))

        val manager = PkWalkerAdbConnectionManager.getInstance(context)
        runCatching {
            onProgress("Connecting to $cleanHost:$connectPort over Wireless ADB...")
            withTimeout(20_000L) {
                val connected = manager.connect(cleanHost, connectPort)
                check(connected) {
                    "Could not connect to $cleanHost:$connectPort. Ensure Wireless debugging is ON and this phone has paired once."
                }
            }

            val watchSdk = runCatching {
                withTimeout(5_000L) {
                    manager.openStream("exec:getprop ro.build.version.sdk").use { s ->
                        s.openInputStream().bufferedReader(Charsets.UTF_8).readText().trim().toIntOrNull()
                    }
                }
            }.getOrNull()

            val effectiveApks = if (watchSdk != null && watchSdk < 33) {
                apks.filterNot { (label, _) -> label.contains("Watch Face", ignoreCase = true) }
            } else {
                apks
            }

            val summaries = mutableListOf<String>()
            val totalFiles = effectiveApks.size
            val completedFiles = AtomicInteger(0)

            effectiveApks.forEach { (label, file) ->
                val idx = completedFiles.incrementAndGet()
                val size = file.length()
                require(file.exists() && size > 0L) { "$label APK file is missing or empty." }

                onProgress("[$idx/$totalFiles] Streaming $label (${size / 1024} KB)...")
                val outputText = withTimeout(120_000L) {
                    val stream = manager.openStream("exec:cmd package install -r -S $size")
                    stream.use { s ->
                        s.openOutputStream().use { out ->
                            val buf = ByteArray(32 * 1024)
                            var sent = 0L
                            var lastPct = -10
                            file.inputStream().use { input ->
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    out.write(buf, 0, read)
                                    sent += read
                                    val pct = ((sent * 100L) / size).toInt().coerceIn(0, 100)
                                    if (pct >= lastPct + 20 || pct == 100) {
                                        lastPct = pct
                                        onProgress("[$idx/$totalFiles] Installing $label... $pct%")
                                    }
                                }
                            }
                            out.flush()
                        }
                        onProgress("[$idx/$totalFiles] Finalizing $label install on watch...")
                        s.openInputStream().bufferedReader(Charsets.UTF_8).readText().trim()
                    }
                }
                check(outputText.contains("Success", ignoreCase = true)) {
                    "$label install failed: ${outputText.ifBlank { "No response from package manager" }}"
                }
                summaries += "$label: Success"
            }
            if (watchSdk != null && watchSdk < 33) {
                summaries += "Wear OS 3 (API $watchSdk): built-in Legacy Watch Face enabled"
            }

            summaries.joinToString(" • ")
        }.also {
            runCatching { manager.disconnect() }
        }
    }
}
