package com.dancijiyi.ui.common.permission

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.dancijiyi.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * 统一的运行时权限请求入口：
 * - 已授权：立即回调；
 * - 首次请求：弹系统框；
 * - 拒绝过一次：先解释再请求；
 * - 勾选不再询问：引导去系统设置。
 *
 * 任何分支都不会让调用方崩溃；拒绝时可通过 [request] 的降级回调提供替代方案。
 */
class PermissionGuard(
    private val permission: AppPermission,
    private val contextProvider: () -> Context?,
    private val rationaleCheck: (String) -> Boolean,
    registerForResult: (((Boolean) -> Unit) -> ActivityResultLauncher<String>),
) {

    private var onGranted: (() -> Unit)? = null
    private var onDeniedForever: (() -> Unit)? = null

    private val launcher = registerForResult(::handleResult)

    /**
     * 请求权限。
     *
     * @param onGranted 授权（或无需授权）后执行。
     * @param onDeniedFallback 拒绝后的降级动作，例如改用系统文件选择器；为空时只提示去设置。
     */
    fun request(onGranted: () -> Unit, onDeniedFallback: (() -> Unit)? = null) {
        this.onGranted = onGranted
        this.onDeniedForever = onDeniedFallback

        if (!permission.isRuntimePermission()) {
            onGranted()
            return
        }

        val context = contextProvider()
        if (context == null) {
            onDeniedFallback?.invoke()
            return
        }

        val granted = ContextCompat.checkSelfPermission(
            context,
            permission.value,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onGranted()
            return
        }

        val asked = hasAskedBefore(context)
        when (PermissionResolver.resolve(false, rationaleCheck(permission.value), asked)) {
            PermissionStatus.RATIONALE -> showRationaleDialog()
            PermissionStatus.DENIED_PERMANENTLY -> showDeniedDialog()
            else -> {
                markAsked(context)
                launcher.launch(permission.value)
            }
        }
    }

    private fun handleResult(granted: Boolean) {
        contextProvider()?.let(::markAsked)
        if (granted) {
            onGranted?.invoke()
        } else {
            showDeniedDialog()
        }
    }

    private fun showRationaleDialog() {
        val context = contextProvider() ?: return
        MaterialAlertDialogBuilder(context)
            .setTitle(permission.titleRes)
            .setMessage(permission.rationaleRes)
            .setPositiveButton(R.string.permission_continue) { _, _ ->
                markAsked(context)
                launcher.launch(permission.value)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showDeniedDialog() {
        val context = contextProvider() ?: return
        val fallback = onDeniedForever
        MaterialAlertDialogBuilder(context)
            .setTitle(permission.titleRes)
            .setMessage(permission.messageRes)
            .setPositiveButton(R.string.permission_open_settings) { _, _ ->
                openAppSettings(context)
            }
            .setNegativeButton(
                if (fallback != null) R.string.permission_use_fallback else R.string.action_cancel,
            ) { _, _ -> fallback?.invoke() }
            .show()
    }

    private fun hasAskedBefore(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(key(), false)

    private fun markAsked(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(key(), true)
            .apply()
    }

    private fun key(): String = "asked_${permission.value}"

    private fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "permission_state"

        /** 是否已经请求过该权限（用于避免每次启动重复弹窗）。 */
        fun wasAsked(context: Context, permission: AppPermission): Boolean =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("asked_${permission.value}", false)

        fun forFragment(fragment: Fragment, permission: AppPermission): PermissionGuard =
            PermissionGuard(
                permission = permission,
                contextProvider = { fragment.context },
                rationaleCheck = { fragment.shouldShowRequestPermissionRationale(it) },
                registerForResult = { callback ->
                    fragment.registerForActivityResult(
                        ActivityResultContracts.RequestPermission(),
                        callback,
                    )
                },
            )

        fun forActivity(activity: ComponentActivity, permission: AppPermission): PermissionGuard =
            PermissionGuard(
                permission = permission,
                contextProvider = { activity },
                rationaleCheck = {
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
                },
                registerForResult = { callback ->
                    activity.registerForActivityResult(
                        ActivityResultContracts.RequestPermission(),
                        callback,
                    )
                },
            )
    }
}

/** `registerForActivityResult` 的简化重载：接受 `(Boolean) -> Unit`。 */
private fun androidx.activity.result.ActivityResultCaller.registerForActivityResult(
    contract: ActivityResultContracts.RequestPermission,
    callback: (Boolean) -> Unit,
): ActivityResultLauncher<String> =
    registerForActivityResult(contract) { granted: Boolean -> callback(granted) }