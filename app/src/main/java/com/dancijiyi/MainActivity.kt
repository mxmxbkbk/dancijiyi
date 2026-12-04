package com.dancijiyi

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import com.dancijiyi.notification.ReviewReminderNotifier
import com.dancijiyi.notification.ReviewReminderScheduler
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 单 Activity 容器：承载 Navigation 图与统一 AppBar。
 * 页面内只做导航与 UI 状态展示，业务逻辑留给 ViewModel/Repository。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    /** Android 13+ 通知权限；拒绝后只提示，不影响其他功能。 */
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Snackbar.make(
                    findViewById(R.id.nav_host_fragment),
                    R.string.notification_permission_denied,
                    Snackbar.LENGTH_LONG,
                ).show()
            }
            ReviewReminderNotifier(this).ensureChannel()
        }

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
    }

    /** 从通知点进来时直接跳到复习页。 */
    private fun handleIntent(intent: Intent?) {
        val destination = intent?.getStringExtra(EXTRA_DESTINATION) ?: return
        if (destination != DESTINATION_REVIEW) return

        intent.removeExtra(EXTRA_DESTINATION)
        if (navController.currentDestination?.id != R.id.reviewFragment) {
            navController.navigate(R.id.action_global_review)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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

        else -> super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()

    companion object {
        const val EXTRA_DESTINATION = "destination"
        const val DESTINATION_REVIEW = "review"
    }
}