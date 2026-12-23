package com.nuvio.tv.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.nuvio.tv.core.player.SubtitleFont
import com.nuvio.tv.core.player.SubtitleFontStore
import java.io.File
import java.io.RandomAccessFile

/**
 * Family for a font imported from a phone. `FontFamily(Typeface)` ignores the requested weight,
 * so titles came out as thin as body text. Here the other imported weights of the same family
 * (Regular, Medium, SemiBold...) are used together, a variable font supplies its own weights,
 * and Compose emboldens a lone regular file for bold text.
 */
internal fun importedFontFamily(
    store: SubtitleFontStore,
    fontId: String,
    imported: List<SubtitleFont>
): FontFamily? {
    val typeface = store.typeface(fontId) ?: return null
    val file = store.fontFile(fontId) ?: return FontFamily(typeface)
    val face = readFontFace(file) ?: return FontFamily(typeface)

    val range = face.variableWeights
    if (range != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val variable = VARIABLE_WEIGHTS.map { it.coerceIn(range) }.distinct().mapNotNull { weight ->
            runCatching {
                Typeface.Builder(file).setFontVariationSettings("'wght' $weight").build()
            }.getOrNull()?.let { LoadedFont(it, FontWeight(weight)) }
        }
        if (variable.isNotEmpty()) return FontFamily(variable)
    }

    val siblings = imported.mapNotNull { font ->
        if (font.id == fontId) return@mapNotNull null
        val sibling = store.fontFile(font.id)?.let(::readFontFace) ?: return@mapNotNull null
        if (sibling.family != face.family || sibling.italic != face.italic || sibling.variableWeights != null) {
            return@mapNotNull null
        }
        store.typeface(font.id)?.let { LoadedFont(it, FontWeight(sibling.weight)) }
    }
    return FontFamily((listOf(LoadedFont(typeface, FontWeight(face.weight))) + siblings).distinctBy { it.weight })
}

private val VARIABLE_WEIGHTS = listOf(400, 500, 600, 700)

/** Holds the typeface itself, so removing the font file cannot break text already on screen. */
private class LoadedFont(
    val typeface: Typeface,
    override val weight: FontWeight
) : AndroidFont(FontLoadingStrategy.Blocking, Loader, FontVariation.Settings()) {
    override val style: FontStyle = FontStyle.Normal

    private object Loader : TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont): Typeface = (font as LoadedFont).typeface
        override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface = loadBlocking(context, font)
    }
}

internal data class FontFace(
    val family: String,
    val weight: Int,
    val italic: Boolean,
    /** Range of the weight axis; null for a static font. */
    val variableWeights: IntRange?
)

/** Reads only the tables it needs: imported fonts can be up to 10 MB and this runs at startup. */
internal fun readFontFace(file: File): FontFace? = runCatching {
    RandomAccessFile(file, "r").use { input ->
        input.seek(4)
        val tableCount = input.readUnsignedShort()
        input.seek(12)
        val header = ByteArray(tableCount * 16).also(input::readFully)
        val tables = (0 until tableCount).associate { index ->
            val record = index * 16
            header.decodeToString(record, record + 4) to header.uint32(record + 8)
        }

        val os2 = tables.getValue("OS/2")
        input.seek(os2 + 4)
        val weight = input.readUnsignedShort().coerceIn(1, 1000)
        input.seek(os2 + 62)
        val italic = input.readUnsignedShort() and 1 != 0

        FontFace(
            family = input.readFamilyName(tables.getValue("name")) ?: return@use null,
            weight = weight,
            italic = italic,
            variableWeights = tables["fvar"]?.let { input.readWeightAxis(it) }
        )
    }
}.getOrNull()

/** Typographic family (id 16), or the plain family (id 1) when all weights already share it. */
private fun RandomAccessFile.readFamilyName(table: Long): String? {
    seek(table + 2)
    val count = readUnsignedShort()
    val strings = table + readUnsignedShort()
    val names = mutableMapOf<Int, Pair<Long, Int>>()
    repeat(count) {
        val platform = readUnsignedShort()
        skipBytes(4)
        val nameId = readUnsignedShort()
        val length = readUnsignedShort()
        val offset = readUnsignedShort()
        // Windows names, always UTF-16BE; every font Android accepts in practice has them.
        if (platform == 3 && (nameId == 1 || nameId == 16)) names.putIfAbsent(nameId, strings + offset to length)
    }
    val (start, length) = names[16] ?: names[1] ?: return null
    seek(start)
    return String(ByteArray(length).also(::readFully), Charsets.UTF_16BE).trim().takeIf { it.isNotEmpty() }
}

private fun RandomAccessFile.readWeightAxis(table: Long): IntRange? {
    seek(table + 4)
    val axes = table + readUnsignedShort()
    skipBytes(2)
    val axisCount = readUnsignedShort()
    val axisSize = readUnsignedShort()
    repeat(axisCount) { index ->
        seek(axes + index * axisSize)
        val tag = ByteArray(4).also(::readFully).decodeToString()
        val min = readInt() shr 16
        skipBytes(4)
        val max = readInt() shr 16
        if (tag == "wght" && min in 1..max && max <= 1000) return min..max
    }
    return null
}

private fun ByteArray.uint32(offset: Int): Long =
    (0..3).fold(0L) { value, i -> (value shl 8) or (this[offset + i].toLong() and 255) }
