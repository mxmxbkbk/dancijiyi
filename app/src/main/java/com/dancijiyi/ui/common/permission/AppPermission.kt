package com.dancijiyi.ui.common.permission

import android.Manifest
import android.os.Build
import androidx.annotation.StringRes
import com.dancijiyi.R

/**
 * 应用用到的运行时权限及其提示文案。
 *
 * 每个权限自带标题、拒绝原因与拒绝后的说明，避免各页面各写一套弹窗。
 */
enum class AppPermission(
    val value: String,
    @StringRes val titleRes: Int,
    @StringRes val messageRes: Int,
    @StringRes val rationaleRes: Int,
) {
    /** 读取本地词库文件（Android 12 及以下）。 */
    READ_STORAGE(
        value = Manifest.permission.READ_EXTERNAL_STORAGE,
        titleRes = R.string.permission_read_storage_title,
        messageRes = R.string.permission_read_storage_message,
        rationaleRes = R.string.permission_read_storage_rationale,
    ),

    /** 导出到公共下载目录（Android 9 及以下）。 */
    WRITE_STORAGE(
        value = Manifest.permission.WRITE_EXTERNAL_STORAGE,
        titleRes = R.string.permission_write_storage_title,
        messageRes = R.string.permission_write_storage_message,
        rationaleRes = R.string.permission_write_storage_rationale,
    ),

    /** 复习提醒通知（Android 13 及以上）。 */
    NOTIFICATION(
        value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.POST_NOTIFICATIONS
        } else {
            "" // Android 12 及以下通知不需要运行时权限
        },
        titleRes = R.string.permission_notification_title,
        messageRes = R.string.permission_notification_message,
        rationaleRes = R.string.permission_notification_rationale,
    ),
    ;

    /** 当前系统版本下是否需要运行时申请。 */
    fun isRuntimePermission(): Boolean = value.isNotEmpty()
}