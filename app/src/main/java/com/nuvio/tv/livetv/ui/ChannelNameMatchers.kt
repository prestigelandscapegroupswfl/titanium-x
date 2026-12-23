// Kaynak: NuvioPlusIPTV (github.com/homelessbrian/NuvioPlusIPTV, GPL-3.0), nuvioplus/dev 7e76e57bb. Canlı TV modu için alındı.
package com.nuvio.tv.livetv.ui

import java.util.regex.Matcher

/** Reuse Android's native regex matchers within one channel-index build. */
internal class ChannelNameMatchers {
    private val matchers = HashMap<Regex, Matcher>()

    fun forText(pattern: Regex, value: String): Matcher =
        matchers.getOrPut(pattern) { pattern.toPattern().matcher("") }.reset(value)
}
