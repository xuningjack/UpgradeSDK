package com.jack.upgrade.utils

import com.jack.utils.EncryptUtil

object Md5Util {
    @JvmStatic
    fun md5(input: String): String = EncryptUtil.md5(input)
}
