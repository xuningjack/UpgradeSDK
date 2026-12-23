# Keep JNI bridge methods
-keepclasseswithmembernames class com.jack.upgrade.utils.PatchUtils {
    native <methods>;
}

# Keep Gson serialized models
-keep class com.jack.upgrade.Upgrade { *; }
-keep class com.jack.upgrade.bean.** { *; }
-keepattributes Signature, *Annotation*

# Keep public SDK entry points and Manifest components
-keep class com.jack.upgrade.UpgradeManager { *; }
-keep class com.jack.upgrade.UpgradeConfig { *; }
-keep class com.jack.upgrade.UpgradeDialogActivity { *; }
-keep class com.jack.upgrade.utils.UpgradeFileProvider { *; }
-keep class com.jack.upgrade.utils.UpgradeInstallReceiver { *; }
