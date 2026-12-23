package com.jack.upgrade.net

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken

object JsonHelper {
    private val gson: Gson = GsonBuilder()
        .excludeFieldsWithoutExposeAnnotation()
        .create()

    @JvmStatic
    fun <T> fromJson(json: String, typeToken: TypeToken<T>): T? {
        if (json.isBlank()) return null
        return gson.fromJson(json, typeToken.type)
    }

    @JvmStatic
    fun toJson(value: Any): String = gson.toJson(value)
}
