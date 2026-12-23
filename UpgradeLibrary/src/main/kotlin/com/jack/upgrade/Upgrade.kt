package com.jack.upgrade

import com.google.gson.annotations.Expose
import com.google.gson.annotations.SerializedName
import java.io.Serializable

data class Upgrade(
    @Expose
    @SerializedName("minCode")
    val minCode: Int = 0,
    @Expose
    @SerializedName("badCode")
    val badCode: String? = null
) : Serializable {
    fun shouldForceUpdate(currentVersionCode: Long): Boolean {
        if (minCode > 0 && currentVersionCode < minCode) {
            return true
        }
        val badList = badCode?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        return badList.any { it == currentVersionCode.toString() }
    }
}
