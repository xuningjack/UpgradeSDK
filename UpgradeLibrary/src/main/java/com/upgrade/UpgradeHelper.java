package com.upgrade;

import android.content.Context;
import android.os.AsyncTask;
import android.text.TextUtils;
import com.pwrd.upgrade.R;
import com.tools.utils.LogUtils;
import com.tools.utils.PackageUtils;
import com.tools.utils.ToastUtils;
import com.upgrade.bean.StandardBaseResult;
import com.upgrade.bean.UpgradeInfo;
import com.upgrade.log.CrashHandler;
import com.upgrade.net.DownloadHandler;
import com.upgrade.net.DownloadParams;
import com.upgrade.net.Downloader;
import com.upgrade.utils.*;

import java.io.File;

public class UpgradeHelper {

    private static UpgradeHelper mInstance;

    private String mUserId = "defaultUser";
    private Context mContext;
    private String mPackageName;
    private int mCurrentVersion;
    private UpgradeInfo mUpgradeInfo;
    private boolean mIsOpenPatchUpdate = false;
    private boolean mIsCheckingNewVersion = false;
    private boolean mIsDownloadingNewFile = false;
    private boolean mIsNewVersionAvailable = false;
    private boolean mIsCancelDownloadAndInstall = false;
    private OnPatchApkListener mPatchApkListener;
    private OnFileDownloadListener mFileDownloadListener;
    private OnCheckNewVersionUpdateListener mCheckVersionListener;

    private UpgradeHelper(Context context) {
        this.mContext = context.getApplicationContext();
    }

    public static UpgradeHelper getInstance(Context context) {
        if (mInstance == null) {
            mInstance = new UpgradeHelper(context);
        }
        return mInstance;
    }


    /**
     * 初始化
     * @param packageName
     * @param currentVersion
     * @param appId
     * @param appKey
     */
    public void init(String packageName, int currentVersion, int appId, String appKey) {
        this.mPackageName = packageName;
        this.mCurrentVersion = currentVersion;
        CrashHandler.getInstance().init(mContext);
        Downloader.getInstance(mContext).initAppBaseInfo(appId, appKey);
    }

    public void setUserInfo(String userId, String userToken) {
        this.mUserId = userId;
        Downloader.getInstance(mContext).setUserInfo(userToken);
    }

    public void setCheckNewVersionUpdateListener(OnCheckNewVersionUpdateListener listener) {
        if (listener == null) {
            return;
        }
        this.mCheckVersionListener = listener;
    }

    public void setFileDownloadListener(OnFileDownloadListener listener) {
        if (listener == null) {
            return;
        }
        this.mFileDownloadListener = listener;
    }

    public void setPatchApkListener(OnPatchApkListener listener) {
        if (listener == null) {
            return;
        }
        this.mPatchApkListener = listener;
    }

    public void checkIfNewVersionUpdate() {
        checkIfNewVersionUpdate(UpgradeParam.UPGRADE_PATCH);
    }

    public void checkIfNewVersionUpdate(String upgradeParam) {
        if (ApkUtils.isInstalled(mContext, mPackageName)) {//检测是否已经安装了老版
            if (mCheckVersionListener != null && !mIsCheckingNewVersion) {//检测是否已经注册了回调
                if (OsVersionUtils.hasHoneycomb()) {
                    new CheckIfNewVersionAvailableTask(String.valueOf(mUserId), String.valueOf(mCurrentVersion), upgradeParam).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
                } else {
                    new CheckIfNewVersionAvailableTask(String.valueOf(mUserId), String.valueOf(mCurrentVersion), upgradeParam).execute(0);
                }
            }
        } else {
            LogUtils.e(Constants.LOG_TAG, Constants.getResString(mContext, "check_fail_not_installed"));
        }
    }

    public void tryUpdateApk() {
        tryUpdateApk(UpgradeParam.UPGRADE_NORMAL, false);
    }

    public void tryUpdateApk(String upgradeParam, boolean forceDownNewFile) {
        mIsDownloadingNewFile = !forceDownNewFile && mIsDownloadingNewFile;
        if (ApkUtils.isInstalled(mContext, mPackageName)) {//检测是否已经安装了老版
            if (mIsNewVersionAvailable && mUpgradeInfo != null && mFileDownloadListener != null && !mIsDownloadingNewFile) {
                if (OsVersionUtils.hasHoneycomb()) {
                    new JudgeIfDownloadTask(upgradeParam).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
                } else {
                    new JudgeIfDownloadTask(upgradeParam).execute(0);
                }
            }
        } else {
            LogUtils.e(Constants.LOG_TAG, Constants.getResString(mContext, "check_fail_not_installed"));
        }
    }

    public void cancelDownload() {
        Downloader.getInstance(mContext).cancelDownload();
        mIsCancelDownloadAndInstall = true;
    }

    /**
     * 检查更新包是否可用
     * @param netResult
     */
    private void checkIfNewVersionAvailableByResult(StandardBaseResult netResult) {
        mIsNewVersionAvailable = Integer.parseInt(mUpgradeInfo.getNeedUpdate()) == ResultCode.UPGRADE_NEED_UPDATE;
        if (mIsNewVersionAvailable) {
            notifyFindNewVersionUpdate();
        } else {
            if (netResult != null) {
                if (netResult.getCode() == ResultCode.UPGRADE_API_SUCCESS) {
                    notifyNotFindNewVersionUpdate();
                } else if (netResult.getCode() == StandardBaseResult.NETWORK_UNAVAILABLE_CODE) {
                    notifyCheckNewVersionUpdateError(ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_UNAVAILABLE, netResult.getMessage());
                } else if (netResult.getCode() == StandardBaseResult.DEFAULT_CODE) {
                    notifyCheckNewVersionUpdateError(ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_ERROR, netResult.getMessage());
                } else {
                    notifyCheckNewVersionUpdateError(ErrorCode.CHECK_UPGRADE_FAILED_SERVER_ERROR, netResult.getMessage());
                }
            }
        }
    }

    private void notifyFindNewVersionUpdate() {
        if (mCheckVersionListener != null && mUpgradeInfo != null) {
            mCheckVersionListener.findNewVersionUpdate(mUpgradeInfo.getNewVersionName(), mUpgradeInfo.getDescription(), isForceUpdate(), mUpgradeInfo.getExtraData());
        }
    }

    private void notifyNotFindNewVersionUpdate() {
        if (mCheckVersionListener != null && mUpgradeInfo != null) {
            mCheckVersionListener.notFindNewVersionUpdate(mUpgradeInfo.getExtraData());
        }
    }

    private void notifyCheckNewVersionUpdateError(int errorCode, String errorMsg) {
        if (mCheckVersionListener != null) {
            mCheckVersionListener.checkNewVersionError(errorCode, errorMsg);
        }
    }

    private void notifyDownloadFileFail(UpgradeInfo upgradeInfo) {
        if (mFileDownloadListener != null && upgradeInfo != null) {
            mFileDownloadListener.downloadError(isForceUpdate(), mIsOpenPatchUpdate);
        }
    }

    private boolean isForceUpdate() {
        return ResultCode.UPGRADE_FORCE_UPDATE.equals(mUpgradeInfo.getForceUpdate());
    }

    private void notifyDownloadFileCancel(UpgradeInfo upgradeInfo) {
        if (mFileDownloadListener != null && upgradeInfo != null) {
            mFileDownloadListener.downloadCancel(isForceUpdate(), mIsOpenPatchUpdate);
        }
    }

    private void notifyDownloadFileSuccess(String packageName, UpgradeInfo upgradeInfo) {
        if (mFileDownloadListener != null && upgradeInfo != null) {
            mFileDownloadListener.onFileDownloaded(Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName()), isForceUpdate());
        }
    }

    private void prePatchApk() {
        if (mPatchApkListener != null) {
            mPatchApkListener.onPrePatchApk();
        }
    }

    private void postPatchApk() {
        if (mPatchApkListener != null) {
            mPatchApkListener.onPostPatchApk();
        }
    }

    private boolean tryDownloadFile(String localFilePath, String remoteUrl, DownloadHandler handler) {
        return Downloader.getInstance(mContext).downloadFile(localFilePath, remoteUrl, handler);
    }

    /**
     * 检查是否有更新版本的异步任务
     */
    private class CheckIfNewVersionAvailableTask extends AsyncTask<Object, String, StandardBaseResult> {

        private String userId = "";
        private String versionCode;
        private String isPatchUpdate;
        private long validTime = 0;


        public CheckIfNewVersionAvailableTask(String userId, String versionCode, String isPatchUpdate) {
            this.userId = userId;
            this.versionCode = versionCode;
            this.isPatchUpdate = isPatchUpdate;
        }

        public CheckIfNewVersionAvailableTask(String userId, String versionCode, String isPatchUpdate, long time) {
            this.userId = userId;
            this.versionCode = versionCode;
            this.isPatchUpdate = isPatchUpdate;
            this.validTime = time;
        }

        @Override
        protected void onPreExecute() {
            super.onPreExecute();
            mIsCheckingNewVersion = true;
        }

        @Override
        protected StandardBaseResult doInBackground(Object... objects) {
            if (NetworkUtil.getInstance(mContext).checkNetworkState(false)) {
                return Downloader.getInstance(mContext).checkUpgrade(userId, versionCode, "1", validTime);
            } else {
                StandardBaseResult networkUnavailableResult = new StandardBaseResult();
                networkUnavailableResult.setCode(StandardBaseResult.NETWORK_UNAVAILABLE_CODE);
                return networkUnavailableResult;
            }
        }

        @Override
        protected void onPostExecute(StandardBaseResult result) {
            if (result != null && result.getCode() == ResultCode.UPGRADE_API_NEED_VALID_TIME) { //本地时间过期，对请求时间进行二次校正
                if (result.getResult() instanceof UpgradeInfo) {
                    if (OsVersionUtils.hasHoneycomb()) {
                        new CheckIfNewVersionAvailableTask(String.valueOf(mUserId),
                                String.valueOf(mCurrentVersion), isPatchUpdate,
                                ((UpgradeInfo) result.getResult()).getValidTime()).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
                    } else {
                        new CheckIfNewVersionAvailableTask(String.valueOf(mUserId),
                                String.valueOf(mCurrentVersion), isPatchUpdate,
                                ((UpgradeInfo) result.getResult()).getValidTime()).execute(0);
                    }
                }
            } else if (result != null && result.getCode() == ResultCode.UPGRADE_API_SUCCESS) {
                if (result.getResult() instanceof UpgradeInfo) {
                    UpgradeSharedPreferencesUtils.setUpgradeInfo(mContext, (UpgradeInfo) result.getResult());
                }
                UpgradeInfo upgradeInfo = UpgradeSharedPreferencesUtils.getUpgradeInfo(mContext);
                if (upgradeInfo != null) {
                    mUpgradeInfo = upgradeInfo;
                    checkIfNewVersionAvailableByResult(result);
                }
            } else {
                UpgradeInfo upgradeInfo = UpgradeSharedPreferencesUtils.getUpgradeInfo(mContext);
                if (upgradeInfo != null) {
                    mUpgradeInfo = upgradeInfo;
                    checkIfNewVersionAvailableByResult(result);
                } else {
                    int errorCode = ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_ERROR;
                    if (result != null) {
                        if (result.getCode() == StandardBaseResult.NETWORK_UNAVAILABLE_CODE) {
                            errorCode = ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_UNAVAILABLE;
                        } else if (result.getCode() == StandardBaseResult.DEFAULT_CODE) {
                            errorCode = ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_ERROR;
                        } else {
                            errorCode = ErrorCode.CHECK_UPGRADE_FAILED_SERVER_ERROR;
                        }
                    }
                    notifyCheckNewVersionUpdateError(errorCode, result != null ? result.getMessage() : "");
                }
            }
            mIsCheckingNewVersion = false;
            super.onPostExecute(result);
        }
    }

    private class JudgeIfDownloadTask extends AsyncTask<Object, String, Boolean> {

        private String upgradeParam = "";

        public JudgeIfDownloadTask(String upgradeParam) {
            this.upgradeParam = upgradeParam;
        }

        @Override
        protected void onPreExecute() {
            mIsCancelDownloadAndInstall = false;
            super.onPreExecute();
        }

        @Override
        protected Boolean doInBackground(Object... objects) {
            if (new File(Constants.getNewApkPath(mPackageName, mUpgradeInfo.getNewVersionName())).exists()) {
                String signatureNew = SignUtils.getUnInstalledApkSignature(Constants.getNewApkPath(mPackageName, mUpgradeInfo.getNewVersionName()));
                String signatureSource = SignUtils.getInstalledApkSignature(mContext, mPackageName);
                return !TextUtils.isEmpty(signatureNew) && signatureNew.equals(signatureSource);
            } else {
                return false;
            }
        }

        @Override
        protected void onPostExecute(Boolean result) {
            if (!mIsCancelDownloadAndInstall) {
                if (result) {
                    notifyDownloadFileSuccess(mPackageName, mUpgradeInfo);
                    ApkUtils.installApk(mContext, Constants.getNewApkPath(mPackageName, mUpgradeInfo.getNewVersionName()));
                } else {
                    mIsOpenPatchUpdate = upgradeParam.equals(UpgradeParam.UPGRADE_PATCH) && shouldOpenPathUpdate();
                    if (OsVersionUtils.hasHoneycomb()) {
                        new DownloadFileTask(mPackageName, mUpgradeInfo, mFileDownloadListener).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
                    } else {
                        new DownloadFileTask(mPackageName, mUpgradeInfo, mFileDownloadListener).execute(0);
                    }
                }
            }
            super.onPostExecute(result);
        }
    }

    private static final String PERMIT_CHANNELS = "wanmei";

    private boolean shouldOpenPathUpdate() {
        String channel = PackageUtils.getChannelName(mContext);
        return PERMIT_CHANNELS.equals(channel) && !TextUtils.isEmpty(ApkUtils.getSourceApkPath(mContext, mPackageName)) && UpgradeSharedPreferencesUtils.getIsPatchUpdate(mContext) && !TextUtils.isEmpty(mUpgradeInfo.getNewVersionPatchUrl());
    }

    private class DownloadFileTask extends AsyncTask<Object, String, Boolean> {

        private String packageName;
        private DownloadHandler handler;
        private UpgradeInfo upgradeInfo;
        private OnFileDownloadListener listener;

        public DownloadFileTask(String packageName, UpgradeInfo upgradeInfo, OnFileDownloadListener listener) {
            this.packageName = packageName;
            this.upgradeInfo = upgradeInfo;
            this.listener = listener;
        }

        @Override
        protected void onPreExecute() {
            super.onPreExecute();
            handler = new DownloadHandler();
            if (listener != null) {
                handler.setDownloadFileListener(listener);
            }
            mIsDownloadingNewFile = true;

            if (mIsOpenPatchUpdate && !TextUtils.isEmpty(upgradeInfo.getNewVersionPatchUrl())) {
                ToastUtils.getInstance(mContext).showToast(R.string.app_upgrading_patch);
            }
        }

        @Override
        protected Boolean doInBackground(Object... objects) {
            if (NetworkUtil.getInstance(mContext).checkNetworkState(false)) {
                if (mIsOpenPatchUpdate && !TextUtils.isEmpty(upgradeInfo.getNewVersionPatchUrl())) {
                    return tryDownloadFile(Constants.getUpdatePatchPath(packageName, upgradeInfo.getNewVersionName()), upgradeInfo.getNewVersionPatchUrl(), handler);
                } else {
                    return tryDownloadFile(Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName()), upgradeInfo.getNewVersionApkUrl(), handler);
                }
            } else {
                return false;
            }
        }

        @Override
        protected void onPostExecute(Boolean result) {
            if (result) { // Download Success
                if (mIsOpenPatchUpdate) {
                    File patchFile = new File(Constants.getUpdatePatchPath(packageName, upgradeInfo.getNewVersionName()));
                    if (patchFile.exists()) {
                        if (OsVersionUtils.hasHoneycomb()) {
                            new PatchApkTask(mContext, packageName, upgradeInfo).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);//开始合并
                        } else {
                            new PatchApkTask(mContext, packageName, upgradeInfo).execute(0);//开始合并
                        }
                    } else {
                        LogUtils.e(Constants.LOG_TAG, Constants.getResString(mContext, "check_fail_patch_not_exists"));
                    }
                } else {
                    notifyDownloadFileSuccess(packageName, upgradeInfo);
                    // 允许下次使用增量更新
                    UpgradeSharedPreferencesUtils.setIsPatchUpdate(mContext, true);
                    ApkUtils.installApk(mContext, Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName()));
                }
            } else { // Download Fail
                if (mIsCancelDownloadAndInstall) { // Artificial Cancel
                    notifyDownloadFileCancel(upgradeInfo);
                } else { // Download Error
                    notifyDownloadFileFail(upgradeInfo);
                }
            }
            mIsDownloadingNewFile = false;
            super.onPostExecute(result);
        }
    }

    private class PatchApkTask extends AsyncTask<Integer, Void, Integer> {

        private UpgradeInfo upgradeInfo;
        private String packageName;
        private Context context;

        public PatchApkTask(Context context, String packageName, UpgradeInfo upgradeInfo) {
            this.upgradeInfo = upgradeInfo;
            this.context = context;
            this.packageName = packageName;
        }

        @Override
        protected void onPreExecute() {
            super.onPreExecute();
            File newApkParentDir = new File(Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName())).getParentFile();
            if (newApkParentDir != null && !newApkParentDir.exists()) {
                newApkParentDir.mkdirs();
            }
            prePatchApk();
        }

        @Override
        protected Integer doInBackground(Integer... integers) {
            String oldApkSource = ApkUtils.getSourceApkPath(context, packageName);
            File newApkParentDir = new File(Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName())).getParentFile();
            File patchFile = new File(Constants.getUpdatePatchPath(packageName, upgradeInfo.getNewVersionName()));
            int code;
            if (!TextUtils.isEmpty(oldApkSource)) {
                if (newApkParentDir.exists()) {
                    if (patchFile.exists()) {
                        int patchResult = PatchUtils.patch(oldApkSource, Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName()), Constants.getUpdatePatchPath(packageName, upgradeInfo.getNewVersionName()));
                        if (patchResult == 0) {
                            String signatureNew = SignUtils.getUnInstalledApkSignature(Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName()));
                            String signatureSource = SignUtils.getInstalledApkSignature(context, packageName);
                            if (!TextUtils.isEmpty(signatureNew) && signatureNew.equals(signatureSource)) {
                                return ResultCode.UPDATE_SUCCESS;
                            } else {
                                code = ResultCode.UPDATE_FAIL_SING;
                            }
                        } else {
                            code = ResultCode.UPDATE_FAIL_PATCH_ERROR;
                        }
                    } else {
                        code = ResultCode.UPDATE_FAIL_PATCH_PATH_NOT_EXISTS;
                    }
                } else {
                    code = ResultCode.UPDATE_FAIL_NEW_APK_PATH_NOT_EXISTS;
                }
            } else {
                code = ResultCode.UPDATE_FAIL_GET_SOURCE;
            }

            return code;
        }

        @Override
        protected void onPostExecute(Integer result) {
            super.onPostExecute(result);
            postPatchApk();
            switch (result) {
                case ResultCode.UPDATE_SUCCESS: { // Patch合并成功
                    LogUtils.i(Constants.LOG_TAG, Constants.getResString(context, "update_success"));
                    notifyDownloadFileSuccess(packageName, upgradeInfo);
                    ApkUtils.installApk(context, Constants.getNewApkPath(packageName, upgradeInfo.getNewVersionName()));
                    break;
                }
                case ResultCode.UPDATE_FAIL_SING: {
                    LogUtils.e(Constants.LOG_TAG, Constants.getResString(context, "update_fail_sing"));
                    UpgradeSharedPreferencesUtils.setIsPatchUpdate(mContext, false);
                    break;
                }
                case ResultCode.UPDATE_FAIL_PATCH_ERROR: {
                    LogUtils.e(Constants.LOG_TAG, Constants.getResString(context, "update_fail_patch_error"));
                    UpgradeSharedPreferencesUtils.setIsPatchUpdate(mContext, false);
                    break;
                }
                case ResultCode.UPDATE_FAIL_GET_SOURCE: {
                    LogUtils.e(Constants.LOG_TAG, Constants.getResString(context, "update_fail_get_source"));
                    UpgradeSharedPreferencesUtils.setIsPatchUpdate(mContext, false);
                    break;
                }
                case ResultCode.UPDATE_FAIL_NEW_APK_PATH_NOT_EXISTS: {
                    LogUtils.e(Constants.LOG_TAG, Constants.getResString(context, "update_fail_new_apk_path"));
                    UpgradeSharedPreferencesUtils.setIsPatchUpdate(mContext, false);
                    break;
                }
                case ResultCode.UPDATE_FAIL_PATCH_PATH_NOT_EXISTS: {
                    LogUtils.e(Constants.LOG_TAG, Constants.getResString(context, "update_fail_patch_path"));
                    UpgradeSharedPreferencesUtils.setIsPatchUpdate(mContext, false);
                    break;
                }
            }

            if (result != ResultCode.UPDATE_SUCCESS) { // Patch合并失败
                UpgradeSharedPreferencesUtils.setIsPatchUpdate(context, false);
                notifyDownloadFileFail(upgradeInfo);
            }
        }
    }

    public interface OnCheckNewVersionUpdateListener {
        void findNewVersionUpdate(String latestVersionName, String newVersionDescription, boolean isForceUpdate, String extraData);

        void notFindNewVersionUpdate(String extraData);

        void checkNewVersionError(int errorCode, String errorMsg);
    }

    public interface OnFileDownloadListener {
        void onFileDownloaded(String filePath, boolean isForceUpdate);

        void onDownloadProgress(int total, int read);

        void downloadError(boolean isForceUpdate, boolean isPatchUpdate);

        void downloadCancel(boolean isForceUpdate, boolean isPatchUpdate);
    }

    public interface OnPatchApkListener {
        void onPrePatchApk();

        void onPostPatchApk();
    }

    public interface OnDownloadCancelListener {
        void onDownloadCancel(boolean isForceUpdate);
    }

    public void setAppCheckUpgradeApiDomain(String domain) {
        DownloadParams.setAppCheckUpgradeApiDomain(domain);
    }

    public void setAppCheckUpgradeApiPath(String path) {
        DownloadParams.setAppCheckUpgradeApiPath(path);
    }

    public void setAppCheckUpgradeApiVersion(String Version) {
        DownloadParams.setAppCheckUpgradeApiVersion(Version);
    }

    public void setAppCheckUpgradeApiBusinessName(String businessName) {
        DownloadParams.setAppCheckUpgradeApiBusinessName(businessName);
    }

    public void setAppCheckUpgradeApi(String apiUrl) { //自定义检测升级接口地址
        DownloadParams.setAppCheckUpgradeApi(apiUrl);
    }

    //load Native Library
    static {
        System.loadLibrary("patcher");
    }
}
