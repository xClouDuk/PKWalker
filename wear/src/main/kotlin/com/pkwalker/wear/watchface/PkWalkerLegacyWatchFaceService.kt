package com.pkwalker.wear.watchface

import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.BatteryManager
import android.text.format.DateFormat
import android.view.SurfaceHolder
import androidx.wear.watchface.CanvasType
import androidx.wear.watchface.ComplicationSlot
import androidx.wear.watchface.ComplicationSlotsManager
import androidx.wear.watchface.DrawMode
import androidx.wear.watchface.Renderer
import androidx.wear.watchface.TapEvent
import androidx.wear.watchface.TapType
import androidx.wear.watchface.WatchFace
import androidx.wear.watchface.WatchFaceService
import androidx.wear.watchface.WatchFaceType
import androidx.wear.watchface.WatchState
import androidx.wear.watchface.style.CurrentUserStyleRepository
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.graphics.PixelSpriteRenderer
import com.pkwalker.wear.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import kotlin.math.sin

/**
 * Legacy Jetpack WatchFaceService enabled ONLY on Wear OS 3 (API 30–32 via `values/bools.xml`),
 * while Wear OS 4+ (API 33+) uses the WFF `:watchface` APK cleanly without duplicate picker items.
 */
class PkWalkerLegacyWatchFaceService : WatchFaceService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var latestSession: StrollSession = StrollSession()

    @Volatile
    private var lastBounds: Rect = Rect(0, 0, 450, 450)

    private var cachedKey: SpriteCacheKey? = null
    private var cachedActiveBitmap: Bitmap? = null
    private var cachedAmbientBitmap: Bitmap? = null

    private data class SpriteCacheKey(
        val speciesId: Int?,
        val formId: Int?,
        val isShiny: Boolean?,
        val theme: DisplayTheme,
        val spriteRevision: Int
    )

    override fun onCreate() {
        super.onCreate()
        val repository = WearSessionRepository(applicationContext)
        serviceScope.launch {
            repository.sessionFlow.collectLatest { session ->
                latestSession = session
                ensureSpriteBitmaps(session)
            }
        }
        serviceScope.launch {
            PixelSpriteRenderer.spriteRevisionFlow.collectLatest {
                ensureSpriteBitmaps(latestSession)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureSpriteBitmaps(session: StrollSession) {
        val partner = session.activePokemon
        val key = SpriteCacheKey(
            speciesId = partner?.speciesId,
            formId = partner?.formId,
            isShiny = partner?.isShiny,
            theme = session.theme,
            spriteRevision = PixelSpriteRenderer.spriteRevisionFlow.value
        )
        if (key == cachedKey && cachedActiveBitmap != null && cachedAmbientBitmap != null) return

        cachedActiveBitmap = PixelSpriteRenderer.renderPokemonBitmap(
            context = applicationContext,
            pokemon = partner,
            theme = session.theme,
            mood = session.mood,
            outputSizePx = 160,
            ambientMode = false,
            showMoodBadge = false
        )
        cachedAmbientBitmap = PixelSpriteRenderer.renderPokemonBitmap(
            context = applicationContext,
            pokemon = partner,
            theme = session.theme,
            mood = session.mood,
            outputSizePx = 160,
            ambientMode = true,
            showMoodBadge = false
        )
        cachedKey = key
    }

    private fun readBatteryPercent(): Int {
        val batteryIntent = applicationContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
    }

    private fun launchAppRoute(routeName: String) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_ROUTE, routeName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { applicationContext.startActivity(intent) }
    }

    override suspend fun createWatchFace(
        surfaceHolder: SurfaceHolder,
        watchState: WatchState,
        complicationSlotsManager: ComplicationSlotsManager,
        currentUserStyleRepository: CurrentUserStyleRepository
    ): WatchFace {
        val renderer = PkWalkerLegacyRenderer(
            surfaceHolder = surfaceHolder,
            currentUserStyleRepository = currentUserStyleRepository,
            watchState = watchState
        )
        return WatchFace(WatchFaceType.DIGITAL, renderer).apply {
            setTapListener(object : WatchFace.TapListener {
                override fun onTapEvent(
                    tapType: Int,
                    tapEvent: TapEvent,
                    complicationSlot: ComplicationSlot?
                ) {
                    if (tapType != TapType.UP) return
                    val bounds = lastBounds
                    val w = bounds.width().coerceAtLeast(1).toFloat()
                    val h = bounds.height().coerceAtLeast(1).toFloat()
                    val nx = (tapEvent.xPos - bounds.left) / w
                    val ny = (tapEvent.yPos - bounds.top) / h

                    val route = when {
                        ny >= 0.67f && nx < 0.39f -> "RADAR"
                        ny >= 0.67f && nx in 0.39f..0.61f -> "BAG"
                        ny >= 0.67f && nx > 0.61f -> "DOWSING"
                        ny in 0.17f..0.66f && nx in 0.14f..0.86f -> "HOME"
                        else -> null
                    }
                    if (route != null) {
                        launchAppRoute(route)
                    }
                }
            })
        }
    }

    private class EmptySharedAssets : Renderer.SharedAssets {
        override fun onDestroy() = Unit
    }

    private inner class PkWalkerLegacyRenderer(
        surfaceHolder: SurfaceHolder,
        currentUserStyleRepository: CurrentUserStyleRepository,
        watchState: WatchState
    ) : Renderer.CanvasRenderer2<EmptySharedAssets>(
        surfaceHolder = surfaceHolder,
        currentUserStyleRepository = currentUserStyleRepository,
        watchState = watchState,
        canvasType = CanvasType.HARDWARE,
        interactiveDrawModeUpdateDelayMillis = 160L,
        clearWithBackgroundTintBeforeRenderingHighlightLayer = false
    ) {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val spritePaint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }
        private val rectF = RectF()

        override suspend fun createSharedAssets(): EmptySharedAssets = EmptySharedAssets()

        override fun renderHighlightLayer(
            canvas: Canvas,
            bounds: Rect,
            zonedDateTime: ZonedDateTime,
            sharedAssets: EmptySharedAssets
        ) = Unit

        override fun render(
            canvas: Canvas,
            bounds: Rect,
            zonedDateTime: ZonedDateTime,
            sharedAssets: EmptySharedAssets
        ) {
            lastBounds = Rect(bounds)
            val session = latestSession
            if (cachedActiveBitmap == null || cachedAmbientBitmap == null) {
                ensureSpriteBitmaps(session)
            }

            val isAmbient = renderParameters.drawMode == DrawMode.AMBIENT
            val scale = minOf(bounds.width(), bounds.height()) / 450f
            fun sx(v: Float) = bounds.left + (bounds.width() - 450f * scale) / 2f + v * scale
            fun sy(v: Float) = bounds.top + (bounds.height() - 450f * scale) / 2f + v * scale

            canvas.drawColor(Color.BLACK)

            val is24Hour = DateFormat.is24HourFormat(applicationContext)
            val hour = if (is24Hour) {
                zonedDateTime.hour
            } else {
                val h12 = zonedDateTime.hour % 12
                if (h12 == 0) 12 else h12
            }
            val timeStr = String.format("%02d:%02d", hour, zonedDateTime.minute)
            val batteryPct = readBatteryPercent()
            val stepCount = if (session.showDailyStepsOnWatchFace) session.totalStepsToday else session.stepsThisStroll
            val stepsText = "$stepCount STP"
            val wattsText = "${session.watts}W"
            val weatherText = TemperatureFormatter.formatBadge(session.weather, session.temperatureUnit)

            if (isAmbient) {
                val minute = zonedDateTime.minute
                val shiftX = (((minute % 5) - 2) * 3) * scale
                val shiftY = ((((minute / 5) % 3) - 1) * 3) * scale

                textPaint.color = Color.parseColor("#FFE8F5E9")
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 44f * scale
                canvas.drawText(timeStr, sx(225f) + shiftX, sy(88f) + shiftY, textPaint)

                textPaint.color = Color.parseColor("#FFB0BEC5")
                textPaint.textSize = 18f * scale
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("BAT $batteryPct%", sx(92f) + shiftX, sy(122f) + shiftY, textPaint)
                textPaint.textAlign = Paint.Align.RIGHT
                if (session.weather.enabled) {
                    canvas.drawText(weatherText, sx(358f) + shiftX, sy(122f) + shiftY, textPaint)
                }

                cachedAmbientBitmap?.let { bmp ->
                    val half = 47f * scale
                    val cx = sx(225f) + shiftX
                    val cy = sy(187f) + shiftY
                    rectF.set(cx - half, cy - half, cx + half, cy + half)
                    canvas.drawBitmap(bmp, null, rectF, spritePaint)
                }

                textPaint.textSize = 19f * scale
                textPaint.color = Color.parseColor("#FFE8F5E9")
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(stepsText, sx(92f) + shiftX, sy(274f) + shiftY, textPaint)

                textPaint.color = Color.parseColor("#FFA5D6A7")
                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(wattsText, sx(358f) + shiftX, sy(274f) + shiftY, textPaint)

                textPaint.color = Color.parseColor("#FF607D8B")
                textPaint.textSize = 13f * scale
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("PKWALKER", sx(225f) + shiftX, sy(318f) + shiftY, textPaint)
                return
            }

            val isLcd = session.theme == DisplayTheme.LCD_MONOCHROME

            if (isLcd) {
                fillPaint.color = Color.parseColor("#FF306230")
                canvas.drawOval(sx(0f), sy(0f), sx(450f), sy(450f), fillPaint)
            } else {
                fillPaint.color = Color.parseColor("#FFF4F4F4")
                canvas.drawOval(sx(0f), sy(0f), sx(450f), sy(450f), fillPaint)

                fillPaint.color = Color.parseColor("#FFE53935")
                rectF.set(sx(0f), sy(0f), sx(450f), sy(450f))
                canvas.drawArc(rectF, 180f, 180f, true, fillPaint)

                fillPaint.color = Color.parseColor("#FF1B1E23")
                canvas.drawRect(sx(0f), sy(206f), sx(450f), sy(240f), fillPaint)
            }

            // Clock in top dome
            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 40f * scale
            canvas.drawText(timeStr, sx(225f), sy(64f), textPaint)

            // Bezel + LCD viewport
            fillPaint.color = if (isLcd) Color.parseColor("#FF0F380F") else Color.parseColor("#FF111315")
            rectF.set(sx(68f), sy(80f), sx(382f), sy(294f))
            canvas.drawRoundRect(rectF, 22f * scale, 22f * scale, fillPaint)

            fillPaint.color = if (isLcd) Color.parseColor("#FF9BBC0F") else Color.parseColor("#FFD0D4C2")
            rectF.set(sx(78f), sy(90f), sx(372f), sy(284f))
            canvas.drawRoundRect(rectF, 14f * scale, 14f * scale, fillPaint)

            fillPaint.color = if (isLcd) Color.parseColor("#FF8BAC0F") else Color.parseColor("#FFA8AE9A")
            canvas.drawRect(sx(88f), sy(130f), sx(362f), sy(132f), fillPaint)
            canvas.drawRect(sx(88f), sy(242f), sx(362f), sy(244f), fillPaint)

            // Top LCD bar: battery + weather
            textPaint.color = Color.parseColor("#FF1B1F1B")
            textPaint.textSize = 18f * scale
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("BAT $batteryPct%", sx(92f), sy(120f), textPaint)

            textPaint.color = if (session.weather.enabled) Color.parseColor("#FF2F3B2F") else Color.parseColor("#FF4E5B4E")
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(weatherText, sx(358f), sy(120f), textPaint)

            // Center bouncing companion sprite
            cachedActiveBitmap?.let { bmp ->
                val tSec = System.currentTimeMillis() / 1000.0
                val hop = sin(tSec * 5.5) * sin(tSec * 5.5) * 8.0 * scale
                val sway = sin(tSec * 1.4) * 6.0 * scale
                val half = 44f * scale
                val cx = (sx(225f) + sway.toFloat())
                val cy = (sy(188f) - hop.toFloat())
                rectF.set(cx - half, cy - half, cx + half, cy + half)
                canvas.drawBitmap(bmp, null, rectF, spritePaint)
            }

            // Bottom LCD bar: steps + Watts
            textPaint.color = Color.parseColor("#FF1B1F1B")
            textPaint.textSize = 19f * scale
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(stepsText, sx(92f), sy(271f), textPaint)
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(wattsText, sx(358f), sy(271f), textPaint)

            // 3 physical-style quick buttons
            drawButton(canvas, sx(128f), sy(344f), 32f * scale, "◀", "RDR", isLcd, highlight = false, scale = scale)
            drawButton(canvas, sx(225f), sy(360f), 38f * scale, "●", "BAG", isLcd, highlight = true, scale = scale)
            drawButton(canvas, sx(322f), sy(344f), 32f * scale, "▶", "DWS", isLcd, highlight = false, scale = scale)
        }

        private fun drawButton(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            radius: Float,
            glyph: String,
            label: String,
            isLcd: Boolean,
            highlight: Boolean,
            scale: Float
        ) {
            fillPaint.color = if (isLcd) Color.parseColor("#FF8BAC0F") else Color.parseColor("#FFECEFF1")
            canvas.drawCircle(cx, cy, radius, fillPaint)

            strokePaint.color = if (isLcd) Color.parseColor("#FF0F380F") else Color.parseColor("#FFB0BEC5")
            strokePaint.strokeWidth = 3f * scale
            canvas.drawCircle(cx, cy, radius, strokePaint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = when {
                isLcd -> Color.parseColor("#FF0F380F")
                highlight -> Color.parseColor("#FFD32F2F")
                else -> Color.parseColor("#FF37474F")
            }
            textPaint.textSize = (if (highlight) 22f else 19f) * scale
            canvas.drawText(glyph, cx, cy + 4f * scale, textPaint)

            textPaint.color = if (isLcd) Color.parseColor("#FF0F380F") else Color.parseColor("#FF455A64")
            textPaint.textSize = 11f * scale
            canvas.drawText(label, cx, cy + radius * 0.65f, textPaint)
        }
    }
}
