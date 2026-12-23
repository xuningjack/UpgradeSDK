package com.jack.upgrade.utils

object StringUtil {
    @JvmStatic
    fun isNullOrEmpty(text: String?): Boolean = text.isNullOrEmpty() || text == "null"

    @JvmStatic
    fun validate(input: String?): String = input.orEmpty()
}
