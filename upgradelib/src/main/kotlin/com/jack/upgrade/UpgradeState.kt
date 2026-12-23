package com.jack.upgrade

import com.jack.upgrade.bean.UpgradeInfo
import java.io.File

sealed interface UpgradeState {
    data object Idle : UpgradeState
    data object Checking : UpgradeState
    data class UpToDate(val extraData: String = "") : UpgradeState
    data class UpdateAvailable(
        val info: UpgradeInfo,
        val isForce: Boolean
    ) : UpgradeState

    data class Downloading(
        val readBytes: Long,
        val totalBytes: Long,
        val isPatch: Boolean
    ) : UpgradeState {
        val progressPercent: Int
            get() = if (totalBytes > 0L) ((readBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
    }

    data object MergingPatch : UpgradeState

    data class InstallPermissionRequired(
        val apkFile: File,
        val isForce: Boolean
    ) : UpgradeState

    data class Installing(
        val apkFile: File,
        val isForce: Boolean
    ) : UpgradeState

    data class Completed(
        val apkFile: File,
        val isForce: Boolean
    ) : UpgradeState

    data class Failed(
        val errorCode: Int,
        val message: String,
        val isForce: Boolean = false
    ) : UpgradeState
}
