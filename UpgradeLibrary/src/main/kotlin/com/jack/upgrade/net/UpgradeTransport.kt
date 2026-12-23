package com.jack.upgrade.net

import com.jack.upgrade.bean.StandardBaseResult
import com.jack.upgrade.bean.UpgradeInfo
import java.io.File

/**
 * 网络传输与下载抽象层（依赖倒置 DIP），便于注入自定义网络栈、离线演练或单元测试。
 */
interface UpgradeTransport {
    suspend fun checkUpgrade(
        userId: String,
        versionCode: Long,
        isPatchUpdate: String,
        validTime: Long
    ): StandardBaseResult<UpgradeInfo>

    suspend fun downloadFile(
        fileUrl: String,
        targetFile: File,
        expectedSha256: String? = null,
        onProgress: (readBytes: Long, totalBytes: Long) -> Unit
    ): Boolean

    fun cancelActiveDownload()
}
