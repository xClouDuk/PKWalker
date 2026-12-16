package com.pkwalker.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.shop.PkShopCatalog
import com.pkwalker.shared.shop.PkShopCategory
import com.pkwalker.shared.shop.PkShopOffer
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun PkShopScreen(
    state: CompanionState,
    onBuyOffer: (PkShopOffer) -> Unit,
    onBuyAstralBeacon: () -> Unit,
    onGoToBox: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(PkShopCategory.HELD_ITEMS) }
    var confirmBeaconPurchase by remember { mutableStateOf(false) }
    var clockNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            clockNowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val epochDay = remember(clockNowMs) { LocalDate.now().toEpochDay() }
    val refreshText = remember(clockNowMs) {
        val now = LocalDateTime.now()
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
        val rem = Duration.between(now, nextMidnight)
        val hrs = rem.toHours()
        val mins = rem.toMinutes() % 60
        "Refreshes in ${hrs}h ${mins}m"
    }
    val stockByCategory = remember(epochDay, state.pkShopUserSalt) {
        PkShopCatalog.dailyStockFor(epochDay, state.pkShopUserSalt)
    }
    val bagQuantities = remember(state.bagItems) {
        state.bagItems.associate { it.name.lowercase() to it.quantity }
    }
    val session = state.watchSession
    val activeCourse = remember(session.courseId, state.selectedCourseId) {
        CourseCatalog.findById(session.courseId.ifBlank { state.selectedCourseId })
    }
    val maxVisitors = PkWalkerEngine.maxVisitorsFor(session)
    val visitorBagFull = session.caughtVisitors.size >= maxVisitors
    val hasActivePartner = session.activePokemon != null

    val offers = stockByCategory[selectedCategory].orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storefront,
                                contentDescription = "PKShop",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Column {
                                Text(
                                    text = "PKShop • Daily Market",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "10 rotating offers per category daily • $refreshText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${session.watts}W",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PkShopCategory.entries.forEach { cat ->
                    val count = stockByCategory[cat]?.size ?: 0
                    val label = if (cat == PkShopCategory.SPECIAL) cat.label else "${cat.label} ($count)"
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (selectedCategory == PkShopCategory.SPECIAL) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    border = BorderStroke(1.5.dp, Color(0xFFFFB300))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = PkShopCatalog.ASTRAL_BEACON_NAME,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Current Zone: ${activeCourse.name} (${activeCourse.weatherBonusType.name})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                color = Color(0xFFFFB300).copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS}W",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFE65100)
                                )
                            }
                        }

                        Text(
                            text = "Activates a rare dimensional resonance in ${activeCourse.name}, immediately spawning a Legendary or Mythical encounter on your Handheld Walker (re-buyable anytime!).",
                            style = MaterialTheme.typography.bodySmall
                        )

                        if (!hasActivePartner) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Send a companion on a stroll first so they can encounter the visitor!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onGoToBox) { Text("Box") }
                                }
                            }
                        } else if (visitorBagFull) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Visitor slots are full (${session.caughtVisitors.size}/$maxVisitors). Return your stroll first.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            enabled = hasActivePartner &&
                                !visitorBagFull &&
                                session.watts >= PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS,
                            onClick = { confirmBeaconPurchase = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (session.watts >= PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS) {
                                    "Activate Astral Beacon (${PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS}W)"
                                } else {
                                    "Need ${PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS}W (Have ${session.watts}W)"
                                }
                            )
                        }
                    }
                }
            }
        } else {
            items(offers, key = { "${it.category.name}_${it.itemName}" }) { offer ->
                val ownedQty = bagQuantities[offer.itemName.lowercase()] ?: 0
                val canAfford = session.watts >= offer.priceWatts
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = offer.itemName,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (offer.badgeText.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = offer.badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = offer.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (ownedQty > 0) {
                                Text(
                                    text = "In Bag: x$ownedQty",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = canAfford,
                            onClick = { onBuyOffer(offer) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("${offer.priceWatts}W", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (confirmBeaconPurchase) {
        AlertDialog(
            onDismissRequest = { confirmBeaconPurchase = false },
            title = { Text("Activate Astral Beacon?") },
            text = {
                Text(
                    text = "Spend ${PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS}W to summon a Legendary or Mythical encounter in ${activeCourse.name} right now?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(onClick = {
                    confirmBeaconPurchase = false
                    onBuyAstralBeacon()
                }) {
                    Text("Summon (${PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS}W)")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBeaconPurchase = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
