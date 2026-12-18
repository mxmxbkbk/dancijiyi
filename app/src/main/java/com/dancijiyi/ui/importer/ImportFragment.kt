package com.dancijiyi.ui.importer

import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dancijiyi.R
import com.dancijiyi.data.AppContainer
import com.dancijiyi.data.network.RemoteWordListCatalog
import com.dancijiyi.databinding.FragmentImportBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.permission.AppPermission
import com.dancijiyi.ui.common.permission.PermissionGuard
import com.dancijiyi.widgetsync.WidgetRefreshScheduler
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class ImportFragment : Fragment(R.layout.fragment_import) {

    private var _binding: FragmentImportBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ImportViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
            vocabularyRepository = AppContainer.vocabularyRepository(requireContext()),
        )
    }

    private val openDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(viewModel::loadFile)
        }

    /** 读取本地文件权限：统一走 PermissionGuard，拒绝时降级到系统文件选择器。 */
    private val readStorageGuard = PermissionGuard.forFragment(
        this,
        AppPermission.READ_STORAGE,
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentImportBinding.bind(view)

        setupActions()
        observeState()
        observeEvents()
    }

    private fun setupActions() {
        binding.importPickButton.setOnClickListener { requestFileAccessAndPick() }
        binding.importButton.setOnClickListener { viewModel.importWords() }
        binding.remoteListButton.setOnClickListener { showRemoteListPicker() }
    }

    /** 在线词库选择框：选中后直接下载并按词库标题导入。 */
    private fun showRemoteListPicker() {
        val lists = RemoteWordListCatalog.LISTS
        val labels = lists.map { "${it.title}（${it.subtitle}）" }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.remote_list_picker_title)
            .setItems(labels) { _, which ->
                viewModel.downloadRemoteList(lists[which])
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun requestFileAccessAndPick() {
        // Android 13+ 通过 SAF 读取文档，不需要遗留存储权限。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            openPicker()
            return
        }

        readStorageGuard.request(
            onGranted = { openPicker() },
            onDeniedFallback = { openPicker() },
        )
    }

    private fun openPicker() {
        openDocumentLauncher.launch(
            arrayOf(
                "text/*",
                "application/csv",
                "application/vnd.ms-excel",
                "application/octet-stream",
            ),
        )
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is ImportEvent.Result -> showResultDialog(event)
                        is ImportEvent.Error -> showErrorDialog(event.message)
                    }
                }
            }
        }
    }

    private fun render(state: ImportUiState) {
        val busy = state.isBusy
        binding.root.findViewById<View>(R.id.loading_state).isVisible = busy
        binding.importContent.isVisible = !busy

        val preview = state.preview
        binding.importButton.isEnabled = !busy && preview?.entries?.isNotEmpty() == true

        binding.importFileName.text = state.sourceName?.let { name ->
            getString(R.string.import_file_selected, name)
        } ?: getString(R.string.import_file_none)

        if (preview == null) {
            binding.importPreviewSummary.setText(R.string.import_preview_empty)
            binding.importPreviewDetails.isVisible = false
            return
        }

        binding.importPreviewSummary.text = getString(
            R.string.import_preview_summary,
            preview.entries.size,
            preview.duplicateCount,
            preview.issues.size,
        )

        val details = preview.entries
            .take(5)
            .joinToString(separator = "\n") { "${it.word} → ${it.meaning}" }
        binding.importPreviewDetails.isVisible = true
        binding.importPreviewDetails.text = details.ifEmpty {
            getString(R.string.import_preview_no_valid)
        }
    }

    private fun showResultDialog(result: ImportEvent.Result) {
        // 导入完成后主动刷新桌面小组件。
        if (result.inserted > 0) {
            runCatching {
                WidgetRefreshScheduler.refreshNow(requireContext().applicationContext)
            }
        }
        val title = if (
            result.inserted > 0 ||
            (result.inserted == 0 && result.skipped > 0 && result.failed == 0)
        ) {
            R.string.import_result_title
        } else {
            R.string.import_result_failure_title
        }

        val message = buildString {
            append(
                getString(
                    R.string.import_result_message,
                    result.inserted,
                    result.skipped,
                    result.failed,
                ),
            )
            result.errorMessage?.let {
                append("\n\n")
                append(it)
            }
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(R.string.action_ok, null)
            .show()
    }

    private fun showErrorDialog(message: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.import_result_failure_title)
            .setMessage(message)
            .setPositiveButton(R.string.action_ok, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
