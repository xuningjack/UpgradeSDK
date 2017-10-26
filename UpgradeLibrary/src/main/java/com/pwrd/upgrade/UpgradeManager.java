package com.pwrd.upgrade;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import com.tools.utils.LogUtils;
import com.tools.utils.ToastUtils;
import com.upgrade.ErrorCode;
import com.upgrade.UpgradeHelper;
import com.upgrade.UpgradeParam;
import com.upgrade.utils.NetworkUtil;
import com.upgrade.utils.UpgradeSharedPreferencesUtils;

import java.lang.ref.WeakReference;

public class UpgradeManager {
    private static final String TAG = UpgradeManager.class.getSimpleName();
    private static final int APP_ID = 1000;
    private static final String APP_KEY = "491074d1bdcd06f6259bf81fbc282d8d";
    private static volatile UpgradeManager INSTANCE;
    private Context mContext;
    private UpgradeHelper mUpgradeHelper;
    private OnForceExitListener mOnForceExitListener;
    private WeakReference<OnCheckUpgradeListener> mOnCheckUpgradeListener;
    private WeakReference<OnUpgradeFileDownloadListener> mOnUpgradeFileDownloadListener;

    public UpgradeManager(Context context) {
        mContext = context;
        mUpgradeHelper = UpgradeHelper.getInstance(mContext);
        mUpgradeHelper.init(mContext.getPackageName(), getCurrentVersionCode(), APP_ID, APP_KEY);
        mUpgradeHelper.setCheckNewVersionUpdateListener(new OnCheckNewVersionUpdateListener());
        mUpgradeHelper.setFileDownloadListener(new OnFileDownloadListener());
    }

    public synchronized static UpgradeManager getInstance(Context context) {
        if (INSTANCE == null) {
            INSTANCE = new UpgradeManager(context.getApplicationContext());
        }
        return INSTANCE;
    }

    public void check() {
        mUpgradeHelper.checkIfNewVersionUpdate();
        LogUtils.d(TAG, "checkIfNewVersionUpdate");
    }

    public void download() {
        mUpgradeHelper.tryUpdateApk(UpgradeParam.UPGRADE_PATCH, false);
        LogUtils.d(TAG, "tryUpdateApk");
    }

    public void cancelDownload() {
        mUpgradeHelper.cancelDownload();
        LogUtils.d(TAG, "cancelDownload");
    }

    private class OnCheckNewVersionUpdateListener implements UpgradeHelper.OnCheckNewVersionUpdateListener {

        @Override
        public void findNewVersionUpdate(String latestVersionName, String newVersionDescription, boolean isForceUpdate,
                                         String extraData) {
            if (mOnCheckUpgradeListener != null) {
                OnCheckUpgradeListener listener = mOnCheckUpgradeListener.get();
                if (listener != null) {
                    listener.findNewVersionUpdate(latestVersionName, isForceUpdate);
                }
            }

            mContext.startActivity(
                    UpgradeDialogActivity.getIntent(mContext, latestVersionName, newVersionDescription, isForceUpdate));
            LogUtils.d(TAG, "findNewVersionUpdate:" + latestVersionName + "-" + newVersionDescription + "-" + isForceUpdate
                    + "-" + extraData);
        }

        @Override
        public void notFindNewVersionUpdate(String extraData) {
            if (mOnCheckUpgradeListener != null) {
                OnCheckUpgradeListener listener = mOnCheckUpgradeListener.get();
                if (listener != null) {
                    listener.notFindNewVersionUpdate();
                }
            }
            LogUtils.d(TAG, "notFindNewVersionUpdate:" + extraData);
        }

        @Override
        public void checkNewVersionError(int code, String msg) {
            if (mOnCheckUpgradeListener != null) {
                OnCheckUpgradeListener listener = mOnCheckUpgradeListener.get();
                if (listener != null) {
                    CheckErrorCode errorCode;
                    switch (code) {
                        case ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_ERROR:
                            errorCode = CheckErrorCode.NETWORK_ERROR;
                            break;
                        case ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_UNAVAILABLE:
                            errorCode = CheckErrorCode.NETWORK_UNAVAILABLE;
                            break;
                        default:
                            errorCode = CheckErrorCode.OTHER_ERROR;
                            break;
                    }
                    listener.checkNewVersionError(errorCode);
                }
            }
            LogUtils.e(TAG, "checkNewVersionError:" + code + "-" + msg);
        }
    }

    private class OnFileDownloadListener implements UpgradeHelper.OnFileDownloadListener {

        @Override
        public void onFileDownloaded(String filePath, boolean isForceUpdate) {
            LogUtils.d(TAG, "onFileDownloaded:" + isForceUpdate + "-" + filePath);
            if (mOnUpgradeFileDownloadListener != null) {
                OnUpgradeFileDownloadListener listener = mOnUpgradeFileDownloadListener.get();
                if (listener != null) {
                    listener.onFileDownloaded();
                }
            }
        }

        @Override
        public void onDownloadProgress(int total, int read) {
            LogUtils.d(TAG, "onDownloadProgress:" + total + "-" + read);
            if (mOnUpgradeFileDownloadListener != null) {
                OnUpgradeFileDownloadListener listener = mOnUpgradeFileDownloadListener.get();
                if (listener != null) {
                    listener.onDownloadProgress(total, read);
                }
            }
        }

        @Override
        public void downloadError(final boolean isForceUpdate, boolean isPatchUpdate) {
            LogUtils.e(TAG, "onDownloadError:" + isForceUpdate + "-" + isPatchUpdate);
            if (isPatchUpdate && NetworkUtil.getInstance(mContext).checkNetworkState(false) && NetworkUtil.getInstance(mContext).getNetworkType() != -1) {
                UpgradeSharedPreferencesUtils.setIsPatchUpdate(mContext, false);
                ToastUtils.getInstance(mContext).showToast(R.string.app_upgrade_patch_failed);
                UpgradeHelper.getInstance(mContext).tryUpdateApk(UpgradeParam.UPGRADE_NORMAL, true);
            } else if (mOnUpgradeFileDownloadListener != null) {
                OnUpgradeFileDownloadListener listener = mOnUpgradeFileDownloadListener.get();
                if (listener != null) {
                    listener.onDownloadError();
                }
            }
        }

        @Override
        public void downloadCancel(boolean isForceUpdate, boolean isPatchUpdate) {
            LogUtils.d(TAG, "downloadCancel:" + isForceUpdate + "-" + isPatchUpdate);
        }
    }

    public void setCheckUpgradeListener(OnCheckUpgradeListener listener) {
        mOnCheckUpgradeListener = new WeakReference<>(listener);
    }

    public enum CheckErrorCode {
        NETWORK_ERROR, NETWORK_UNAVAILABLE, OTHER_ERROR
    }

    public interface OnCheckUpgradeListener {
        void findNewVersionUpdate(String latestVersionName, boolean isForce);

        void notFindNewVersionUpdate();

        void checkNewVersionError(CheckErrorCode errorCode);
    }

    public void setFileDownloadListener(OnUpgradeFileDownloadListener listener) {
        mOnUpgradeFileDownloadListener = new WeakReference<>(listener);
    }

    public interface OnUpgradeFileDownloadListener {
        void onFileDownloaded();

        void onDownloadProgress(int total, int read);

        void onDownloadError();
    }

    /**
     * 获取当前应用的版本号
     * @return
     */
    private int getCurrentVersionCode() {
        try {
            PackageManager manager = mContext.getPackageManager();
            PackageInfo info = manager.getPackageInfo(mContext.getPackageName(), 0);
            return info.versionCode;
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    public void forceExitApplication() {
        if (mOnForceExitListener != null) {
            mOnForceExitListener.onForceExit();
        }
    }

    public void setOnForceExitListener(OnForceExitListener onForceExitListener) {
        this.mOnForceExitListener = onForceExitListener;
    }

    public interface OnForceExitListener {
        void onForceExit();
    }


}
