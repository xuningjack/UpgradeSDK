package com.upgrade.net;


import android.content.Context;
import android.text.TextUtils;
import com.google.gson.reflect.TypeToken;
import com.tools.utils.LogUtils;
import com.upgrade.Constants;
import com.upgrade.bean.StandardBaseResult;
import com.upgrade.bean.UpgradeInfo;
import com.upgrade.utils.DeviceUtil;
import com.upgrade.utils.Md5Util;
import com.upgrade.utils.StringUtil;

import java.io.File;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class Downloader {

    private volatile static Downloader INSTANCE;

	private int mAppId;
	private String mAppKey;
	private String mUserToken = "defaultToken";

    private Context mContext;
	private HttpConnection mHttpConnection;

    private Downloader(Context context) {
        mContext = context.getApplicationContext();
        mHttpConnection = new HttpConnection();
    }

    public static Downloader getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (Downloader.class) {
                if (INSTANCE == null) {
                    INSTANCE = new Downloader(context);
                }
            }
        }
        return INSTANCE;
    }

	protected String getPostResultContent(String url, HashMap<String, String> headerParams, Map<String, String> formParams, boolean isUseHttps) {
		return getResultContentWithHeader(url, headerParams, formParams, -1, -1, HttpConnection.CHARSET_UTF8, HttpRequest.METHOD_POST, isUseHttps);
	}

	protected String getResultContentWithHeader(String url, HashMap<String, String> headerParams, Map<String, String> formParams, int connectTimeOut, int readTimeOut, final String encode, short method, boolean isUseHttps) {
		HttpRequest request = new HttpRequest(mContext, url, method, formParams);
		if (isUseHttps) {
			request.updateUrlForHttps();
		}
		if (headerParams != null && !headerParams.isEmpty()) {
			request.setHeaderParams(headerParams);
		}
		request.setParamEncoder(new HttpRequest.ParamEncoder() {

			@Override
			public String encodeParams(Map<String, String> params) {
				try {
					return Downloader.this.encodeParams(params, encode);
				} catch (UnsupportedEncodingException e) {
					e.printStackTrace();
				}
				return "";
			}
		});
		if (connectTimeOut > -1) {
			request.setConnectTimeOut(connectTimeOut);
		}
		if (readTimeOut > -1) {
			request.setReadTimeOut(readTimeOut);
		}
		String content = mHttpConnection.getContent(request);
		return content;
	}

	protected <T> StandardBaseResult<T> sendStandardPostRequest(String url, HashMap<String, String> headerParams, Map<String, String> requestParams, boolean isUseHttps, TypeToken<StandardBaseResult<T>> typeToken) {
		StandardBaseResult<T> result = new StandardBaseResult<T>();
		LogUtils.i(Constants.LOG_TAG, "net_request_info:" + "[url:" + url + "][headerParams:" + headerParams.toString() + "][requestParams:" + requestParams.toString() + "][isUseHttps:" + isUseHttps + "]");
		String jsonStr = getPostResultContent(url, headerParams, requestParams, isUseHttps);
		LogUtils.i(Constants.LOG_TAG, "net_response_info:" + "[responseStr:" + jsonStr + "][requestUrl:" + url + "]");
		if (TextUtils.isEmpty(jsonStr)) {
			return result;
		}
		try {
			result = JsonHelper.getResultBean(jsonStr, typeToken);
		} catch (Exception e) {
			LogUtils.d(Constants.LOG_TAG, "sendStandardPostRequest " + e.getMessage());
		}
		return result;
	}

	public void initAppBaseInfo(int appId, String appKey) {
		this.mAppId = appId;
		this.mAppKey = appKey;
	}

	public void setUserInfo(String userToken) {
		this.mUserToken = userToken;
	}

	/**
	 * 更新检查
	 * @param userId
	 * @param versionCode
	 * @param isPatchUpdate
	 * @param validTime
	 * @return
	 */
	public StandardBaseResult<UpgradeInfo> checkUpgrade(String userId, String versionCode, String isPatchUpdate, long validTime) {
		HashMap<String, String> requestParams = new HashMap<String, String>();
		requestParams.put("user_id", userId);
		requestParams.put("version_code", versionCode);
		requestParams.put("is_patch_update", isPatchUpdate);

		String expiresParam = getParamExpires(DownloadParams.API_PARAM_EXPIRES_TIME_INTERVAL, validTime);
		String signParam = getParamSign(requestParams, expiresParam);
		HashMap<String, String> headerParams = getHeaderParams(versionCode, signParam, DeviceUtil.getUniqueId(mContext), expiresParam);

		return sendStandardPostRequest(DownloadParams.getAppCheckUpgradeApi(), headerParams, requestParams, false,
				new TypeToken<StandardBaseResult<UpgradeInfo>>() {
				});
	}

    public boolean downloadFile(String fileLocalPath, String fileUrl, DownloadHandler handler) {
        if (TextUtils.isEmpty(fileLocalPath)) {
            return false;
        }
        if (TextUtils.isEmpty(fileUrl)) {
            return false;
        }
        final File packageFile = new File(fileLocalPath);
        Map<String, String> params = new HashMap<String, String>();
        HttpRequest httpRequest = new HttpRequest(mContext, fileUrl, HttpRequest.METHOD_GET, params);
		if(packageFile.exists()) {
			packageFile.delete();
		}
		return mHttpConnection.downloadFile(httpRequest, packageFile, handler);
	}

	public void cancelDownload() {
		mHttpConnection.cancelDownload();
	}

	/**
	 * 编码处理．
	 *
	 * @throws UnsupportedEncodingException
	 */
	protected String encodeParams(Map<String, String> params, String encode) throws UnsupportedEncodingException {
		if (params == null) {
			return null;
		}
		StringBuilder sb = new StringBuilder();
		if (StringUtil.isNullOrEmpty(encode))
			encode = HttpConnection.CHARSET_UTF8;
		for (String key : params.keySet()) {
			String value = params.get(key);
			if (!StringUtil.isNullOrEmpty(value)) {
				sb.append(key).append("=").append(URLEncoder.encode(value, encode)).append("&");
			}
		}
		if (sb.length() > 1) {
			sb.deleteCharAt(sb.length() - 1);
		}
		return sb.toString();
	}

	protected String getParamExpires(int expiresTimeInterval, long validTime) {
		if(validTime != 0) {
			return String.valueOf(validTime + expiresTimeInterval / 1000);
		}
		return String.valueOf((System.currentTimeMillis() + expiresTimeInterval) / 1000);
	}

	protected HashMap<String, String> getHeaderParams(String versionCode, String sign, String deviceId, String expires) {
		HashMap<String, String> headerParams = new HashMap<String, String>();
		headerParams.put("User-Agent", "UpgradeHelper_" + mAppId + " " +  versionCode);
		headerParams.put("Authorization", DownloadParams.API_PARAM_RULE_VERSION + " app_id=" + mAppId + "&app_token=" + mUserToken + "&app_sign=" + sign + "&app_device=" +  deviceId + "&app_expires=" + expires);
		return headerParams;
	}

	protected String getParamSign(HashMap<String, String> params, String expires) {
		StringBuilder businessParamsBuilder = new StringBuilder();
		Object[] keys = params.keySet().toArray();
		Arrays.sort(keys);
		for (int i = 0; i < keys.length; i++) {
			businessParamsBuilder.append(keys[i]).append("=").append(params.get(keys[i]));
			if(i < keys.length - 1) {
				businessParamsBuilder.append("&");
			}
		}
		String signSourceStr = businessParamsBuilder.toString() + mUserToken + mAppKey + expires;
		return Md5Util.md5(signSourceStr);
	}
}
