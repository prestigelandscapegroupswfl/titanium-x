package com.nuvio.tv.data.iptv

import com.nuvio.tv.core.debrid.DebridStreamTemplateEngine

/**
 * The IPTV VOD source card, written by the user's own AIOStreams templates (name and
 * description, verbatim) through the app's AIOStreams-style template engine. Only the fields an
 * Xtream provider can fill are given; the rest stay empty, and lines left with nothing to say are
 * dropped (no empty brackets or lone symbols).
 */
internal object IptvStreamTemplates {
    data class Card(val name: String, val description: String)

    private val engine = DebridStreamTemplateEngine()

    fun render(
        resolution: String?,
        visualTags: List<String>,
        network: String,
        title: String,
        seasonEpisode: List<String>?,
        audioTags: List<String>,
        audioChannels: List<String>,
        languages: List<String>,
        sizeBytes: Long?
    ): Card {
        val values = mapOf<String, Any?>(
            "stream.resolution" to resolution,
            "stream.visualTags" to visualTags.takeIf { it.isNotEmpty() },
            "stream.network" to network,
            "stream.title" to title,
            "stream.library" to false,
            "stream.seasonEpisode" to seasonEpisode?.takeIf { it.isNotEmpty() },
            "stream.audioTags" to audioTags.takeIf { it.isNotEmpty() },
            "stream.audioChannels" to audioChannels.takeIf { it.isNotEmpty() },
            "stream.uLanguages" to languages.takeIf { it.isNotEmpty() },
            "stream.uSmallLanguageCodes" to languages.map { smallCode(it) }.takeIf { it.isNotEmpty() },
            "stream.seasonPack" to false,
            "stream.size" to (sizeBytes ?: 0L),
            "stream.folderSize" to 0L,
            // No debrid here: never " Download".
            "service.cached" to true
        )
        return Card(
            name = tidy(engine.render(NAME, values)),
            description = tidy(engine.render(DESCRIPTION, values))
        )
    }

    private fun tidy(text: String): String =
        text.lines()
            .map { it.trimEnd() }
            .filter { line -> line.any { it != ' ' && it != '[' && it != ']' } }
            .joinToString("\n")
            .trim()

    /** "tur" / "tr" → "ᴛʀ", as AIOStreams writes small language codes. */
    private fun smallCode(language: String): String {
        val code = when (val l = language.lowercase()) {
            "tur" -> "tr"
            "eng" -> "en"
            "ger", "deu" -> "de"
            "fre", "fra" -> "fr"
            "spa" -> "es"
            "ita" -> "it"
            "rus" -> "ru"
            "ara" -> "ar"
            "jpn" -> "ja"
            "kor" -> "ko"
            else -> l.take(2)
        }
        return code.map { SMALL_CAPS[it] ?: it.uppercaseChar() }.joinToString("")
    }

    private val SMALL_CAPS: Map<Char, Char> = "abcdefghijklmnopqrstuvwxyz"
        .zip("ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ")
        .toMap()

    /** The user's AIOStreams name template (21 December 2026), verbatim. */
    private const val NAME = """{stream.resolution::exists["{stream.subtitles::~Turkish["🇹🇷 "||""]}✧ {stream.resolution::replace('2160p','4K')}"||"NA"]}{service.cached::isfalse[" Download"||""]} {stream.visualTags::exists["✧ {stream.visualTags::join(' · ')::replace('DV','DV')::replace('HDR','HDR')}  "||""]}"""

    /** The user's AIOStreams description template (21 December 2026), verbatim. */
    private const val DESCRIPTION = """{stream.edition::exists::and::stream.visualTags::~IMAX::isfalse::or::stream.network::exists::or::stream.message::exists::or::stream.upscaled::istrue::or::stream.repack::istrue::or::stream.uncensored::istrue::or::stream.unrated::istrue["★ "||""]}{stream.network::=Netflix["🍿 NETFLIX"||""]}{stream.network::=Disney["🏰 DISNEY"||""]}{stream.network::=HBO["📺 HBO"||""]}{stream.network::=HMAX["📺 HBO"||""]}{stream.network::=Amazon["📦 AMAZON"||""]}{stream.network::=Apple TV["🍎 APPLE TV"||""]}{stream.network::exists::and::stream.network::~Netflix::isfalse::and::stream.network::~Disney::isfalse::and::stream.network::~HBO::isfalse::and::stream.network::~Amazon::isfalse::and::stream.network::~Apple TV::isfalse["{stream.network}"||""]}{stream.upscaled::istrue["▸Upscaled◂"||""]}{stream.remastered::istrue::and::stream.edition::~Remastered::isfalse["▸Remastered◂"||""]}{stream.uncensored::istrue["▸Uncensored◂"||""]}{stream.repack::istrue["▸Repacked◂"||""]}{stream.unrated::istrue["▸Unrated◂"||""]}{stream.edition::exists::and::stream.visualTags::~IMAX::isfalse["▸{stream.edition::replace('Theatrical','Theatrical Cut')}◂ "||""]}
{stream.title::exists::and::stream.library::isfalse["▤  {stream.title}"||""]}{stream.title::exists::and::stream.library::istrue["☁︎  {stream.title} "||""]}{stream.seasonEpisode::exists[" {stream.seasonEpisode::join(' · ')}"||""]}
{stream.message::~Download["\n{stream.message::replace('Download the stream above via your browser','⭳ Click to DL stream')} "||""]}
{stream.audioTags::exists["♬  {stream.audioTags::join(' · ')}  "||""]}{stream.audioChannels::exists["☊  {stream.audioChannels::join(' · ')}  "||""]}{stream.uLanguages::exists["⚐  {stream.uSmallLanguageCodes::join(' · ')::replace('ᴅᴜᴀʟ ᴀᴜᴅɪᴏ','ᴅᴜᴏ')::replace('ᴅᴜʙʙᴇᴅ','ᴅᴜʙ')}"||""]}
{stream.seasonPack::istrue::and::stream.size::>0["⧉  "||""]}{stream.seasonPack::isfalse::and::stream.size::>0["◧  "||""]}[ {stream.size::>0["{stream.size::bytes}"||""]}{stream.folderSize::>0[" / {stream.folderSize::rbytes}"||""]} ]{stream.releaseGroup::exists[" · {stream.releaseGroup}"||""]}
{stream.indexer::exists::and::stream.type::=usenet[" · {stream.indexer}"||""]}{stream.message::~Download["{tools.removeLine}\n"||""]}
{stream.message::exists["✎ "||""]}{stream.message::exists["▸{stream.message}. "||""]}{stream.message::~Download["{tools.removeLine}"||""]}"""
}
