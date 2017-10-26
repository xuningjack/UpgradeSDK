package com.upgrade.net;

public class DownloadParams {

	public static String API_DOMAIN;
	public static String API_PATH;
	public static String API_VERSION;
	public static String API_BUSINESS_NAME;
	public static String API_PARAM_RULE_VERSION;
	public static int API_PARAM_EXPIRES_TIME_INTERVAL; //单位:毫秒

    static {
        API_DOMAIN = "http://appsupport.stargame.com";
		API_PATH = "/api/invoke/";
		API_VERSION = "v1";
		API_BUSINESS_NAME = "/check_upgrade";
		API_PARAM_RULE_VERSION = "PWRDAA0.1";
		API_PARAM_EXPIRES_TIME_INTERVAL = 10000;
    }

	public static String APP_CHECK_UPGRADE = API_DOMAIN + API_PATH + API_VERSION + API_BUSINESS_NAME; //检查升级接口

	public static String getAppCheckUpgradeApi() {
		APP_CHECK_UPGRADE = API_DOMAIN + API_PATH + API_VERSION + API_BUSINESS_NAME;
		return APP_CHECK_UPGRADE;
	}

	public static void setAppCheckUpgradeApiDomain(String domain) {
		API_DOMAIN = domain;
	}

	public static void setAppCheckUpgradeApiPath(String path) {
		API_PATH = path;
	}

	public static void setAppCheckUpgradeApiVersion(String Version) {
		API_VERSION = Version;
	}

	public static void setAppCheckUpgradeApiBusinessName(String businessName) {
		API_BUSINESS_NAME = businessName;
	}

	public static void setAppCheckUpgradeApi(String apiUrl) { //自定义检测升级接口地址
		APP_CHECK_UPGRADE = apiUrl;
	}
}
