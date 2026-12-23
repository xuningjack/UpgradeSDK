package com.jack.upgrade.utils

import androidx.core.content.FileProvider

/**
 * 专用 FileProvider 子类，避免与宿主 App 自定义的 FileProvider 发生 Manifest Merger 冲突。
 */
class UpgradeFileProvider : FileProvider()
