package com.jack.upgrade.utils

object Preconditions {
    @JvmStatic
    fun <T> checkNotNull(value: T?, message: String = "value is null"): T {
        if (value == null) {
            throw NullPointerException(message)
        }
        return value
    }

    @JvmStatic
    fun checkArgument(check: Boolean, message: String) {
        if (!check) {
            throw IllegalArgumentException(message)
        }
    }

    @JvmStatic
    fun checkState(check: Boolean, message: String) {
        if (!check) {
            throw IllegalStateException(message)
        }
    }
}
