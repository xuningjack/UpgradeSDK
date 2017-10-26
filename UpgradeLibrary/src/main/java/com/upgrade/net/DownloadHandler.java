package com.upgrade.net;

import android.os.Handler;
import android.os.Message;
import com.upgrade.UpgradeHelper;

public class DownloadHandler extends Handler {

	public static final int HANDLER_PROGRESS = 1;
	public static final int SEND_PROGRESS_TIME = 1000;

	private UpgradeHelper.OnFileDownloadListener mDownloadFileListener;

	public void setDownloadFileListener(UpgradeHelper.OnFileDownloadListener downloadFileListener) {
		if(downloadFileListener != null) {
			this.mDownloadFileListener = downloadFileListener;
		}
	}

	@Override
	public void handleMessage(Message msg) {
		if (msg.what == HANDLER_PROGRESS) {
			if(mDownloadFileListener != null) {
				mDownloadFileListener.onDownloadProgress(msg.arg1, msg.arg2);
			}
		}
		super.handleMessage(msg);
	}
}