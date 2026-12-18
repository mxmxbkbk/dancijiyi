package com.dancijiyi.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dancijiyi.BuildConfig
import com.dancijiyi.R
import com.dancijiyi.data.AppContainer
import com.dancijiyi.data.exporter.ExportFormat
import com.dancijiyi.data.settings.AppSettings
import com.dancijiyi.databinding.FragmentSettingsBinding
import com.dancijiyi.notification.ReviewReminderScheduler
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.permission.AppPermission
import com.dancijiyi.ui.common.permission.PermissionGuard
import com.dancijiyi.ui.exporter.ExportEvent
import com.dancijiyi.ui.exporter.ExportViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 设置页：复习提醒开关、导出词库、关于信息。
 */
class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var settings: AppSettings

    /** 导出前的写入权限（Android 9 及以下）；Android 10+ 走 MediaStore 无需权限。 */
    private val writeStorageGuard = PermissionGuard.forFragment(
        this,
        AppPermission.WRITE_STORAGE,
    )

    private var pendingExportFormat: ExportFormat? = null

    private val exportViewModel: ExportViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)
        settings = AppSettings(requireContext())

        bindReminderSwitch()
        bindExport()
        bindAbout()
        observeExport()
    }

    private fun bindReminderSwitch() {
        binding.settingsReminderSwitch.isChecked = settings.isReminderEnabled()
        binding.settingsReminderSwitch.setOnCheckedChangeListener { _, checked ->
            settings.setReminderEnabled(checked)
            // 开关变化后立即按新状态重排提醒任务。
            viewLifecycleOwner.lifecycleScope.launch {
                ReviewReminderScheduler.schedule(requireContext().applicationContext)
            }
            if (checked) {
                Snackbar.make(binding.root, R.string.settings_reminder_on, Snackbar.LENGTH_SHORT)
                    .show()
            } else {
                Snackbar.make(binding.root, R.string.settings_reminder_off, Snackbar.LENGTH_SHORT)
                    .show()
            }
        }

        binding.settingsNotificationButton.setOnClickListener {
            openNotificationSettings()
        }
    }

    private fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
            }
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().packageName, null),
            )
        }
        runCatching { startActivity(intent) }
            .onFailure {
                Snackbar.make(
                    binding.root,
                    R.string.settings_notification_settings_failed,
                    Snackbar.LENGTH_LONG,
                ).show()
            }
    }

    private fun bindExport() {
        binding.settingsExportButton.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.export_format_title)
                .setItems(
                    arrayOf(
                        getString(R.string.export_format_csv),
                        getString(R.string.export_format_txt),
                    ),
                ) { _, which ->
                    startExport(if (which == 0) ExportFormat.CSV else ExportFormat.TXT)
                }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        }
    }

    private fun startExport(format: ExportFormat) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportViewModel.export(format)
            return
        }

        pendingExportFormat = format
        writeStorageGuard.request(onGranted = { exportCurrentFormat() })
    }

    private fun exportCurrentFormat() {
        val format = pendingExportFormat ?: return
        pendingExportFormat = null
        exportViewModel.export(format)
    }

    private fun bindAbout() {
        val versionName = BuildConfig.VERSION_NAME
        binding.settingsVersion.text = getString(R.string.settings_version_format, versionName)
    }

    private fun observeExport() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    exportViewModel.uiState.collect { state ->
                        binding.settingsExportButton.isEnabled = !state.isExporting
                        binding.settingsExportButton.setText(
                            if (state.isExporting) {
                                R.string.export_in_progress
                            } else {
                                R.string.export_action
                            },
                        )
                    }
                }
                launch {
                    exportViewModel.events.collect { event ->
                        when (event) {
                            is ExportEvent.Success -> MaterialAlertDialogBuilder(requireContext())
                                .setTitle(R.string.export_success_title)
                                .setMessage(getString(R.string.export_success_message, event.path))
                                .setPositiveButton(R.string.action_ok, null)
                                .show()

                            is ExportEvent.Error -> MaterialAlertDialogBuilder(requireContext())
                                .setTitle(R.string.export_failure_title)
                                .setMessage(event.message)
                                .setPositiveButton(R.string.action_ok, null)
                                .show()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}