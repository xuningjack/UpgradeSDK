package com.jack.upgrade.utils.string

import java.util.regex.Pattern

object PatternUtils {
    const val URL_PATTERN = "(http|https)://[a-zA-Z0-9._~:/?#\\[\\]@!$&'()*+,;=%-]+"
    private val compiledPattern: Pattern = Pattern.compile(URL_PATTERN, Pattern.CASE_INSENSITIVE)

    @JvmStatic
    fun extractUrls(text: String): List<String> {
        val matcher = compiledPattern.matcher(text)
        val result = mutableListOf<String>()
        while (matcher.find()) {
            result.add(matcher.group())
        }
        return result
    }

    @JvmStatic
    fun replaceUrls(text: String, replacement: String): Pair<String, List<String>> {
        val matcher = compiledPattern.matcher(text)
        val links = mutableListOf<String>()
        val buffer = StringBuffer()
        while (matcher.find()) {
            links.add(matcher.group())
            matcher.appendReplacement(buffer, replacement)
        }
        matcher.appendTail(buffer)
        return buffer.toString() to links
    }
}
