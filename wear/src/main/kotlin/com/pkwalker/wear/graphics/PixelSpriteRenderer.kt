package com.pkwalker.wear.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.pkwalker.shared.catalog.SpriteFilenameParser
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerMood
import com.pkwalker.shared.model.WalkerPokemon
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlin.math.abs

/**
 * Renders crisp nearest-neighbor retro pixel sprites in either:
 * - Authentic 4-shade LCD Monochrome (transparent background for AOD safety)
 * - Full-color pixel art
 *
 * Supports 2-frame walking/bouncing animation (`animationFrame = 0 or 1`) and
 * optional user-imported sprite packs under `<filesDir>/sprites/<dexId>.png`.
 */
object PixelSpriteRenderer {
    // Classic 4-shade LCD palette (darkest -> lightest)
    private val LCD_DARKEST = Color.rgb(15, 56, 15)     // #0F380F
    private val LCD_DARK = Color.rgb(48, 98, 48)        // #306230
    private val LCD_LIGHT = Color.rgb(139, 172, 15)     // #8BAC0F
    private val LCD_LIGHTEST = Color.rgb(212, 232, 160) // High-contrast highlight

    val spriteRevisionFlow = MutableStateFlow(0)

    fun renderPokemonBitmap(
        context: Context,
        pokemon: WalkerPokemon?,
        theme: DisplayTheme,
        mood: WalkerMood = WalkerMood.HAPPY,
        outputSizePx: Int = 160,
        ambientMode: Boolean = false,
        animationFrame: Int = 0,
        showMoodBadge: Boolean = false,
        showGiftHeart: Boolean = false
    ): Bitmap {
        val customFile = pokemon?.let { findSpritePackFile(context, it.speciesId, it.isShiny) }
        val baseSprite = if (customFile != null) {
            decodeCustomSprite(customFile, theme, ambientMode)
        } else {
            generateProceduralSprite(pokemon, theme, ambientMode, animationFrame % 2)
        }

        val out = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }

        val padding = (outputSizePx * 0.10f).toInt()
        val avail = (outputSizePx - padding * 2).coerceAtLeast(1).toFloat()
        val srcW = baseSprite.width.coerceAtLeast(1).toFloat()
        val srcH = baseSprite.height.coerceAtLeast(1).toFloat()
        val scale = minOf(avail / srcW, avail / srcH)
        val drawW = (srcW * scale).toInt().coerceAtLeast(1)
        val drawH = (srcH * scale).toInt().coerceAtLeast(1)
        val hopOffsetY = if (!ambientMode && customFile != null && (animationFrame % 2 == 1)) {
            -(outputSizePx * 0.04f).toInt()
        } else {
            0
        }
        val left = (outputSizePx - drawW) / 2
        val top = ((outputSizePx - drawH) / 2 + hopOffsetY).coerceIn(0, (outputSizePx - drawH).coerceAtLeast(0))
        val destRect = Rect(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(baseSprite, null, destRect, paint)

        if (pokemon != null && showGiftHeart && !ambientMode) {
            drawPixelGiftHeart(canvas, theme, outputSizePx)
        } else if (pokemon != null && showMoodBadge) {
            drawPixelMoodBadge(canvas, mood, theme, ambientMode, outputSizePx)
        }
        return out
    }

    fun saveCustomSpritePng(context: Context, dexId: Int, pngBytes: ByteArray, isShiny: Boolean = false) {
        val dir = File(context.filesDir, "sprites").apply { mkdirs() }
        File(dir, SpriteFilenameParser.canonicalFileName(dexId, isShiny)).writeBytes(pngBytes)
        spriteRevisionFlow.value++
    }

    fun importSpriteZipStream(context: Context, inputStream: InputStream): Int {
        val dir = File(context.filesDir, "sprites").apply { mkdirs() }
        var imported = 0
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".png", ignoreCase = true)) {
                    val key = SpriteFilenameParser.parse(entry.name)
                    if (key != null) {
                        val buf = ByteArrayOutputStream()
                        zis.copyTo(buf)
                        val bytes = buf.toByteArray()
                        if (bytes.isNotEmpty()) {
                            File(dir, SpriteFilenameParser.canonicalFileName(key.dexId, key.isShiny)).writeBytes(bytes)
                            imported++
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (imported > 0) {
            spriteRevisionFlow.value++
        }
        return imported
    }

    fun clearAllCustomSprites(context: Context): Int {
        val dir = File(context.filesDir, "sprites")
        if (!dir.exists()) return 0
        val files = dir.listFiles().orEmpty()
        var deleted = 0
        files.forEach { file ->
            if (file.isFile && file.delete()) {
                deleted++
            }
        }
        spriteRevisionFlow.value++
        return deleted
    }

    private fun findSpritePackFile(context: Context, dexId: Int, isShiny: Boolean): File? {
        val dir = File(context.filesDir, "sprites")
        if (!dir.exists()) return null
        val padded = dexId.toString().padStart(4, '0')
        val candidates = buildList {
            if (isShiny) {
                add(File(dir, "${padded}_shiny.png"))
                add(File(dir, "${dexId}_shiny.png"))
            }
            add(File(dir, "$padded.png"))
            add(File(dir, "$dexId.png"))
        }
        return candidates.firstOrNull { it.exists() && it.length() > 0 }
    }

    private fun decodeCustomSprite(
        file: File,
        theme: DisplayTheme,
        ambientMode: Boolean
    ): Bitmap {
        val raw = BitmapFactory.decodeFile(file.absolutePath)
            ?: return generateProceduralSprite(null, theme, ambientMode, 0)
        val decoded = trimTransparentBounds(raw)
        if (theme == DisplayTheme.FULL_COLOR && !ambientMode) return decoded

        val w = decoded.width
        val h = decoded.height
        val converted = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        decoded.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            if (a < 40) {
                pixels[i] = Color.TRANSPARENT
                continue
            }
            val lum = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)).toInt()
            pixels[i] = if (ambientMode) {
                when {
                    lum < 95 -> LCD_LIGHT
                    lum < 170 -> LCD_LIGHTEST
                    else -> Color.rgb(235, 248, 210)
                }
            } else {
                when {
                    lum < 75 -> LCD_DARKEST
                    lum < 145 -> LCD_DARK
                    lum < 210 -> LCD_LIGHT
                    else -> LCD_LIGHTEST
                }
            }
        }
        converted.setPixels(pixels, 0, w, 0, 0, w, h)
        return converted
    }

    private fun trimTransparentBounds(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 2 || h <= 2) return source
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                if (Color.alpha(pixels[rowOffset + x]) >= 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return source
        val cropW = maxX - minX + 1
        val cropH = maxY - minY + 1
        if (cropW == w && cropH == h) return source
        val pad = maxOf(cropW, cropH) / 14
        val left = (minX - pad).coerceAtLeast(0)
        val top = (minY - pad).coerceAtLeast(0)
        val right = (maxX + pad).coerceAtMost(w - 1)
        val bottom = (maxY + pad).coerceAtMost(h - 1)
        return Bitmap.createBitmap(source, left, top, right - left + 1, bottom - top + 1)
    }

    private fun generateProceduralSprite(
        pokemon: WalkerPokemon?,
        theme: DisplayTheme,
        ambientMode: Boolean,
        frame: Int
    ): Bitmap {
        val grid = when (pokemon?.speciesId) {
            null -> EMPTY_EMBLEM_GRID
            25, 172 -> if (frame == 0) PIKACHU_FRAME0 else PIKACHU_FRAME1
            155 -> if (frame == 0) CYNDAQUIL_FRAME0 else CYNDAQUIL_FRAME1
            133, 196, 197, 700 -> if (frame == 0) EEVEE_FRAME0 else EEVEE_FRAME1
            906 -> if (frame == 0) SPRIGATITO_FRAME0 else SPRIGATITO_FRAME1
            else -> proceduralCreatureGrid(pokemon.speciesId, frame)
        }

        val size = 16
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val primary = typeColor(pokemon?.types?.firstOrNull() ?: PokemonType.NORMAL, pokemon?.isShiny == true)
        val accent = typeAccentColor(pokemon?.types?.lastOrNull() ?: PokemonType.ELECTRIC, pokemon?.isShiny == true)

        for (y in 0 until size) {
            val row = grid[y]
            for (x in 0 until size) {
                val ch = row[x]
                val color = when (ch) {
                    '.' -> Color.TRANSPARENT
                    '#' -> if (ambientMode) LCD_LIGHTEST else if (theme == DisplayTheme.LCD_MONOCHROME) LCD_DARKEST else Color.rgb(24, 28, 32)
                    '1' -> if (ambientMode) LCD_LIGHT else if (theme == DisplayTheme.LCD_MONOCHROME) LCD_DARK else primary
                    '2' -> if (ambientMode) LCD_LIGHTEST else if (theme == DisplayTheme.LCD_MONOCHROME) LCD_LIGHT else accent
                    '3' -> if (ambientMode) Color.WHITE else if (theme == DisplayTheme.LCD_MONOCHROME) LCD_LIGHTEST else Color.rgb(250, 250, 250)
                    'E' -> if (ambientMode) LCD_LIGHTEST else if (theme == DisplayTheme.LCD_MONOCHROME) LCD_DARKEST else Color.rgb(235, 64, 52)
                    else -> Color.TRANSPARENT
                }
                bmp.setPixel(x, y, color)
            }
        }
        return bmp
    }

    private fun proceduralCreatureGrid(dexId: Int, frame: Int): Array<String> {
        val rows = Array(16) { CharArray(16) { '.' } }
        var seed = dexId * 2654435761L
        fun nextBit(): Boolean {
            seed = seed xor (seed shl 13)
            seed = seed xor (seed ushr 17)
            seed = seed xor (seed shl 5)
            return (seed and 1L) == 1L
        }

        val yShift = if (frame == 1) -1 else 0

        // Symmetrical 16x16 body silhouette
        for (y in 4..13) {
            val targetY = (y + yShift).coerceIn(2, 14)
            for (x in 3..7) {
                val distCenter = abs(y - 8) * 0.8 + abs(x - 7)
                val filled = distCenter < 4.7 || (y in 5..11 && nextBit())
                if (filled) {
                    val ch = if (y < 7 && x >= 5) '2' else '1'
                    rows[targetY][x] = ch
                    rows[targetY][15 - x] = ch
                }
            }
        }
        // Ears / crest (ear twitch / lift on frame 1)
        val earY = (2 + yShift).coerceAtLeast(1)
        if (dexId % 2 == 0) {
            val earX = if (frame == 1) 3 else 4
            rows[earY][earX] = '2'; rows[earY][15 - earX] = '2'
            rows[earY + 1][4] = '1'; rows[earY + 1][11] = '1'
        } else {
            rows[earY][6] = '2'; rows[earY][9] = '2'
        }

        // Feet wiggle
        val footY = if (frame == 1) 13 else 14
        rows[footY][5] = '1'; rows[footY][10] = '1'

        // Eyes
        val eyeY = (7 + yShift).coerceIn(2, 13)
        rows[eyeY][5] = '3'; rows[eyeY][10] = '3'
        rows[eyeY + 1][5] = '#'; rows[eyeY + 1][10] = '#'

        // Outline pass
        val outlined = Array(16) { y -> rows[y].copyOf() }
        val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        for (y in 1..14) {
            for (x in 1..14) {
                if (rows[y][x] == '.') {
                    val touchesBody = dirs.any { (dx, dy) -> rows[y + dy][x + dx] != '.' && rows[y + dy][x + dx] != '#' }
                    if (touchesBody) outlined[y][x] = '#'
                }
            }
        }
        return Array(16) { y -> String(outlined[y]) }
    }

    private fun drawPixelMoodBadge(
        canvas: Canvas,
        mood: WalkerMood,
        theme: DisplayTheme,
        ambientMode: Boolean,
        size: Int
    ) {
        val pattern = when (mood) {
            WalkerMood.HAPPY -> arrayOf(".#.#.", "#####", "#####", ".###.", "..#..")
            WalkerMood.CURIOUS -> arrayOf("..#..", "..#..", "..#..", ".....", "..#..")
            WalkerMood.ENERGETIC -> arrayOf("..##.", ".##..", "####.", "..##.", ".#...")
            WalkerMood.COZY -> arrayOf("..###", "..#.#", "..#..", "###..", "###..")
            WalkerMood.SLEEPY -> arrayOf("#####", "...#.", "..#..", ".#...", "#####")
        }
        val pixelPaint = Paint().apply {
            color = when {
                ambientMode -> LCD_LIGHTEST
                theme == DisplayTheme.LCD_MONOCHROME -> LCD_DARKEST
                else -> Color.rgb(229, 57, 53)
            }
            isAntiAlias = false
        }
        val unit = (size * 0.025f).coerceAtLeast(2f)
        val startX = size * 0.80f
        val startY = size * 0.06f
        for (py in pattern.indices) {
            val row = pattern[py]
            for (px in row.indices) {
                if (row[px] == '#') {
                    val left = startX + px * unit
                    val top = startY + py * unit
                    canvas.drawRect(left, top, left + unit, top + unit, pixelPaint)
                }
            }
        }
    }

    private fun drawPixelGiftHeart(
        canvas: Canvas,
        theme: DisplayTheme,
        size: Int
    ) {
        val pattern = arrayOf(
            ".##...##.",
            "#HH#.#RR#",
            "#HRRRRRR#",
            "#RRRRRRR#",
            ".#RRRRR#.",
            "..#RRR#..",
            "...#R#...",
            "....#...."
        )
        val unit = (size * 0.032f).coerceAtLeast(2.5f)
        val startX = size - (9 * unit) - (size * 0.03f)
        val startY = size * 0.03f
        val borderPaint = Paint().apply {
            color = if (theme == DisplayTheme.LCD_MONOCHROME) LCD_DARKEST else Color.rgb(120, 12, 24)
            isAntiAlias = false
        }
        val fillPaint = Paint().apply {
            color = if (theme == DisplayTheme.LCD_MONOCHROME) LCD_DARK else Color.rgb(235, 36, 54)
            isAntiAlias = false
        }
        val highlightPaint = Paint().apply {
            color = if (theme == DisplayTheme.LCD_MONOCHROME) LCD_LIGHTEST else Color.rgb(255, 195, 200)
            isAntiAlias = false
        }
        for (py in pattern.indices) {
            val row = pattern[py]
            for (px in row.indices) {
                val p = when (row[px]) {
                    '#' -> borderPaint
                    'R' -> fillPaint
                    'H' -> highlightPaint
                    else -> null
                } ?: continue
                val left = startX + px * unit
                val top = startY + py * unit
                canvas.drawRect(left, top, left + unit, top + unit, p)
            }
        }
    }

    private fun typeColor(type: PokemonType, shiny: Boolean): Int {
        val base = when (type) {
            PokemonType.ELECTRIC -> Color.rgb(248, 208, 48)
            PokemonType.FIRE -> Color.rgb(240, 128, 48)
            PokemonType.WATER -> Color.rgb(104, 144, 240)
            PokemonType.GRASS -> Color.rgb(120, 200, 80)
            PokemonType.PSYCHIC -> Color.rgb(248, 88, 136)
            PokemonType.FAIRY -> Color.rgb(238, 153, 172)
            PokemonType.GHOST -> Color.rgb(112, 88, 152)
            PokemonType.DRAGON -> Color.rgb(112, 56, 248)
            PokemonType.ICE -> Color.rgb(152, 216, 216)
            PokemonType.DARK -> Color.rgb(112, 88, 72)
            PokemonType.STEEL -> Color.rgb(184, 184, 208)
            PokemonType.ROCK -> Color.rgb(184, 160, 56)
            PokemonType.GROUND -> Color.rgb(224, 192, 104)
            PokemonType.BUG -> Color.rgb(168, 184, 32)
            PokemonType.FLYING -> Color.rgb(168, 144, 240)
            PokemonType.FIGHTING -> Color.rgb(192, 48, 40)
            PokemonType.POISON -> Color.rgb(160, 64, 160)
            PokemonType.NORMAL -> Color.rgb(210, 180, 135)
        }
        return if (!shiny) base else Color.rgb(Color.blue(base), Color.red(base), Color.green(base))
    }

    private fun typeAccentColor(type: PokemonType, shiny: Boolean): Int {
        val base = typeColor(type, shiny)
        return Color.rgb(
            (Color.red(base) * 0.72f).toInt(),
            (Color.green(base) * 0.72f).toInt(),
            (Color.blue(base) * 0.72f).toInt()
        )
    }

    private val EMPTY_EMBLEM_GRID = arrayOf(
        "................",
        "..############..",
        ".#333333333333#.",
        ".#3##########3#.",
        ".#3#22222222#3#.",
        ".#3#222##222#3#.",
        ".#3#22#EE#22#3#.",
        ".#3#2#EEEE#2#3#.",
        ".#3#22#EE#22#3#.",
        ".#3#222##222#3#.",
        ".#3#22222222#3#.",
        ".#3##########3#.",
        ".#33333#1#3333#.",
        ".#33333###3333#.",
        "..############..",
        "................"
    )

    private val PIKACHU_FRAME0 = arrayOf(
        "................",
        ".##..........##.",
        ".#1#........#1#.",
        "..#1#..##..#1#..",
        "..#11##11##11#..",
        "...#11111111#...",
        "...#1#1111#1#...",
        "..#1111111111#..",
        "..#E111##111E#..",
        "...#11111111#...",
        "...#11111111#...",
        "..#1111111111#..",
        "..#1111111111#..",
        "...#111..111#...",
        "...###....###...",
        "................"
    )

    private val PIKACHU_FRAME1 = arrayOf(
        "##............##",
        "#1#..........#1#",
        ".#1#...##...#1#.",
        "..#11##11##11#..",
        "...#11111111#...",
        "...#1#1111#1#...",
        "..#1111111111#..",
        "..#E111##111E#..",
        "...#11111111#...",
        "..#1111111111#..",
        "..#1111111111#..",
        "...#111..111#...",
        "..#11#....#11#..",
        "..###......###..",
        "................",
        "................"
    )

    private val CYNDAQUIL_FRAME0 = arrayOf(
        "................",
        "......E..E......",
        "....#EE##EE#....",
        "...#22222222#...",
        "..#2222222222#..",
        "..#2222##2222#..",
        "..#2221111222#..",
        "...#11111111#...",
        "...#11111111#...",
        "..#1111111111#..",
        "..#1111111111#..",
        "...#11111111#...",
        "...#111..111#...",
        "...###....###...",
        "................",
        "................"
    )

    private val CYNDAQUIL_FRAME1 = arrayOf(
        "....E..EE..E....",
        "...#EEEEEEEE#...",
        "..#2222222222#..",
        "..#2222##2222#..",
        "..#2221111222#..",
        "...#11111111#...",
        "...#11111111#...",
        "..#1111111111#..",
        "..#1111111111#..",
        "...#11111111#...",
        "...#111..111#...",
        "..#11#....#11#..",
        "..###......###..",
        "................",
        "................",
        "................"
    )

    private val EEVEE_FRAME0 = arrayOf(
        "................",
        ".##..........##.",
        ".#1#........#1#.",
        ".#11#..##..#11#.",
        "..#11##11##11#..",
        "...#11111111#...",
        "...#1#1111#1#...",
        "...#11111111#...",
        "..#3333333333#..",
        "..#3333333333#..",
        "...#11111111#...",
        "...#11111111#...",
        "...#111..111#...",
        "...###....###...",
        "................",
        "................"
    )

    private val EEVEE_FRAME1 = arrayOf(
        "##............##",
        "#1#..........#1#",
        "#11#...##...#11#",
        "..#11##11##11#..",
        "...#11111111#...",
        "...#1#1111#1#...",
        "...#11111111#...",
        "..#3333333333#..",
        "..#3333333333#..",
        "...#11111111#...",
        "...#11111111#...",
        "...#111..111#...",
        "..#11#....#11#..",
        "..###......###..",
        "................",
        "................"
    )

    private val SPRIGATITO_FRAME0 = arrayOf(
        "................",
        ".##..........##.",
        ".#1#........#1#.",
        "..#1#..##..#1#..",
        "..#11##11##11#..",
        "...#11111111#...",
        "...#E111111E#...",
        "...#11122111#...",
        "....#222222#....",
        "...#11111111#...",
        "...#11111111#...",
        "...#111..111#...",
        "...###....###...",
        "................",
        "................",
        "................"
    )

    private val SPRIGATITO_FRAME1 = arrayOf(
        "##............##",
        "#1#..........#1#",
        ".#1#...##...#1#.",
        "..#11##11##11#..",
        "...#11111111#...",
        "...#E111111E#...",
        "...#11122111#...",
        "....#222222#....",
        "...#11111111#...",
        "...#11111111#...",
        "...#111..111#...",
        "..#11#....#11#..",
        "..###......###..",
        "................",
        "................",
        "................"
    )
}
