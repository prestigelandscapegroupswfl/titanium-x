package com.nuvio.tv.core.util

import android.content.Context
import com.nuvio.tv.R

/** "Ends at 23:40"; in Turkish "23:40'ta biter", with the suffix the time takes when read aloud. */
fun endsAtLabel(context: Context, time: String): String =
    if (context.resources.configuration.locales[0].language == "tr") {
        time + turkishLocativeSuffix(time) + " biter"
    } else {
        context.getString(R.string.player_ends_at, time)
    }

/**
 * Turkish locative suffix for a clock time as it is read aloud: "23:40'ta", "23:45'te",
 * "21:00'de". The last spoken number word decides the vowel and the consonant.
 */
private fun turkishLocativeSuffix(time: String): String {
    val digits = Regex("""(\d{1,2})[:.](\d{2})\s*$""").find(time.trim()) ?: return "'de"
    val hour = digits.groupValues[1].toInt()
    val minute = digits.groupValues[2].toInt()
    val spoken = if (minute != 0) minute else hour
    if (spoken == 0) return "'da" // sıfır
    val ones = spoken % 10
    return when (if (ones != 0) ones else spoken) {
        1, 2, 7, 8 -> "'de"   // bir, iki, yedi, sekiz
        3, 4, 5 -> "'te"      // üç, dört, beş
        6, 9 -> "'da"         // altı, dokuz
        10, 30 -> "'da"       // on, otuz
        20, 50 -> "'de"       // yirmi, elli
        40 -> "'ta"           // kırk
        else -> "'de"
    }
}
