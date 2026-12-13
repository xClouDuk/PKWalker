package com.pkwalker.mobile.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.pkwalker.shared.catalog.SpriteFilenameParser
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerPokemon
import java.io.File
import kotlin.math.abs

/**
 * Renders crisp 2-frame pixel sprites for PKPark on the phone companion app.
 * Uses user-imported PNGs under `<filesDir>/sprites/<dexId>.png` if available,
 * otherwise generates crisp procedural retro pixel sprites.
 */
object ParkSpriteRenderer {

    fun saveCustomSpritePng(context: Context, dexId: Int, pngBytes: ByteArray, isShiny: Boolean = false) {
        val dir = File(context.filesDir, "sprites").apply { mkdirs() }
        File(dir, SpriteFilenameParser.canonicalFileName(dexId, isShiny)).writeBytes(pngBytes)
    }

    fun countCustomSprites(context: Context): Int {
        val dir = File(context.filesDir, "sprites")
        if (!dir.exists()) return 0
        return dir.listFiles()?.count { it.isFile && it.name.endsWith(".png", ignoreCase = true) } ?: 0
    }

    fun clearAllCustomSprites(context: Context): Int {
        val dir = File(context.filesDir, "sprites")
        if (!dir.exists()) return 0
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) {
                deleted++
            }
        }
        return deleted
    }

    fun renderParkSprite(
        context: Context,
        pokemon: WalkerPokemon,
        animationFrame: Int = 0,
        outputSizePx: Int = 64,
        lcdMonochrome: Boolean = false
    ): Bitmap {
        val custom = findCustomSprite(context, pokemon.speciesId, pokemon.isShiny)
        val baseRaw = custom?.let { BitmapFactory.decodeFile(it.absolutePath) }?.let(::trimTransparentBounds)
            ?: generateProceduralSprite(pokemon, animationFrame % 2)
        val base = if (lcdMonochrome) toLcdMonochrome(baseRaw) else baseRaw

        val out = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }
        val pad = (outputSizePx * 0.05f).toInt()
        val avail = (outputSizePx - pad * 2).coerceAtLeast(1).toFloat()
        val srcW = base.width.coerceAtLeast(1).toFloat()
        val srcH = base.height.coerceAtLeast(1).toFloat()
        val scale = minOf(avail / srcW, avail / srcH)
        val drawW = (srcW * scale).toInt().coerceAtLeast(1)
        val drawH = (srcH * scale).toInt().coerceAtLeast(1)
        val hop = if (custom != null && (animationFrame % 2 == 1)) -(outputSizePx * 0.05f).toInt() else 0
        val left = (outputSizePx - drawW) / 2
        val top = ((outputSizePx - drawH) / 2 + hop).coerceIn(0, (outputSizePx - drawH).coerceAtLeast(0))
        canvas.drawBitmap(base, null, Rect(left, top, left + drawW, top + drawH), paint)
        return out
    }

    private fun toLcdMonochrome(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val c = pixels[i]
            if (Color.alpha(c) < 40) {
                pixels[i] = Color.TRANSPARENT
                continue
            }
            val lum = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)).toInt()
            pixels[i] = when {
                lum < 75 -> Color.rgb(15, 56, 15)
                lum < 145 -> Color.rgb(48, 98, 48)
                lum < 210 -> Color.rgb(139, 172, 15)
                else -> Color.rgb(212, 232, 160)
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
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
            val row = y * w
            for (x in 0 until w) {
                if (Color.alpha(pixels[row + x]) >= 24) {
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

    private fun findCustomSprite(context: Context, dexId: Int, isShiny: Boolean): File? {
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

    private fun generateProceduralSprite(pokemon: WalkerPokemon, frame: Int): Bitmap {
        val grid = when (pokemon.speciesId) {
            25, 172 -> if (frame == 0) PIKACHU_0 else PIKACHU_1
            155 -> if (frame == 0) CYNDAQUIL_0 else CYNDAQUIL_1
            133, 196, 197, 700 -> if (frame == 0) EEVEE_0 else EEVEE_1
            906 -> if (frame == 0) SPRIGATITO_0 else SPRIGATITO_1
            else -> proceduralGrid(pokemon.speciesId, frame)
        }
        val primary = typeColor(pokemon.types.firstOrNull() ?: PokemonType.NORMAL, pokemon.isShiny)
        val accent = Color.rgb(
            (Color.red(primary) * 0.72f).toInt(),
            (Color.green(primary) * 0.72f).toInt(),
            (Color.blue(primary) * 0.72f).toInt()
        )
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                val c = when (grid[y][x]) {
                    '#' -> Color.rgb(24, 28, 32)
                    '1' -> primary
                    '2' -> accent
                    '3' -> Color.rgb(250, 250, 250)
                    'E' -> Color.rgb(235, 64, 52)
                    else -> Color.TRANSPARENT
                }
                bmp.setPixel(x, y, c)
            }
        }
        return bmp
    }

    private fun proceduralGrid(dexId: Int, frame: Int): Array<String> {
        val rows = Array(16) { CharArray(16) { '.' } }
        var seed = dexId * 2654435761L
        fun nextBit(): Boolean {
            seed = seed xor (seed shl 13)
            seed = seed xor (seed ushr 17)
            seed = seed xor (seed shl 5)
            return (seed and 1L) == 1L
        }
        val yShift = if (frame == 1) -1 else 0
        for (y in 4..13) {
            val targetY = (y + yShift).coerceIn(2, 14)
            for (x in 3..7) {
                val dist = abs(y - 8) * 0.8 + abs(x - 7)
                if (dist < 4.7 || (y in 5..11 && nextBit())) {
                    val ch = if (y < 7 && x >= 5) '2' else '1'
                    rows[targetY][x] = ch
                    rows[targetY][15 - x] = ch
                }
            }
        }
        val earY = (2 + yShift).coerceAtLeast(1)
        if (dexId % 2 == 0) {
            val earX = if (frame == 1) 3 else 4
            rows[earY][earX] = '2'; rows[earY][15 - earX] = '2'
            rows[earY + 1][4] = '1'; rows[earY + 1][11] = '1'
        } else {
            rows[earY][6] = '2'; rows[earY][9] = '2'
        }
        val footY = if (frame == 1) 13 else 14
        rows[footY][5] = '1'; rows[footY][10] = '1'
        val eyeY = (7 + yShift).coerceIn(2, 13)
        rows[eyeY][5] = '3'; rows[eyeY][10] = '3'
        rows[eyeY + 1][5] = '#'; rows[eyeY + 1][10] = '#'

        val out = Array(16) { y -> rows[y].copyOf() }
        val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        for (y in 1..14) {
            for (x in 1..14) {
                if (rows[y][x] == '.' && dirs.any { (dx, dy) -> rows[y + dy][x + dx] != '.' && rows[y + dy][x + dx] != '#' }) {
                    out[y][x] = '#'
                }
            }
        }
        return Array(16) { y -> String(out[y]) }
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

    private val PIKACHU_0 = arrayOf(
        "................", ".##..........##.", ".#1#........#1#.", "..#1#..##..#1#..",
        "..#11##11##11#..", "...#11111111#...", "...#1#1111#1#...", "..#1111111111#..",
        "..#E111##111E#..", "...#11111111#...", "...#11111111#...", "..#1111111111#..",
        "..#1111111111#..", "...#111..111#...", "...###....###...", "................"
    )
    private val PIKACHU_1 = arrayOf(
        "##............##", "#1#..........#1#", ".#1#...##...#1#.", "..#11##11##11#..",
        "...#11111111#...", "...#1#1111#1#...", "..#1111111111#..", "..#E111##111E#..",
        "...#11111111#...", "..#1111111111#..", "..#1111111111#..", "...#111..111#...",
        "..#11#....#11#..", "..###......###..", "................", "................"
    )
    private val CYNDAQUIL_0 = arrayOf(
        "................", "......E..E......", "....#EE##EE#....", "...#22222222#...",
        "..#2222222222#..", "..#2222##2222#..", "..#2221111222#..", "...#11111111#...",
        "...#11111111#...", "..#1111111111#..", "..#1111111111#..", "...#11111111#...",
        "...#111..111#...", "...###....###...", "................", "................"
    )
    private val CYNDAQUIL_1 = arrayOf(
        "....E..EE..E....", "...#EEEEEEEE#...", "..#2222222222#..", "..#2222##2222#..",
        "..#2221111222#..", "...#11111111#...", "...#11111111#...", "..#1111111111#..",
        "..#1111111111#..", "...#11111111#...", "...#111..111#...", "..#11#....#11#..",
        "..###......###..", "................", "................", "................"
    )
    private val EEVEE_0 = arrayOf(
        "................", ".##..........##.", ".#1#........#1#.", ".#11#..##..#11#.",
        "..#11##11##11#..", "...#11111111#...", "...#1#1111#1#...", "...#11111111#...",
        "..#3333333333#..", "..#3333333333#..", "...#11111111#...", "...#11111111#...",
        "...#111..111#...", "...###....###...", "................", "................"
    )
    private val EEVEE_1 = arrayOf(
        "##............##", "#1#..........#1#", "#11#...##...#11#", "..#11##11##11#..",
        "...#11111111#...", "...#1#1111#1#...", "...#11111111#...", "..#3333333333#..",
        "..#3333333333#..", "...#11111111#...", "...#11111111#...", "...#111..111#...",
        "..#11#....#11#..", "..###......###..", "................", "................"
    )
    private val SPRIGATITO_0 = arrayOf(
        "................", ".##..........##.", ".#1#........#1#.", "..#1#..##..#1#..",
        "..#11##11##11#..", "...#11111111#...", "...#E111111E#...", "...#11122111#...",
        "....#222222#....", "...#11111111#...", "...#11111111#...", "...#111..111#...",
        "...###....###...", "................", "................", "................"
    )
    private val SPRIGATITO_1 = arrayOf(
        "##............##", "#1#..........#1#", ".#1#...##...#1#.", "..#11##11##11#..",
        "...#11111111#...", "...#E111111E#...", "...#11122111#...", "....#222222#....",
        "...#11111111#...", "...#11111111#...", "...#111..111#...", "..#11#....#11#..",
        "..###......###..", "................", "................", "................"
    )
}
