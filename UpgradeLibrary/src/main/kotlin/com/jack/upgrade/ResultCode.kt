package com.jack.upgrade

object ResultCode {
    const val UPDATE_SUCCESS = 1
    const val UPDATE_FAIL_SIGN = -1
    const val UPDATE_FAIL_PATCH_ERROR = -2
    const val UPDATE_FAIL_GET_SOURCE = -3
    const val UPDATE_FAIL_NEW_APK_PATH_NOT_EXISTS = -4
    const val UPDATE_FAIL_PATCH_PATH_NOT_EXISTS = -5

    const val UPGRADE_API_SUCCESS = 0
    const val UPGRADE_NEED_UPDATE = 1
    const val UPGRADE_NO_NEED_UPDATE = 0
    const val UPGRADE_FORCE_UPDATE = "1"
    const val UPGRADE_NO_FORCE_UPDATE = "0"
    const val UPGRADE_API_NEED_VALID_TIME = 5
    const val UPGRADE_API_FAILED_ID_ERROR = 1000
    const val UPGRADE_API_FAILED_PARAM_ERROR = 1001
    const val UPGRADE_API_FAILED_VERSION_ERROR = 1002
    const val UPGRADE_API_FAILED_SERVER_ERROR = 2000
}
