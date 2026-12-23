package com.jack.upgrade.utils.viewmapping

import androidx.annotation.IdRes

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD, AnnotationTarget.CLASS)
annotation class ViewMapping(@IdRes val id: Int)
