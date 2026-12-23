# Keep ViewMapping annotation and annotated fields
-keep @interface com.jack.utils.viewmapping.ViewMapping
-keepclassmembers class * {
    @com.jack.utils.viewmapping.ViewMapping <fields>;
}
-keepattributes RuntimeVisibleAnnotations
