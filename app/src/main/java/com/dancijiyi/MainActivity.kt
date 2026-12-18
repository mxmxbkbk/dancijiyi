package com.dancijiyi

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import com.dancijiyi.notification.ReviewReminderNotifier
import com.dancijiyi.notification.ReviewReminderScheduler
import com.dancijiyi.ui.common.AppAction
import com.dancijiyi.ui.common.AppActionBus
import com.dancijiyi.ui.common.permission.AppPermission
import com.dancijiyi.ui.common.permission.PermissionGuard
import com.dancijiyi.widget.WidgetContract
import com.dancijiyi.widgetsync.WidgetRefreshScheduler
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.launch

/**
 * 单 Activity 容器：承载 Navigation 图与统一 AppBar。
 * 页面内只做导航与 UI 状态展示，业务逻辑留给 ViewModel/Repository。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    /** 通知权限：统一走 PermissionGuard，拒绝只提示不崩溃。 */
    private val notificationGuard = PermissionGuard.forActivity(
        this,
        AppPermission.NOTIFICATION,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController
        appBarConfiguration = AppBarConfiguration(setOf(R.id.wordListFragment))

        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbar))
        setupActionBarWithNavController(navController, appBarConfiguration)
        supportActionBar?.setDisplayShowTitleEnabled(true)

        navController.addOnDestinationChangedListener { _, _, _ ->
            invalidateOptionsMenu()
        }

        ReviewReminderNotifier(this).ensureChannel()
        requestNotificationPermissionIfNeeded()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        // 每次回到前台都刷新提醒计划，保证新增/复习后的时间点及时生效。
        lifecycleScope.launch {
            ReviewReminderScheduler.schedule(applicationContext)
        }
        // 同步刷新桌面小组件，避免长时间不打开 App 导致数据过旧。
        WidgetRefreshScheduler.ensurePeriodic(applicationContext)
        WidgetRefreshScheduler.refreshNow(applicationContext)
    }

    /** 从通知/小组件点进来时跳到对应页面。 */
    private fun handleIntent(intent: Intent?) {
        val destination = intent?.getStringExtra(EXTRA_DESTINATION) ?: return
        intent.removeExtra(EXTRA_DESTINATION)

        when (destination) {
            DESTINATION_REVIEW -> {
                if (navController.currentDestination?.id != R.id.reviewFragment) {
                    navController.navigate(R.id.action_global_review)
                }
            }

            DESTINATION_ADD -> {
                // 回到列表页，再由列表页弹出「添加单词」。
                if (navController.currentDestination?.id != R.id.wordListFragment) {
                    navController.popBackStack(R.id.wordListFragment, false)
                }
                AppActionBus.post(AppAction.OPEN_ADD_WORD)
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        // 只在首次请求；之后由「设置 → 打开系统通知设置」自行开启，避免每次启动都弹窗。
        if (!PermissionGuard.wasAsked(this, AppPermission.NOTIFICATION)) {
            notificationGuard.request(
                onGranted = { ReviewReminderNotifier(this).ensureChannel() },
            )
        } else {
            ReviewReminderNotifier(this).ensureChannel()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_word_list, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val onWordList = navController.currentDestination?.id == R.id.wordListFragment
        menu.findItem(R.id.action_import)?.isVisible = onWordList
        menu.findItem(R.id.action_review)?.isVisible = onWordList
        menu.findItem(R.id.action_study)?.isVisible = onWordList
        menu.findItem(R.id.action_vocabulary)?.isVisible = onWordList
        menu.findItem(R.id.action_settings)?.isVisible = onWordList
        menu.findItem(R.id.action_quiz)?.isVisible = onWordList
        menu.findItem(R.id.action_mistake)?.isVisible = onWordList
        menu.findItem(R.id.action_stats)?.isVisible = onWordList
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_import -> {
            navController.navigate(R.id.action_wordList_to_import)
            true
        }

        R.id.action_review -> {
            navController.navigate(R.id.action_wordList_to_review)
            true
        }

        R.id.action_study -> {
            navController.navigate(R.id.action_wordList_to_study)
            true
        }

        R.id.action_vocabulary -> {
            navController.navigate(R.id.action_wordList_to_vocabulary)
            true
        }

        R.id.action_settings -> {
            navController.navigate(R.id.action_wordList_to_settings)
            true
        }

        R.id.action_quiz -> {
            navController.navigate(R.id.action_wordList_to_quiz)
            true
        }

        R.id.action_stats -> {
            navController.navigate(R.id.action_wordList_to_stats)
            true
        }

        R.id.action_mistake -> {
            navController.navigate(R.id.action_wordList_to_mistake)
            true
        }

        else -> super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()

    companion object {
        /** 与小组件共用的跳转参数，避免两边各写一份字符串。 */
        const val EXTRA_DESTINATION = WidgetContract.EXTRA_DESTINATION
        const val DESTINATION_REVIEW = WidgetContract.DESTINATION_REVIEW
        const val DESTINATION_ADD = WidgetContract.DESTINATION_ADD
    }
}
