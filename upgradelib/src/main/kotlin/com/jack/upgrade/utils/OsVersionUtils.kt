package com.jack.upgrade.utils

import android.os.Build

object OsVersionUtils {
    @JvmStatic
    fun hasNougat(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

    @JvmStatic
    fun hasOreo(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    @JvmStatic
    fun hasPie(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    @JvmStatic
    fun hasQ(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    @JvmStatic
    fun hasR(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    @JvmStatic
    fun hasS(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    @JvmStatic
    fun hasTiramisu(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @JvmStatic
    fun hasUpsideDownCake(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    @JvmStatic
    fun hasVanillaIceCream(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM

    @JvmStatic
    fun hasBaklava(): Boolean = Build.VERSION.SDK_INT >= 36

    @JvmStatic
    fun hasCinnamonBun(): Boolean = Build.VERSION.SDK_INT >= 37
}
