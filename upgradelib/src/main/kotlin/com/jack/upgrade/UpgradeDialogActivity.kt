package com.jack.upgrade

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.lifecycle.lifecycleScope
import com.jack.upgrade.utils.ApkInstaller
import com.jack.upgrade.utils.NetworkUtil
import com.jack.upgrade.utils.ToastUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class UpgradeDialogActivity : AppCompatActivity() {

    private var upgradeProgressDialog: Dialog? = null
    private var progressBar: ProgressBar? = null
    private var progressTitleTv: TextView? = null
    private var foundDialog: Dialog? = null
    private var completeDialog: Dialog? = null

    private var latestVersionName: String = ""
    private var newVersionDescription: String = ""
    private var isForceUpdate: Boolean = false

    private val unknownSourcesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (ApkInstaller.canRequestPackageInstalls(this)) {
            UpgradeManager.getInstance(applicationContext).retryPendingInstall()
            finish()
        } else {
            ToastUtils.getInstance(this).showToast(R.string.upgrade_install_permission_denied)
            showFoundDialog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        latestVersionName = intent.getStringExtra(INTENT_VERSION_NAME).orEmpty()
        newVersionDescription = intent.getStringExtra(INTENT_DESCRIPTION).orEmpty()
        isForceUpdate = intent.getBooleanExtra(INTENT_FORCE_UPDATE, false)

        observeUpgradeState()
        showFoundDialog()
    }

    private fun observeUpgradeState() {
        lifecycleScope.launch {
            UpgradeManager.getInstance(applicationContext).upgradeState.collect { state ->
                if (isFinishing || isDestroyed) return@collect
                when (state) {
                    is UpgradeState.Downloading -> {
                        showProgressDialog()
                        val bar = progressBar ?: return@collect
                        if (state.totalBytes > 0L) {
                            bar.isIndeterminate = false
                            bar.max = 100
                            bar.progress = state.progressPercent
                            progressTitleTv?.text = String.format(
                                Locale.getDefault(),
                                "%s (%d%%)",
                                getString(R.string.upgrading, latestVersionName),
                                state.progressPercent
                            )
                        } else {
                            bar.isIndeterminate = true
                        }
                    }
                    UpgradeState.MergingPatch -> {
                        showProgressDialog()
                        progressBar?.isIndeterminate = true
                        progressTitleTv?.setText(R.string.upgrade_merging_patch)
                    }
                    is UpgradeState.InstallPermissionRequired -> {
                        dismissDialogSafely(upgradeProgressDialog)
                        showInstallPermissionDialog()
                    }
                    is UpgradeState.Installing -> {
                        dismissDialogSafely(upgradeProgressDialog)
                        showCompleteDialog()
                        lifecycleScope.launch {
                            delay(600L)
                            dismissDialogSafely(completeDialog)
                            if (!isFinishing) finish()
                        }
                    }
                    is UpgradeState.Failed -> {
                        dismissDialogSafely(upgradeProgressDialog)
                        if (!NetworkUtil.getInstance(this@UpgradeDialogActivity).isNetworkConnected()) {
                            ToastUtils.getInstance(this@UpgradeDialogActivity)
                                .showToast(R.string.network_connection_failed)
                        } else if (state.message.isNotBlank()) {
                            ToastUtils.getInstance(this@UpgradeDialogActivity).showToast(state.message)
                        }
                        showFoundDialog()
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun showFoundDialog() {
        if (foundDialog == null) {
            val forceHint = if (isForceUpdate) getString(R.string.upgrade_invalided) else ""
            val msgHtml = String.format(
                Locale.getDefault(),
                "版本号：<b>%s</b><br/><font color='#af1e18'>%s</font><br/>%s<br/>%s",
                latestVersionName,
                forceHint,
                getString(R.string.upgrade_content),
                newVersionDescription
            )
            foundDialog = AlertDialog.Builder(this)
                .setTitle(R.string.upgrade_checked)
                .setMessage(HtmlCompat.fromHtml(msgHtml, HtmlCompat.FROM_HTML_MODE_LEGACY))
                .setCancelable(false)
                .setNegativeButton(R.string.cancel) { dialog, _ ->
                    dialog.dismiss()
                    finish()
                    checkIsExitApplication()
                }
                .setPositiveButton(R.string.confirm) { dialog, _ ->
                    dialog.dismiss()
                    showProgressDialog()
                    UpgradeManager.getInstance(applicationContext).download()
                }
                .create()
        }
        if (!isFinishing && foundDialog?.isShowing == false) {
            foundDialog?.show()
        }
    }

    private fun showProgressDialog() {
        if (upgradeProgressDialog == null) {
            val view = LayoutInflater.from(this)
                .inflate(R.layout.upgrade_alert_dialog_progress_upgrade, null)
            progressBar = view.findViewById(R.id.progress)
            progressTitleTv = view.findViewById(R.id.progress_title)
            view.findViewById<android.view.View>(R.id.cancelImg).setOnClickListener {
                UpgradeManager.getInstance(applicationContext).cancelDownload()
                dismissDialogSafely(upgradeProgressDialog)
                showFoundDialog()
            }
            upgradeProgressDialog = AlertDialog.Builder(this)
                .setCancelable(false)
                .setView(view)
                .create()
        }
        if (!isFinishing && upgradeProgressDialog?.isShowing == false) {
            progressBar?.isIndeterminate = true
            progressTitleTv?.text = getString(R.string.upgrading, latestVersionName)
            upgradeProgressDialog?.show()
        }
    }

    private fun showInstallPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.upgrade_install_permission_title)
            .setMessage(R.string.upgrade_install_permission_message)
            .setCancelable(false)
            .setNegativeButton(R.string.cancel) { dialog, _ ->
                dialog.dismiss()
                if (isForceUpdate) {
                    finish()
                    checkIsExitApplication()
                } else {
                    showFoundDialog()
                }
            }
            .setPositiveButton(R.string.confirm) { dialog, _ ->
                dialog.dismiss()
                unknownSourcesLauncher.launch(ApkInstaller.buildUnknownAppSourcesIntent(this))
            }
            .show()
    }

    private fun showCompleteDialog() {
        if (completeDialog == null) {
            completeDialog = AlertDialog.Builder(this)
                .setCancelable(false)
                .setView(LayoutInflater.from(this).inflate(R.layout.upgrade_alert_dialog_complete, null))
                .create()
        }
        if (!isFinishing && completeDialog?.isShowing == false) {
            completeDialog?.show()
        }
    }

    private fun checkIsExitApplication() {
        if (isForceUpdate) {
            Toast.makeText(this, R.string.use_only_upgrade, Toast.LENGTH_SHORT).show()
            lifecycleScope.launch {
                delay(1000L)
                UpgradeManager.getInstance(applicationContext).forceExitApplication()
            }
        }
    }

    override fun onDestroy() {
        dismissDialogSafely(foundDialog)
        dismissDialogSafely(upgradeProgressDialog)
        dismissDialogSafely(completeDialog)
        super.onDestroy()
    }

    private fun dismissDialogSafely(dialog: Dialog?) {
        runCatching {
            if (dialog != null && dialog.isShowing) {
                dialog.dismiss()
            }
        }
    }

    companion object {
        private const val INTENT_VERSION_NAME = "versionName"
        private const val INTENT_DESCRIPTION = "description"
        private const val INTENT_FORCE_UPDATE = "isForceUpdate"

        @JvmStatic
        fun getIntent(
            context: Context,
            latestVersionName: String,
            newVersionDescription: String,
            isForceUpdate: Boolean
        ): Intent {
            return Intent(context, UpgradeDialogActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(INTENT_VERSION_NAME, latestVersionName)
                putExtra(INTENT_DESCRIPTION, newVersionDescription)
                putExtra(INTENT_FORCE_UPDATE, isForceUpdate)
            }
        }
    }
}
