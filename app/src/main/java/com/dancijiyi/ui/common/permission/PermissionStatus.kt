package com.dancijiyi.ui.common.permission

/**
 * 权限请求的四种结果，供 UI 决定展示哪种提示。
 */
enum class PermissionStatus {
    /** 已授权，直接执行。 */
    GRANTED,

    /** 首次请求：直接弹系统授权框。 */
    REQUEST,

    /** 用户拒绝过一次但仍未勾选「不再询问」：先解释再请求。 */
    RATIONALE,

    /** 用户勾选「不再询问」：只能引导去系统设置。 */
    DENIED_PERMANENTLY,
}

/**
 * 把系统权限状态映射为 [PermissionStatus]，纯函数便于单元测试。
 */
object PermissionResolver {

    fun resolve(
        granted: Boolean,
        shouldShowRationale: Boolean,
        hasAskedBefore: Boolean,
    ): PermissionStatus = when {
        granted -> PermissionStatus.GRANTED
        shouldShowRationale -> PermissionStatus.RATIONALE
        hasAskedBefore -> PermissionStatus.DENIED_PERMANENTLY
        else -> PermissionStatus.REQUEST
    }
}