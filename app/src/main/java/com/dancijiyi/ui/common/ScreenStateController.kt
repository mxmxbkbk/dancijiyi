package com.dancijiyi.ui.common

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.dancijiyi.R
import com.google.android.material.button.MaterialButton

/**
 * 页面级状态切换：加载中 / 空数据 / 出错 / 内容。
 *
 * 各页面布局统一包含 `loading_state`、`empty_state`、`error_state` 三个 include，
 * 由本类统一控制可见性，避免每个页面各写一套 isVisible 逻辑。
 */
class ScreenStateController(
    private val root: View,
    private val contentView: View,
) {

    private val loadingView: View? = root.findViewById(R.id.loading_state)
    private val emptyView: View? = root.findViewById(R.id.empty_state)
    private val errorView: View? = root.findViewById(R.id.error_state)

    fun showLoading() {
        loadingView?.isVisible = true
        emptyView?.isVisible = false
        errorView?.isVisible = false
        contentView.isVisible = false
    }

    fun showEmpty() {
        loadingView?.isVisible = false
        emptyView?.isVisible = true
        errorView?.isVisible = false
        contentView.isVisible = false
    }

    fun showContent() {
        loadingView?.isVisible = false
        emptyView?.isVisible = false
        errorView?.isVisible = false
        contentView.isVisible = true
    }

    /**
     * 出错页：没有重试回调时只展示错误信息，重试按钮隐藏。
     */
    fun showError(message: CharSequence?, onRetry: (() -> Unit)? = null) {
        loadingView?.isVisible = false
        emptyView?.isVisible = false
        contentView.isVisible = false

        val view = errorView ?: return
        view.isVisible = true
        view.findViewById<TextView>(R.id.error_message)?.text =
            message ?: root.context.getString(R.string.state_error_default_message)

        val retryButton = view.findViewById<MaterialButton>(R.id.error_retry_button)
        retryButton.isVisible = onRetry != null
        retryButton.setOnClickListener { onRetry?.invoke() }
    }
}