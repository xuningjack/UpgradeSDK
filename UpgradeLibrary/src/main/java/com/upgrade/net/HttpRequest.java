package com.upgrade.net;

import android.content.Context;
import android.net.ConnectivityManager;


import com.upgrade.utils.NetworkUtil;
import com.upgrade.utils.StringUtil;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;

public class HttpRequest {
	public static final short METHOD_GET = 0;
	public static final short METHOD_POST = 1;
	public static final short METHOD_PUT = 2;
	public static final short METHOD_DELETE = 3;

	public static final String DEFAULT_ENCODE = "UTF-8";
	public static final int DEFAULT_CONNECT_TIMEOUT = 25000;// 25 * 1000ms
	public static final int DEFAULT_READ_TIMEOUT = 25000;// 25 * 1000ms

	public static final String DEFAULT_URLENCODE = "application/x-www-form-urlencoded;charset=UTF-8";
	public static final String DEFAULT_USER_AGENT = "Mozilla/4.0 (compatible; MSIE 8.0; Windows NT 6.1; Trident/4.0; SLCC2; .NET CLR 2.0.50727; .NET CLR 3.5.30729; .NET CLR 3.0.30729; .NET4.0C; .NET4.0E)";

	private String encode = HttpRequest.DEFAULT_ENCODE;
	private int connectTimeOut = HttpRequest.DEFAULT_CONNECT_TIMEOUT;
	private int readTimeOut = HttpRequest.DEFAULT_READ_TIMEOUT;
	private String urlEncode = HttpRequest.DEFAULT_URLENCODE;
	private String userAgent = HttpRequest.DEFAULT_USER_AGENT;

	private String respContentType = "";
	// private String apiSecret;

	private String url;
	private short method;
	private Map<String, String> params;
	private HashMap<String, String> headerParams;
	private String referer;

	private Proxy proxy;

	private ParamEncoder paramEncoder = DEFAULT_ENCODER;

	private boolean isHttps;

	public static interface ParamEncoder {
		public String encodeParams(Map<String, String> params);
	}

	public HttpRequest(Context context, String url, short method, Map<String, String> params) {
		this.url = url;
		this.method = method;
		this.params = params;

		final NetworkUtil networkUtil = NetworkUtil.getInstance(context);
		if (networkUtil.getNetworkType() == ConnectivityManager.TYPE_MOBILE) {
			// 对高版本系统的APN问题做单独处理
			if (android.os.Build.VERSION.SDK_INT <= 16) {
				InetSocketAddress socketAddress = networkUtil.getAPNProxy();
				if (socketAddress != null)
					proxy = new Proxy(Proxy.Type.HTTP, socketAddress);
			} else {
				proxy = null;
			}
		} else {
			proxy = null;
		}
	}

	private static ParamEncoder DEFAULT_ENCODER = new ParamEncoder() {
		@Override
		public String encodeParams(Map<String, String> params) {
			if (params == null) {
				return null;
			}
			StringBuilder sb = new StringBuilder();
			for (String key : params.keySet()) {
				String value = params.get(key);
				if (!StringUtil.isNullOrEmpty(value)) {
					sb.append(key).append("=").append(URLEncoder.encode(value)).append("&");
				}
			}
			if (sb.length() > 1)
				sb.deleteCharAt(sb.length() - 1);
			return sb.toString();
		}
	};

	public void setParamEncoder(ParamEncoder paramEncoder) {
		this.paramEncoder = paramEncoder;
	}

	public String getReferer() {
		return referer;
	}

	public void setReferer(String referer) {
		this.referer = referer;
	}

	// public void setApiSecret(String apiSecret) {
	// this.apiSecret = apiSecret;
	// }

	public HashMap<String, String> getHeaderParams() {
		return headerParams;
	}

	public void setHeaderParams(HashMap<String, String> headerParams) {
		this.headerParams = headerParams;
	}

	public void setUrl(String url) {
		this.url = url;
	}

	public String getUrl() {
		return url;
	}

	public short getMethod() {
		return method;
	}

	public Map<String, String> getParams() {
		return params;
	}

	public String getEncode() {
		return encode;
	}

	public void setEncode(String encode) {
		this.encode = encode;
	}

	public int getConnectTimeOut() {
		return connectTimeOut;
	}

	public void setConnectTimeOut(int connectTimeOut) {
		this.connectTimeOut = connectTimeOut;
	}

	public int getReadTimeOut() {
		return readTimeOut;
	}

	public void setReadTimeOut(int readTimeOut) {
		this.readTimeOut = readTimeOut;
	}

	public String getUrlEncode() {
		return urlEncode;
	}

	public void setUrlEncode(String urlEncode) {
		this.urlEncode = urlEncode;
	}

	public String getUserAgent() {
		return userAgent;
	}

	public void setUserAgent(String userAgent) {
		this.userAgent = userAgent;
	}

	public Proxy getProxy() {
		return proxy;
	}

	public void setProxy(Proxy proxy) {
		this.proxy = proxy;
	}

	public String getRespContentType() {
		return respContentType;
	}

	public void setRespContentType(String respContentType) {
		this.respContentType = respContentType;
	}

	public String encodeParams() {
		return paramEncoder.encodeParams(params);
	}

	public boolean isHttps() {
		return isHttps;
	}

	public void updateUrlForHttps() {
		if (!url.startsWith("https:") && url.startsWith("http:")) {
			url = url.replaceFirst("http:", "https:");
			isHttps = true;
		}
	}
}
