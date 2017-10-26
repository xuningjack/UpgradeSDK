package com.pwrd.upgrade;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.support.v7.app.AppCompatActivity;
import android.text.Html;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import com.tools.utils.NetworkUtil;
import com.tools.utils.ToastUtils;

import java.text.NumberFormat;
import java.util.Locale;

public class UpgradeDialogActivity extends AppCompatActivity {
    private static final String INTENT_VERSION_NAME = "versionName";
    private static final String INTENT_DESCRIPTION = "description";
    private static final String INTENT_FORCE_UPDATE = "isForceUpdate";
    private Dialog mUpgradeProgressDialog;
    private ProgressBar mProgressBar;
    private TextView mProgressTitleTv;
    private Dialog mFoundDialog;
    private Dialog mCompleteDialog;
    private String mLatestVersionName;
    private String mNewVersionDescription;
    private boolean isForceUpdate;
    private NumberFormat mProgressPercentFormat = NumberFormat.getPercentInstance();

    public static Intent getIntent(Context context, String latestVersionName, String newVersionDescription,
                                   boolean isForceUpdate) {
        Intent intent = new Intent(context, UpgradeDialogActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(INTENT_VERSION_NAME, latestVersionName);
        intent.putExtra(INTENT_DESCRIPTION, newVersionDescription);
        intent.putExtra(INTENT_FORCE_UPDATE, isForceUpdate);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        if (Build.VERSION.SDK_INT >= 21) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                    | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            window.setNavigationBarColor(0x99000000);
        } else if (Build.VERSION.SDK_INT >= 19) {
            window.addFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        }
        Intent intent = getIntent();
        mLatestVersionName = intent.getStringExtra(INTENT_VERSION_NAME);
        mNewVersionDescription = intent.getStringExtra(INTENT_DESCRIPTION);
        isForceUpdate = intent.getBooleanExtra(INTENT_FORCE_UPDATE, false);
        mProgressPercentFormat.setMaximumFractionDigits(0);
        UpgradeManager.getInstance(this).setFileDownloadListener(mOnFileDownloadListener);
        showFoundDialog();
    }

    private UpgradeManager.OnUpgradeFileDownloadListener mOnFileDownloadListener = new UpgradeManager.OnUpgradeFileDownloadListener() {

        @Override
        public void onFileDownloaded() {
            mUpgradeProgressDialog.dismiss();
            showCompleteDialog();
            new Handler().post(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing() && mCompleteDialog != null && mCompleteDialog.isShowing()) {
                        mCompleteDialog.dismiss();
                    }
                }
            });
        }

        @Override
        public void onDownloadProgress(int total, int read) {
            mProgressBar.setIndeterminate(false);
            mProgressBar.setMax(total);
            mProgressBar.setProgress(read);
        }

        public String format(int progress, int max) {
            return String.format("%.2fMB/%.2fMB", (double) progress / (double) 1048576,
                    (double) max / (double) 1048576);
        }

        @Override
        public void onDownloadError() {
            if (!NetworkUtil.getInstance(UpgradeDialogActivity.this).isNetworkOK()) {
                ToastUtils.getInstance(UpgradeDialogActivity.this).showToast(R.string.network_connection_failed);
            } else if (NetworkUtil.getInstance(UpgradeDialogActivity.this).checkNetworkState()) {
                ToastUtils.getInstance(UpgradeDialogActivity.this).showToast(R.string.check_net_is_available);
            }

            mUpgradeProgressDialog.dismiss();
        }
    };

    private void showFoundDialog() {
        if (mFoundDialog == null) {
            final String msg = String.format("版本号：<b>%s</b><br/><font color='#af1e18'>%s</font><br/>%s<br/>%s",
                    mLatestVersionName, isForceUpdate ? getString(R.string.upgrade_invalided) : "",
                    getResources().getString(R.string.upgrade_content), mNewVersionDescription);
            AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(R.string.upgrade_checked)
                    .setMessage(Html.fromHtml(msg))
                    .setNegativeButton(R.string.cancel, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialogInterface, int i) {
                            dialogInterface.dismiss();
                            finish();
                            checkIsExitApplication();
                        }
                    }).setPositiveButton(R.string.confirm, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialogInterface, int i) {
                            dialogInterface.dismiss();
                            showProgressDialog();
                            UpgradeManager.getInstance(getApplicationContext()).download();
                        }
                    });
            mFoundDialog = builder.create();
            mFoundDialog.setCancelable(false);
        }
        if (!isFinishing()) {
            mFoundDialog.show();
        }
    }

    private void showProgressDialog() {
        if (mUpgradeProgressDialog == null) {
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setCancelable(false);
            View view = LayoutInflater.from(this).inflate(R.layout.upgrade_alert_dialog_progress_upgrade, null);
            mProgressBar = (ProgressBar) view.findViewById(R.id.progress);
            mProgressTitleTv = (TextView) view.findViewById(R.id.progress_title);
            view.findViewById(R.id.cancelImg).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    UpgradeManager.getInstance(getApplicationContext()).cancelDownload();
                    if (!isFinishing() && mUpgradeProgressDialog != null && mUpgradeProgressDialog.isShowing()) {
                        mUpgradeProgressDialog.dismiss();
                    }
                }
            });
            builder.setView(view);
            mUpgradeProgressDialog = builder.create();
            mUpgradeProgressDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface dialog) {
                    showFoundDialog();
                }
            });
        }

        if (!isFinishing()) {
            mProgressBar.setIndeterminate(true);
            mProgressTitleTv.setText(String.format(Locale.getDefault(), getString(R.string.upgrading), mLatestVersionName));
            mUpgradeProgressDialog.show();
        }
    }

    private void showCompleteDialog() {
        if (mCompleteDialog == null) {
            AlertDialog.Builder builder = new AlertDialog.Builder(this)
                    .setView(LayoutInflater.from(this).inflate(R.layout.upgrade_alert_dialog_complete, null));
            mCompleteDialog = builder.create();
            mCompleteDialog.setCancelable(false);
        }
        if (!isFinishing()) {
            mCompleteDialog.show();
        }
    }

    private void checkIsExitApplication() {
        if (isForceUpdate) {
            Toast.makeText(this, R.string.use_only_upgrade, Toast.LENGTH_SHORT).show();
            new Handler().postDelayed(new Runnable() {
                @Override
                public void run() {
                    UpgradeManager.getInstance(getApplication()).forceExitApplication();
                }
            }, 1000);
        }
    }
}
