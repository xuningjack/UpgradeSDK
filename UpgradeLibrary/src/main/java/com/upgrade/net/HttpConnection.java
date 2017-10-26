package com.upgrade.net;

import android.os.Message;
import android.text.TextUtils;
import com.tools.utils.LogUtils;
import com.upgrade.utils.IOUtils;
import com.upgrade.utils.StringUtil;

import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.GZIPInputStream;

public class HttpConnection {
    public static final String CHARSET_UTF8 = "UTF-8";
    private static final String TAG = "AndroidHttpConnection";
    private static final double MAX_IMAGE_SIZE = 1.5 * 1024 * 1024;
    private static final byte[] EMPTY_ARRAY_LIST = {};

    private static String BOUNDARY = UUID.randomUUID().toString();
    private static String PREFIX = "--", LINEND = "\r\n";
    private static String MULTIPART_FROM_DATA = "multipart/form-data";
    private static String SUPPORT_FORMAT = "image/gif, image/x-xbitmap, image/jpeg, image/pjpeg, application/vnd.ms-excel, application/vnd.ms-powerpoint, application/msword, application/x-shockwave-flash, application/x-quickviewplus, */*";

    private static RequestInterceptor mRequestInterceptor;
	private boolean mDownloadCanceled = false;
	private int mHasRead = 0;
    /**
     * Interface hook whereby callers can getInstance access to properties of
     * the HttpUrlConnection and I/O streams. This might be used to check
     * response code, set a content type, or stream content from a source other
     * than the parameter maps. Register with
     * {@link HttpConnection#setRequestInterceptor(RequestInterceptor)}.
     *
     * @author David M. Chandler
     */
    public interface RequestInterceptor {
        /**
         * Called before writing to the OutputStream, so it's possible to set or
         * modify connection properties. This method may be empty. If the
         * implementation completes writing to the OutputStream, it should
         * return true so that BasicHttpClient can close it without reading.
         *
         * @param urlConnection Exposes the current connection
         * @return boolean True if the method wrote to the OutputStream
         * @throws IOException
         */
        boolean onBeforeWrite(HttpURLConnection urlConnection, String content) throws IOException;

        /**
         * Called before reading from the InputStream, so it's possible to check
         * response code or use a custom reader. This method may be empty. If
         * the implementation consumes the InputStream, it should return true so
         * that BasicHttpClient can close it without reading.
         *
         * @param urlConnection Exposes the current connection
         * @return boolean True if the method consumed the InputStream
         * @throws IOException
         */
        boolean onBeforeRead(HttpURLConnection urlConnection) throws IOException;
    }

    public String getContent(HttpRequest request) {

        byte[] bytes = getByteArray(request);
        if (null == bytes || bytes.length == 0)
            return "";

        String content = "";
        String contentType = request.getRespContentType();
        if (contentType != null && (contentType.contains("text") || contentType.contains("json"))) {
            try {
                // 1.check header
                // 2.check in file
                final String PATTERN_CHARSET = "(?<=charset=)[\\w-]+";
                String charset = StringUtil.findString(PATTERN_CHARSET, contentType);
                if (!StringUtil.isNullOrEmpty(charset)) {
                    content = new String(bytes, charset);
                } else {
                    content = new String(bytes, HttpRequest.DEFAULT_ENCODE);

                    if (contentType.contains("html")) {
                        final String PATTERN_META = "<meta[^>]*?charset=[a-zA-Z0-9-]+";
                        charset = StringUtil.findString(PATTERN_META, content);
                        if (!StringUtil.isNullOrEmpty(charset)) {
                            charset = StringUtil.findString(PATTERN_CHARSET, charset);
                            if (!StringUtil.isNullOrEmpty(charset)) {
                                content = new String(content.getBytes(HttpRequest.DEFAULT_ENCODE), charset);
                            }
                        }
                    } else if (contentType.contains("xml")) {
                        final String PATTERN_ENCODING = "(?<=encoding=\")[\\w-]+";
                        charset = StringUtil.findString(PATTERN_ENCODING, content);
                        if (!StringUtil.isNullOrEmpty(charset))
                            content = new String(content.getBytes(HttpRequest.DEFAULT_ENCODE), charset);
                    }
                    // return content;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        LogUtils.d(TAG, "Response content-- \n" + content);
        return content;

    }

    public byte[] getByteArray(HttpRequest request) {
        try {
            InputStream is = getStream(request);
            if (null == is)
                return EMPTY_ARRAY_LIST;
            byte[] rawContent;
            rawContent = IOUtils.toByteArray(is);
            is.close();
            if (rawContent.length != 0)
                return rawContent;
        } catch (Exception e) {
            e.printStackTrace();
        }

        return EMPTY_ARRAY_LIST;
    }

    protected String readErrorStream(HttpURLConnection connection) {
        String response = null;
		InputStream err = null;
		if(connection != null) {
        	err = connection.getErrorStream();
		}
        try {
            if (err != null) {
                response = IOUtils.toString(err);
			}
        } catch (IOException e) {
            response = "";
        } finally {
            try {
                if (err != null) {
                    err.close();
				}
            } catch (IOException ignored) {
            }
        }
        return response;
    }

    /**
     * Method to prepare a HttpUrlConnection with parameters. You may add or
     * change params of the connection, and call
     * {@link HttpConnection#getContent(HttpRequest)} later. For common
     * downloading and getting content, use
     * {@link HttpConnection#getContent(HttpRequest request)} )} or other "get"
     * methods instead.
     *
     * @param request includes request parqams
     * @return prepared connection.
     * @throws IOException
     */
    public HttpURLConnection prepareConnection(HttpRequest request) throws IOException {
        mDownloadCanceled = false;
		mHasRead = 0;
		Proxy proxy = null;
        // 对高版本系统的APN问题做单独处理
        if (android.os.Build.VERSION.SDK_INT <= 16) {
            proxy = request.getProxy();
        }
        HttpURLConnection conn;

        try {
            switch (request.getMethod()) {
                case HttpRequest.METHOD_GET:
                    URL uri;
                    if (request.getParams() != null)
                        uri = new URL(request.getUrl() + "?" + request.encodeParams());
                    else
                        uri = new URL(request.getUrl());
                    conn = proxy == null ? (HttpURLConnection) uri.openConnection() : (HttpURLConnection) uri
                            .openConnection(proxy);
                    conn.setRequestMethod("GET");
                    break;
                case HttpRequest.METHOD_POST:
                    conn = proxy == null ? (HttpURLConnection) new URL(request.getUrl()).openConnection()
                            : (HttpURLConnection) new URL(request.getUrl()).openConnection(proxy);
                    conn.setRequestMethod("POST");
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", HttpRequest.DEFAULT_URLENCODE);

                    break;
                case HttpRequest.METHOD_PUT:
                    conn = proxy == null ? (HttpURLConnection) new URL(request.getUrl()).openConnection()
                            : (HttpURLConnection) new URL(request.getUrl()).openConnection(proxy);
                    conn.setRequestMethod("PUT");
                    conn.setDoOutput(true);
                    break;
                case HttpRequest.METHOD_DELETE:
                    conn = proxy == null ? (HttpURLConnection) new URL(request.getUrl()).openConnection()
                            : (HttpURLConnection) new URL(request.getUrl()).openConnection(proxy);
                    conn.setRequestMethod("DELETE");
                    break;

                default:
                    throw new IllegalArgumentException("Unknown HTTP method");
            }

        } catch (ProtocolException e) {
            e.printStackTrace();
            return null;
        }

        LogUtils.d(TAG, "\n\n-- url:" + conn.getRequestMethod() + "\n" + conn.getURL());
        conn.setRequestProperty("User-Agent", HttpRequest.DEFAULT_USER_AGENT);
        conn.setConnectTimeout(request.getConnectTimeOut());
        conn.setReadTimeout(request.getReadTimeOut());
        conn.setInstanceFollowRedirects(true);
        HttpURLConnection.setFollowRedirects(true);

        if (request.isHttps()) {
            initHttpsSetting();
        }

        HashMap<String, String> headers = request.getHeaderParams();
        LogUtils.d(TAG, "-- Request head");
        if (headers != null) {
            for (String key : headers.keySet()) {
                String value = headers.get(key);
                conn.addRequestProperty(key, value);
                LogUtils.d(TAG, "--------> " + key + " : " + value);
            }
        }
        if (!StringUtil.isNullOrEmpty(request.getReferer())) {
            conn.addRequestProperty("referer", request.getReferer());
        }

        String content = null;
        if (conn.getDoOutput() && request.getParams() != null && !request.getParams().isEmpty()) {
            content = request.encodeParams();
            writeOutputStream(conn, content);
        }
        LogUtils.d(TAG, "-- Request content：\n" + content);

        int respCode = conn.getResponseCode();
        LogUtils.d(TAG, "-- responseCode = " + respCode + "\n");
        Map<String, List<String>> responseHeader = conn.getHeaderFields();
        if (null != responseHeader) {
            Set<String> set = responseHeader.keySet();
            for (String key : set) {
                List<String> contentList = conn.getHeaderFields().get(key);
                for (String con : contentList) {
                    LogUtils.d(TAG, "--------> " + key + " : " + con);
                }
            }
        }
        return conn;
    }

    private void initHttpsSetting() {
        SSLContext sslContext = null;
        try {
            sslContext = SSLContext.getInstance("TLS"); // 或SSL
            X509TrustManager[] xtmArray = new X509TrustManager[]{new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] x509Certificates, String s)
                        throws CertificateException {
                }

                @Override
                public void checkServerTrusted(X509Certificate[] x509Certificates, String s)
                        throws CertificateException {
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[]{};
                }
            }};
            sslContext.init(null, xtmArray, new SecureRandom());
        } catch (GeneralSecurityException e) {
            e.printStackTrace();
        }
        if (sslContext != null) {
            HttpsURLConnection.setDefaultSSLSocketFactory(sslContext.getSocketFactory());
        }
        HttpsURLConnection.setDefaultHostnameVerifier(new HostnameVerifier() {
            @Override
            public boolean verify(String s, SSLSession sslSession) {
                return true;
            }
        });
    }

    protected void writeOutputStream(HttpURLConnection connection, String content) {
        OutputStream out = null;
        try {
            boolean writeComplete = false;
            if (mRequestInterceptor != null) {
                writeComplete = mRequestInterceptor.onBeforeWrite(connection, content);
            }
            if (!writeComplete) {
                out = connection.getOutputStream();
                out.write(content.getBytes(HttpRequest.DEFAULT_ENCODE));
            }
        } catch (IOException e) {
            e.printStackTrace();
            LogUtils.e(TAG, "error when writeOutputStream" + e.getMessage());
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * Returns URL encoded data
     *
     * @return
     */
    private String urlEncode(Map<String, String> params) {
        if (params == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String key : params.keySet()) {
            if (sb.length() > 0) {
                sb.append("&");
            }
            sb.append(key);
            String value = params.get(key);
            if (value != null) {
                sb.append("=");
                sb.append(URLEncoder.encode(value));
            }
        }
        return sb.toString();
    }

    public boolean downloadFile(HttpRequest request, File savePath, DownloadHandler handler) {
        HttpURLConnection connection = null;
        try {
            connection = prepareConnection(request);
            return saveToFile(connection, savePath, handler);
        } catch (MalformedURLException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return false;
    }

    public InputStream getStream(HttpRequest request) {
        HttpURLConnection conn = null;
        InputStream is = null;
        int respCode = 0;
        try {
            conn = prepareConnection(request);
            respCode = conn.getResponseCode();

            if (respCode == HttpURLConnection.HTTP_OK) {
                request.setRespContentType(conn.getContentType());
                final String contentEncoding = conn.getContentEncoding();
                if (!StringUtil.isNullOrEmpty(contentEncoding) && contentEncoding.equals("gzip")) {
                    is = new GZIPInputStream(conn.getInputStream());
                } else {
                    is = conn.getInputStream();
                }
                if (null != is)
                    return is;
            } else if (respCode == HttpURLConnection.HTTP_MOVED_PERM || respCode == HttpURLConnection.HTTP_MOVED_TEMP) {
                // 处理301、302重定向
                if (null != request) {
                    String url = conn.getHeaderField("location");
                    request.setUrl(url);
                    return getStream(request);
                }
            }
        } catch (IOException e) {
            readErrorStream(conn);
            LogUtils.e(TAG, "error when getStream:" + request.getUrl() + "\n" + e.getMessage());
        }
        return null;
    }

    /**
     * if content-length doesn't exist, handleResponse will always return false,
     * but the file still can be downloaded correctly.
     */

    public boolean saveToFile(HttpURLConnection connection, File targetFile, final DownloadHandler handler) throws IOException {
        if (targetFile == null || connection == null)
            return false;
        if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
            if (!targetFile.getParentFile().exists()) {
                targetFile.getParentFile().mkdirs();
			}

            final long size = connection.getContentLength();

            BufferedOutputStream outputStream = null;
            InputStream inputStream = connection.getInputStream();
            try {
				if (handler != null) { //need send progress
					Timer timer = new Timer();
					TimerTask task = new TimerTask() {
						@Override
						public void run() {
							//send progress
							if(!mDownloadCanceled) {
								Message message = new Message();
								message.what = DownloadHandler.HANDLER_PROGRESS;
								message.arg1 = (int)size;
								message.arg2 = mHasRead;
								handler.sendMessage(message);
							}
						}
					};
					timer.schedule(task, 0, DownloadHandler.SEND_PROGRESS_TIME);
					outputStream = new BufferedOutputStream(new FileOutputStream(targetFile));
					byte[] buffer = new byte[IOUtils.DEFAULT_BUFFER_SIZE];
					int n = 0;
					while (!mDownloadCanceled && (-1 != (n = inputStream.read(buffer)))) {
						outputStream.write(buffer, 0, n);
						mHasRead += n;
					}
					timer.cancel();
					task.cancel();
				} else {
					outputStream = new BufferedOutputStream(new FileOutputStream(targetFile));
					mHasRead = IOUtils.copy(inputStream, outputStream, mDownloadCanceled);
				}
                outputStream.flush();
				return (size == -1 && mHasRead > 0) || mHasRead == size;
			} finally {
                if (outputStream != null)
                    outputStream.close();
                if (inputStream != null)
                    inputStream.close();
            }
        } else if (connection.getResponseCode() == HttpURLConnection.HTTP_NOT_MODIFIED) {
            return true;
        }
        return false;
    }

    public void setRequestInterceptor(RequestInterceptor interceptor) {
        mRequestInterceptor = interceptor;
    }

    public String updateUrlForHttps(String url) {
        if (!url.startsWith("https:") && url.startsWith("http:")) {
            url = url.replaceFirst("http:", "https:");
        }
        return url;
    }

    public String getResultContentWithMultiFormData(String url, Map<String, String> params, boolean isUseHttps,
                                                    String resourceName, String resource) {
        if (isUseHttps) {
            url = updateUrlForHttps(url);
        }
        return getResultContentWithMultiFormData(url, params, resourceName, resource);
    }

    /**
     * @param url
     * @param params
     * @param resourceName 资源包头命名
     * @param resource     资源
     * @return
     */
    public String getResultContentWithMultiFormData(String url, Map<String, String> params, String resourceName,
                                                    String resource) {
        LogUtils.d(TAG, "-------->url:\n" + url);
        DataOutputStream output = null;
        HttpURLConnection conn = null;
        URL uri;
        try {
            uri = new URL(url);
            conn = (HttpURLConnection) uri.openConnection();
            conn.setDoInput(true);// 允许输入
            conn.setDoOutput(true);// 允许输出
            conn.setUseCaches(false);
            conn.setRequestMethod("POST"); // Post方式
            conn.setRequestProperty("connection", "keep-alive");
            conn.setRequestProperty("Charset", CHARSET_UTF8);
            conn.setRequestProperty("Content-Type", MULTIPART_FROM_DATA + ";boundary=" + BOUNDARY);
            conn.setRequestProperty("Accept", SUPPORT_FORMAT);
            conn.connect();
            output = new DataOutputStream(conn.getOutputStream());
            addFormField(params, output);
            if (!TextUtils.isEmpty(resource)) {
                addFileContent(resourceName, resource, output);
            }
            // 请求结束标志
            output.writeBytes(PREFIX + BOUNDARY + PREFIX + LINEND);
            output.flush();
            // 得到响应码
            int res = conn.getResponseCode();
            LogUtils.d(TAG, "-- response code =" + res);
            if (res == HttpStatus.SC_OK) {
                InputStream in = conn.getInputStream();
                InputStreamReader isReader = new InputStreamReader(in);
                BufferedReader bufReader = new BufferedReader(isReader);
                StringBuilder result = new StringBuilder();
                String tmp;
                while ((tmp = bufReader.readLine()) != null) {
                    result.append(tmp);
                }
                bufReader.close();
                String content = result.toString();
                LogUtils.d(TAG, "Response content:\n" + content);

                if (TextUtils.isEmpty(content))
                    return null;
                return content;
            }
        } catch (MalformedURLException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            if (output != null)
                try {
                    output.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            if (conn != null)
                conn.disconnect();
        }

        return null;
    }

    private boolean isImage(String filePath) {
        return (filePath.endsWith(".png")) || (filePath.endsWith(".jpg")) || (filePath.endsWith(".png"))
                || (filePath.endsWith(".gif")) || (filePath.endsWith(".bmp")) || (filePath.endsWith(".jepg"))
                || (filePath.endsWith(".ico")) || (filePath.endsWith(".jpe"));
    }

    private void addFormField(Map<String, String> params, DataOutputStream output) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            sb.append(PREFIX);
            sb.append(BOUNDARY);
            sb.append(LINEND);
            sb.append("Content-Disposition: form-data; name=\"").append(entry.getKey()).append("\"").append(LINEND);
            sb.append("Content-Type: text/plain; charset=").append(CHARSET_UTF8).append(LINEND);
            sb.append("Content-Transfer-Encoding: 8bit").append(LINEND);
            sb.append(LINEND);
            sb.append(entry.getValue());
            sb.append(LINEND);
        }
        // output.writeBytes(sb.toString()); 这样可能导致中文乱码
        output.write(sb.toString().getBytes(CHARSET_UTF8));
    }

    private void addFileContent(String paramsName, String fileName, DataOutputStream output) throws IOException {
        File file = new File(fileName);
        if (file.length() > 0) {
            StringBuilder sb = new StringBuilder();
            sb.append(PREFIX);
            sb.append(BOUNDARY);
            sb.append(LINEND);
            sb.append("Content-Disposition: form-data; name=\"").append(paramsName).append("\"; filename=\"")
                    .append(file.getName()).append("\"").append(LINEND);
            sb.append("Content-Type: application/octet-stream; charset=").append(CHARSET_UTF8).append(LINEND);
            sb.append(LINEND);
            output.writeBytes(sb.toString());

            InputStream is = new FileInputStream(fileName);
            byte[] buffer = new byte[1024];
            int len = 0;
            while ((len = is.read(buffer)) != -1) {
                output.write(buffer, 0, len);
            }
            is.close();
            output.writeBytes(LINEND);
        }
    }

	public void cancelDownload() {
		this.mDownloadCanceled = true;
	}
}
