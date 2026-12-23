package com.jack.upgrade.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.jack.upgrade.Constants
import com.jack.utils.LogUtils

/**
 * 接收 PackageInstaller Session 的异步安装状态回调。
 */
class UpgradeInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirmIntent) }
                        .onFailure { LogUtils.e(Constants.LOG_TAG, "Failed to launch system install confirmation", it) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                LogUtils.i(Constants.LOG_TAG, "PackageInstaller session succeeded")
            }
            else -> {
                LogUtils.e(Constants.LOG_TAG, "PackageInstaller failed: status=$status msg=$message")
            }
        }
    }
}
