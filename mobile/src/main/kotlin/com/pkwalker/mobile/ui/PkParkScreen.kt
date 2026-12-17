package com.pkwalker.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pkwalker.mobile.data.CompanionState
import com.pkwalker.shared.model.WalkerPokemon
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private data class ParkHabitat(
    val id: String,
    val label: String,
    val grassPrimary: Color,
    val grassAlt: Color,
    val treeOuter: Color,
    val treeInner: Color,
    val pathColor: Color,
    val waterColor: Color,
    val waterShimmer: Color,
    val particleStyle: String? = null
)

private val PARK_HABITATS = listOf(
    ParkHabitat(
        id = "sunlit_meadow",
        label = "Sunlit Commons",
        grassPrimary = Color(0xFF72B04B),
        grassAlt = Color(0xFF629F3D),
        treeOuter = Color(0xFF2D6A31),
        treeInner = Color(0xFF478F45),
        pathColor = Color(0xFFC59B6D),
        waterColor = Color(0xFF4FA3D1),
        waterShimmer = Color(0xFF9EE0FA)
    ),
    ParkHabitat(
        id = "lakeside_pond",
        label = "Lakeside Pond",
        grassPrimary = Color(0xFF5FA55A),
        grassAlt = Color(0xFF4F934D),
        treeOuter = Color(0xFF235A43),
        treeInner = Color(0xFF397E5D),
        pathColor = Color(0xFFD2B48C),
        waterColor = Color(0xFF388EC9),
        waterShimmer = Color(0xFFB3E5FC)
    ),
    ParkHabitat(
        id = "autumn_woods",
        label = "Autumn Woods",
        grassPrimary = Color(0xFF8AA84B),
        grassAlt = Color(0xFF7B983D),
        treeOuter = Color(0xFF8D4024),
        treeInner = Color(0xFFC86428),
        pathColor = Color(0xFFB58259),
        waterColor = Color(0xFF4C8FAE),
        waterShimmer = Color(0xFFAADAF0)
    ),
    ParkHabitat(
        id = "starlit_clearing",
        label = "Starlit Clearing",
        grassPrimary = Color(0xFF335B4C),
        grassAlt = Color(0xFF2A4D40),
        treeOuter = Color(0xFF172D3B),
        treeInner = Color(0xFF274B5E),
        pathColor = Color(0xFF7B706B),
        waterColor = Color(0xFF2A5B8C),
        waterShimmer = Color(0xFF80D8FF)
    )
)

private class ResidentActorState(
    var x: Float,
    var y: Float,
    var targetX: Float,
    var targetY: Float,
    var restTicks: Int,
    var stepTick: Int,
    var bubbleText: String? = null,
    var bubbleTicks: Int = 0
)

private data class JournalFlavor(
    val mood: String,
    val activity: String,
    val personality: String,
    val memory: String,
    val favorite: String
)

private fun buildJournalFlavor(mon: WalkerPokemon): JournalFlavor {
    val seed = abs(mon.id.hashCode() + mon.speciesId * 31)
    val moods = listOf("Curious", "Cheerful", "Peaceful", "Playful", "Lively")
    val activities = listOf(
        "Resting and enjoying the view",
        "Trotting along the sandy footpath",
        "Watching ripples on the pond",
        "Sniffing wildflowers by the trees",
        "Practicing tiny celebratory hops"
    )
    val personalities = listOf(
        "Playful wanderer",
        "Gentle daydreamer",
        "Keen explorer",
        "Friendly trail companion",
        "Quiet stargazer"
    )
    val memories = listOf(
        "Once followed a drifting leaf all the way across the meadow.",
        "Spent an afternoon counting pebbles beside the waterfall.",
        "Shared a sunny nap under the shade of the tall oaks.",
        "Splash-danced near the pond edge until sunset."
    )
    val favorites = listOf(
        "stretching its legs and surprises",
        "warm afternoon breezes and berries",
        "cool pond mist and shiny stones",
        "meadow paths and friendly company"
    )
    return JournalFlavor(
        mood = moods[seed % moods.size],
        activity = activities[(seed / 3) % activities.size],
        personality = personalities[(seed / 5) % personalities.size],
        memory = memories[(seed / 7) % memories.size],
        favorite = favorites[(seed / 11) % favorites.size]
    )
}

@Composable
fun PkParkScreen(
    state: CompanionState,
    onSelectHabitat: (String) -> Unit,
    onSendToWatch: (WalkerPokemon) -> Unit,
    onRemoveFromPark: (WalkerPokemon) -> Unit,
    onGoToBox: () -> Unit
) {
    val residents = remember(state.pcBox, state.parkResidentIds) {
        val byId = state.pcBox.associateBy { it.id }
        state.parkResidentIds.mapNotNull { byId[it] }.take(30)
    }
    val allHabitats = remember(state.unlockedParkHabitats) {
        PARK_HABITATS + state.unlockedParkHabitats.map { preset ->
            ParkHabitat(
                id = preset.id,
                label = preset.label,
                grassPrimary = Color(preset.grassPrimaryHex),
                grassAlt = Color(preset.grassAltHex),
                treeOuter = Color(preset.treeOuterHex),
                treeInner = Color(preset.treeInnerHex),
                pathColor = Color(preset.pathHex),
                waterColor = Color(preset.waterHex),
                waterShimmer = Color(preset.waterShimmerHex),
                particleStyle = preset.particleStyle
            )
        }
    }
    val habitat = remember(state.parkHabitatId, allHabitats) {
        allHabitats.firstOrNull { it.id == state.parkHabitatId } ?: allHabitats.first()
    }
    var selectedId by remember(residents) {
        mutableStateOf(residents.firstOrNull()?.id)
    }
    val selectedPokemon = residents.firstOrNull { it.id == selectedId } ?: residents.firstOrNull()

    val actors = remember { mutableStateMapOf<String, ResidentActorState>() }
    var animTick by remember { mutableIntStateOf(0) }

    // Keep actors synced to the resident list
    LaunchedEffect(residents) {
        val currentIds = residents.map { it.id }.toSet()
        actors.keys.filter { it !in currentIds }.forEach { actors.remove(it) }
        residents.forEachIndexed { idx, mon ->
            if (mon.id !in actors) {
                val rng = Random(mon.id.hashCode() + idx)
                val sx = 0.16f + rng.nextFloat() * 0.68f
                val sy = 0.18f + rng.nextFloat() * 0.64f
                actors[mon.id] = ResidentActorState(
                    x = sx,
                    y = sy,
                    targetX = sx,
                    targetY = sy,
                    restTicks = rng.nextInt(15, 60),
                    stepTick = rng.nextInt(0, 20)
                )
            }
        }
    }

    // Smooth 20fps wander + animation loop
    LaunchedEffect(residents.size) {
        val rng = Random(System.currentTimeMillis())
        while (true) {
            delay(65L)
            animTick++
            actors.values.forEach { actor ->
                if (actor.bubbleTicks > 0) {
                    actor.bubbleTicks--
                    if (actor.bubbleTicks == 0) actor.bubbleText = null
                }
                if (actor.restTicks > 0) {
                    actor.restTicks--
                    if (actor.restTicks == 0) {
                        actor.targetX = 0.14f + rng.nextFloat() * 0.72f
                        actor.targetY = 0.16f + rng.nextFloat() * 0.66f
                        if (rng.nextInt(100) < 18) {
                            actor.bubbleText = listOf("♥", "♪", "!", "zZ").random(rng)
                            actor.bubbleTicks = 32
                        }
                    }
                } else {
                    val dx = actor.targetX - actor.x
                    val dy = actor.targetY - actor.y
                    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                    if (dist < 0.015f) {
                        actor.restTicks = rng.nextInt(20, 75)
                    } else {
                        val speed = 0.008f
                        actor.x += (dx / dist) * speed
                        actor.y += (dy / dist) * speed
                        actor.stepTick++
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top header + Habitat chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PKPark • ${residents.size}/30 residents",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tap a resident to inspect",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allHabitats.forEach { hab ->
                FilterChip(
                    selected = hab.id == habitat.id,
                    onClick = { onSelectHabitat(hab.id) },
                    label = { Text(hab.label, maxLines = 1) }
                )
            }
        }

        if (residents.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14224A)),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "PKPark is quiet right now!",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Open your Box tab and tap \"PKPark\" on up to 30 companions to let them roam the meadow without moving them out of storage.",
                        color = Color(0xFFB8C7F0),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onGoToBox) {
                        Text("Open PKWalker Box")
                    }
                }
            }
            return
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val wide = maxWidth >= 680.dp
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ParkMeadowCanvas(
                        habitat = habitat,
                        residents = residents,
                        actors = actors,
                        selectedId = selectedPokemon?.id,
                        animTick = animTick,
                        spritePackVersion = state.spritePackVersion,
                        onSelectResident = { selectedId = it },
                        modifier = Modifier
                            .weight(0.60f)
                            .fillMaxHeight()
                    )
                    FieldJournalPanel(
                        pokemon = selectedPokemon,
                        onSendToWatch = onSendToWatch,
                        onRemoveFromPark = onRemoveFromPark,
                        modifier = Modifier
                            .weight(0.40f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ParkMeadowCanvas(
                        habitat = habitat,
                        residents = residents,
                        actors = actors,
                        selectedId = selectedPokemon?.id,
                        animTick = animTick,
                        spritePackVersion = state.spritePackVersion,
                        onSelectResident = { selectedId = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.55f)
                    )
                    FieldJournalPanel(
                        pokemon = selectedPokemon,
                        onSendToWatch = onSendToWatch,
                        onRemoveFromPark = onRemoveFromPark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.45f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ParkMeadowCanvas(
    habitat: ParkHabitat,
    residents: List<WalkerPokemon>,
    actors: Map<String, ResidentActorState>,
    selectedId: String?,
    animTick: Int,
    spritePackVersion: Int,
    onSelectResident: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(2.dp, Color(0xFF28355E), RoundedCornerShape(14.dp))
            .background(habitat.grassPrimary)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val spriteDp = 42.dp
        val spritePx = with(density) { spriteDp.toPx() }

        // Procedural pixel-art meadow terrain matching Photo 7
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(residents) {
                    detectTapGestures { offset ->
                        val hit = residents.minByOrNull { mon ->
                            val a = actors[mon.id] ?: return@minByOrNull Float.MAX_VALUE
                            val cx = a.x * widthPx
                            val cy = a.y * heightPx
                            kotlin.math.hypot((offset.x - cx).toDouble(), (offset.y - cy).toDouble()).toFloat()
                        }
                        if (hit != null) {
                            val a = actors[hit.id]
                            if (a != null) {
                                val dist = kotlin.math.hypot((offset.x - a.x * widthPx).toDouble(), (offset.y - a.y * heightPx).toDouble())
                                if (dist < spritePx * 1.4) {
                                    onSelectResident(hit.id)
                                }
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // Subtle checkerboard grass patches
            val tile = 28f
            var gx = 0f
            var col = 0
            while (gx < w) {
                var gy = 0f
                var row = 0
                while (gy < h) {
                    if ((col + row) % 2 == 0) {
                        drawRect(habitat.grassAlt, Offset(gx, gy), Size(tile, tile))
                    }
                    gy += tile
                    row++
                }
                gx += tile
                col++
            }

            // Dirt footpath loop & center plaza
            val pathW = w * 0.08f
            drawRect(habitat.pathColor, Offset(w * 0.38f, h * 0.10f), Size(pathW, h * 0.80f))
            drawRect(habitat.pathColor, Offset(w * 0.24f, h * 0.38f), Size(w * 0.34f, h * 0.24f))
            drawRect(habitat.grassPrimary, Offset(w * 0.30f, h * 0.44f), Size(w * 0.22f, h * 0.12f))

            // Shimmering pond + waterfall in upper-right quadrant
            val pondLeft = w * 0.64f
            val pondTop = h * 0.14f
            val pondW = w * 0.26f
            val pondH = h * 0.26f
            drawRoundRect(
                color = habitat.waterColor,
                topLeft = Offset(pondLeft, pondTop),
                size = Size(pondW, pondH),
                cornerRadius = CornerRadius(18f, 18f)
            )
            // Mini waterfall & animated ripple
            val shimmerShift = ((animTick / 4) % 3) * 6f
            drawRect(habitat.waterShimmer, Offset(pondLeft + pondW * 0.30f, pondTop), Size(pondW * 0.24f, pondH * 0.22f))
            drawRect(habitat.waterShimmer, Offset(pondLeft + pondW * 0.18f + shimmerShift, pondTop + pondH * 0.55f), Size(18f, 4f))

            // Perimeter trees
            val treeR = 22f
            val treeStep = 36f
            var tx = treeR
            while (tx < w - treeR) {
                drawCircle(habitat.treeOuter, treeR, Offset(tx, treeR * 0.65f))
                drawCircle(habitat.treeInner, treeR * 0.7f, Offset(tx, treeR * 0.55f))
                drawCircle(habitat.treeOuter, treeR, Offset(tx, h - treeR * 0.45f))
                drawCircle(habitat.treeInner, treeR * 0.7f, Offset(tx, h - treeR * 0.55f))
                tx += treeStep
            }
            var ty = treeR * 2f
            while (ty < h - treeR * 2f) {
                drawCircle(habitat.treeOuter, treeR, Offset(treeR * 0.55f, ty))
                drawCircle(habitat.treeInner, treeR * 0.7f, Offset(treeR * 0.55f, ty - 3f))
                drawCircle(habitat.treeOuter, treeR, Offset(w - treeR * 0.55f, ty))
                drawCircle(habitat.treeInner, treeR * 0.7f, Offset(w - treeR * 0.55f, ty - 3f))
                ty += treeStep
            }

            // Optional seasonal particles for Event-unlocked PKPark habitats
            if (habitat.particleStyle == "SNOW") {
                val drift = (animTick % 120) / 120f
                for (i in 0 until 24) {
                    val sx = (i * 47 + kotlin.math.sin((drift * 6.28 + i)).toFloat() * 10f) % w
                    val sy = (i * 31 + drift * h) % h
                    drawCircle(Color.White.copy(alpha = 0.72f), 2.5f + (i % 2), Offset(sx.coerceIn(0f, w), sy))
                }
            } else if (habitat.particleStyle == "PETALS") {
                val drift = (animTick % 120) / 120f
                for (i in 0 until 20) {
                    val px = (i * 59 + drift * w * 0.8f) % w
                    val py = (i * 37 + drift * h) % h
                    drawCircle(Color(0xFFFBCFE8).copy(alpha = 0.8f), 3f, Offset(px, py))
                }
            }
        }

        // Render walking resident sprites on top
        // Trigger recomposition on animTick
        val tickSnapshot = animTick
        residents.forEach { mon ->
            val actor = actors[mon.id] ?: return@forEach
            val frame = if (actor.restTicks > 0) 0 else (actor.stepTick / 4) % 2
            val bmp = remember(mon.speciesId, mon.isShiny, frame, spritePackVersion) {
                ParkSpriteRenderer.renderParkSprite(
                    context = context,
                    pokemon = mon,
                    animationFrame = frame,
                    outputSizePx = 72
                )
            }
            val posX = (actor.x * widthPx - spritePx / 2f).roundToInt()
            val posY = (actor.y * heightPx - spritePx / 2f).roundToInt()
            val isSelected = mon.id == selectedId

            Box(
                modifier = Modifier
                    .offset { IntOffset(posX, posY) }
                    .clickable { onSelectResident(mon.id) },
                contentAlignment = Alignment.TopCenter
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFFDFDF5), RoundedCornerShape(6.dp))
                                .border(1.5.dp, Color(0xFF1F2B4D), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = mon.nickname,
                                color = Color(0xFF1A2238),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    } else if (actor.bubbleText != null && tickSnapshot >= 0) {
                        Box(
                            modifier = Modifier
                                .background(Color.White, RoundedCornerShape(6.dp))
                                .border(1.dp, Color(0xFF28355E), RoundedCornerShape(6.dp))
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(actor.bubbleText ?: "", color = Color(0xFFE53935), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = mon.nickname,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(spriteDp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldJournalPanel(
    pokemon: WalkerPokemon?,
    onSendToWatch: (WalkerPokemon) -> Unit,
    onRemoveFromPark: (WalkerPokemon) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF14224A)),
        modifier = modifier.border(2.dp, Color(0xFF3E5496), RoundedCornerShape(14.dp))
    ) {
        if (pokemon == null) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text("Select a resident", color = Color(0xFFB8C7F0))
            }
            return@Card
        }
        val flavor = remember(pokemon.id) { buildJournalFlavor(pokemon) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "PKPARK / FIELD JOURNAL",
                color = Color(0xFF9FB4E8),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${pokemon.nickname}${if (pokemon.isShiny) " ★" else ""} (#${pokemon.speciesId} • Lv.${pokemon.level})",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Mood: ${flavor.mood} • ${pokemon.types.joinToString("/")}",
                color = Color(0xFFD5E1FF),
                fontSize = 12.sp
            )
            HorizontalDivider(color = Color(0xFF3E5496))
            Text("Right now: ${flavor.activity}", color = Color.White, fontSize = 12.sp)
            Text("PERSONALITY  ${flavor.personality}", color = Color(0xFF9FB4E8), fontSize = 11.sp)
            Text("MEADOW MEMORY  ${flavor.memory}", color = Color(0xFFD5E1FF), fontSize = 11.sp)
            Text("FAVORITE THINGS  ${flavor.favorite}", color = Color(0xFFD5E1FF), fontSize = 11.sp)
            Text(
                text = "This journal is a playful PKPark story. Game data stays unchanged.",
                color = Color(0xFF8396C7),
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onSendToWatch(pokemon) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Send to Watch", maxLines = 1, softWrap = false, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { onRemoveFromPark(pokemon) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Remove", color = Color(0xFFFFB4AB), maxLines = 1, softWrap = false, fontSize = 12.sp)
                }
            }
        }
    }
}
