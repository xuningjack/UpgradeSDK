package com.jack.upgrade.bean

import com.google.gson.annotations.Expose
import com.google.gson.annotations.SerializedName

data class StandardBaseResult<T>(
    @Expose
    @SerializedName("code")
    val code: Int = DEFAULT_CODE,
    @Expose
    @SerializedName("msg")
    val message: String? = null,
    @Expose
    @SerializedName("result")
    val result: T? = null
) {
    companion object {
        const val DEFAULT_CODE = -1
        const val NETWORK_UNAVAILABLE_CODE = -2
    }
}
