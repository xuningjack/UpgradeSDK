package com.jack.upgrade.utils.viewmapping

import android.app.Activity
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

object ViewMappingUtil {
    @JvmStatic
    fun mapView(target: Any, activity: Activity) {
        val annotation = target.javaClass.getAnnotation(ViewMapping::class.java)
            ?: throw IllegalStateException("${target.javaClass.name} missing @ViewMapping")
        val rootView = LayoutInflater.from(activity).inflate(annotation.id, null)
        activity.setContentView(rootView)
        mapView(target, rootView)
    }

    @JvmStatic
    fun mapView(target: Any, rootView: View, depth: Int = 1) {
        var currentClass: Class<*>? = target.javaClass
        var remaining = depth.coerceAtLeast(1)
        while (currentClass != null && remaining > 0) {
            bindFields(target, rootView, currentClass)
            currentClass = currentClass.superclass
            remaining--
        }
    }

    @JvmStatic
    fun mapView(
        target: Any,
        context: Context,
        parent: ViewGroup? = null,
        attachToRoot: Boolean = false
    ): View {
        val annotation = target.javaClass.getAnnotation(ViewMapping::class.java)
            ?: throw IllegalStateException("${target.javaClass.name} missing @ViewMapping")
        val rootView = LayoutInflater.from(context).inflate(annotation.id, parent, attachToRoot)
        mapView(target, rootView)
        return rootView
    }

    private fun bindFields(target: Any, rootView: View, clazz: Class<*>) {
        for (field in clazz.declaredFields) {
            val mapping = field.getAnnotation(ViewMapping::class.java) ?: continue
            val view = rootView.findViewById<View>(mapping.id)
                ?: throw IllegalStateException("View id=${mapping.id} not found for ${field.name}")
            field.isAccessible = true
            field.set(target, view)
        }
    }
}
