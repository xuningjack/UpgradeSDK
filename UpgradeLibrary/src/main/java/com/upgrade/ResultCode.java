package com.upgrade;

public class ResultCode {

	// 合成成功
	public static final int UPDATE_SUCCESS = 1;
	// 合成的APK签名和已安装的签名不一致
	public static final int UPDATE_FAIL_SING = -1;
	// 合成失败
	public static final int UPDATE_FAIL_PATCH_ERROR = -2;
	// 获取源文件失败
	public static final int UPDATE_FAIL_GET_SOURCE = -3;
	// 新Apk文件目录不存在
	public static final int UPDATE_FAIL_NEW_APK_PATH_NOT_EXISTS = -4;
	// Patch文件不存在
	public static final int UPDATE_FAIL_PATCH_PATH_NOT_EXISTS = -5;

	public static final int UPGRADE_API_SUCCESS = 0;
	public static final int UPGRADE_NEED_UPDATE = 1;
	public static final int UPGRADE_NO_NEED_UPDATE = 0;
	public static final String UPGRADE_FORCE_UPDATE = "1";
	public static final String UPGRADE_NO_FORCE_UPDATE = "0";
	public static final int UPGRADE_API_NEED_VALID_TIME = 5;
	public static final int UPGRADE_API_FAILED_ID_ERROR = 1000;
	public static final int UPGRADE_API_FAILED_PARAM_ERROR = 1001;
	public static final int UPGRADE_API_FAILED_VERSION_ERROR = 1002;
	public static final int UPGRADE_API_FAILED_SERVER_ERROR = 2000;
}
