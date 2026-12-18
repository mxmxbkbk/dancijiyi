package com.dancijiyi.ui.wordlist

import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.dancijiyi.R
import com.dancijiyi.data.AppContainer
import com.dancijiyi.data.Word
import com.dancijiyi.data.exporter.ExportFormat
import com.dancijiyi.databinding.FragmentWordListBinding
import com.dancijiyi.ui.common.AppAction
import com.dancijiyi.ui.common.AppActionBus
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.ScreenStateController
import com.dancijiyi.ui.common.WordEditorDialog
import com.dancijiyi.ui.common.WordLookup
import com.dancijiyi.ui.common.permission.AppPermission
import com.dancijiyi.ui.common.permission.PermissionGuard
import com.dancijiyi.ui.exporter.ExportEvent
import com.dancijiyi.ui.exporter.ExportUiState
import com.dancijiyi.ui.exporter.ExportViewModel
import com.dancijiyi.widgetsync.WidgetRefreshScheduler
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class WordListFragment : Fragment(R.layout.fragment_word_list) {

    private var _binding: FragmentWordListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: WordListViewModel by viewModels { createFactory() }
    private val exportViewModel: ExportViewModel by viewModels { createFactory() }

    private lateinit var wordAdapter: WordAdapter
    private lateinit var states: ScreenStateController

    /** 上次同步给小组件的单词内容签名。 */
    private var lastWidgetSignature: String? = null

    /** 导出前的存储写入权限：统一走 PermissionGuard。 */
    private val writeStorageGuard = PermissionGuard.forFragment(
        this,
        AppPermission.WRITE_STORAGE,
    )

    /** 待导出格式：授权回调后继续导出。 */
    private var pendingExportFormat: ExportFormat? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentWordListBinding.bind(view)
        states = ScreenStateController(binding.root, binding.listContent)

        setupList()
        setupActions()
        setupEmptyState()
        observeUiState()
        observeExport()
    }

    private fun createFactory(): AppViewModelFactory = AppViewModelFactory(
        repository = AppContainer.wordRepository(requireContext()),
        appContext = requireContext().applicationContext,
    )

    private fun setupList() {
        wordAdapter = WordAdapter { word ->
            findNavController().navigate(
                R.id.action_wordList_to_wordDetail,
                Bundle().apply { putLong(ARG_WORD_ID, word.id) },
            )
        }
        binding.wordRecycler.adapter = wordAdapter
    }

    private fun setupActions() {
        binding.addWordFab.setOnClickListener { showAddDialog() }
        binding.exportButton.setOnClickListener { showExportFormatDialog() }
        binding.searchInput.doAfterTextChanged { text ->
            viewModel.setSearchQuery(text?.toString().orEmpty())
        }

        binding.filterChips.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chip_due -> viewModel.setFilter(WordFilter.DUE)
                R.id.chip_mastered -> viewModel.setFilter(WordFilter.MASTERED)
                R.id.chip_all -> viewModel.setFilter(WordFilter.ALL)
            }
        }
    }

    private fun setupEmptyState() {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(R.string.empty_list_title)
        emptyState.findViewById<TextView>(R.id.empty_message).setText(R.string.empty_list_message)

        emptyState.findViewById<MaterialButton>(R.id.empty_primary_button).apply {
            setText(R.string.action_add_word)
            setOnClickListener { showAddDialog() }
        }
        emptyState.findViewById<MaterialButton>(R.id.empty_secondary_button).isVisible = false
    }

    private fun showAddDialog() {
        WordEditorDialog.show(
            requireContext(),
            layoutInflater,
            lookup = WordLookup { word ->
                AppContainer.dictionaryRepository(requireContext())
                    .lookup(word)
                    .map { it.entry.summary() }
            },
        ) { word, meaning ->
            viewModel.addWord(word, meaning)
        }
    }

    private fun showExportFormatDialog() {
        val formats = arrayOf(
            getString(R.string.export_format_csv),
            getString(R.string.export_format_txt),
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.export_format_title)
            .setItems(formats) { _, which ->
                startExport(if (which == 0) ExportFormat.CSV else ExportFormat.TXT)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun startExport(format: ExportFormat) {
        // Android 10+ 使用 MediaStore，无需存储权限；旧版本才检查/申请写入权限。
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

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
        // 来自通知/小组件的一次性动作：打开添加单词。
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                AppActionBus.pendingAction.collect { action ->
                    if (action == AppAction.OPEN_ADD_WORD) {
                        AppActionBus.consume(AppAction.OPEN_ADD_WORD)
                        showAddDialog()
                    }
                }
            }
        }
    }

    /**
     * 数据变化后主动刷新桌面小组件。
     *
     * 用单词内容签名比较，避免同一批数据重复刷新 RemoteViews。
     */
    private fun syncWidgetIfChanged(words: List<Word>) {
        val signature = words.joinToString(separator = "|") {
            "${it.id}:${it.word}:${it.meaning}:${it.mastered}"
        }
        if (signature == lastWidgetSignature) return
        lastWidgetSignature = signature
        runCatching { WidgetRefreshScheduler.refreshNow(requireContext().applicationContext) }
    }

    private fun observeExport() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { exportViewModel.uiState.collect(::renderExportState) }
                launch { exportViewModel.events.collect(::handleExportEvent) }
            }
        }
    }

    private fun renderExportState(state: ExportUiState) {
        binding.exportButton.isEnabled = !state.isExporting
        binding.exportButton.setText(
            if (state.isExporting) R.string.export_in_progress else R.string.export_action,
        )
    }

    private fun handleExportEvent(event: ExportEvent) {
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

    private fun render(state: WordListUiState) {
        if (state.isLoading) {
            states.showLoading()
        } else if (state.errorMessage != null && state.words.isEmpty()) {
            states.showError(state.errorMessage, onRetry = viewModel::retry)
        } else if (state.words.isEmpty()) {
            states.showEmpty()
        } else {
            states.showContent()
        }

        binding.addWordFab.isVisible = !state.isLoading && state.words.isNotEmpty()

        syncFilterChip(state.filter)
        if (binding.searchInput.text?.toString() != state.searchQuery) {
            binding.searchInput.setText(state.searchQuery)
            binding.searchInput.setSelection(state.searchQuery.length)
        }
        wordAdapter.submitList(state.words)
        syncWidgetIfChanged(state.words)
        binding.listSummary.text = getString(
            R.string.list_summary_format,
            state.totalCount,
            state.dueCount,
        )

        if (!state.isLoading && state.words.isEmpty()) {
            renderEmptyState(
                filteredEmpty = state.totalCount > 0,
                searching = state.searchQuery.isNotBlank() && state.totalCount > 0,
            )
        }

        // 列表已有数据时，错误用 Snackbar 提示，不打断浏览。
        if (state.errorMessage != null && state.words.isNotEmpty()) {
            Snackbar.make(binding.root, state.errorMessage, Snackbar.LENGTH_LONG).show()
            viewModel.consumeError()
        }
    }

    private fun renderEmptyState(filteredEmpty: Boolean, searching: Boolean) {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(
            when {
                searching -> R.string.empty_search_title
                filteredEmpty -> R.string.empty_filter_title
                else -> R.string.empty_list_title
            },
        )
        emptyState.findViewById<TextView>(R.id.empty_message).setText(
            when {
                searching -> R.string.empty_search_message
                filteredEmpty -> R.string.empty_filter_message
                else -> R.string.empty_list_message
            },
        )

        val primaryButton = emptyState.findViewById<MaterialButton>(R.id.empty_primary_button)
        primaryButton.isVisible = true
        if (searching) {
            primaryButton.setText(R.string.action_clear_search)
            primaryButton.setOnClickListener { viewModel.clearSearch() }
        } else if (filteredEmpty) {
            primaryButton.setText(R.string.action_view_all)
            primaryButton.setOnClickListener { viewModel.setFilter(WordFilter.ALL) }
        } else {
            primaryButton.setText(R.string.action_add_word)
            primaryButton.setOnClickListener { showAddDialog() }
        }

        val secondaryButton = emptyState.findViewById<MaterialButton>(R.id.empty_secondary_button)
        if (filteredEmpty && !searching) {
            secondaryButton.isVisible = true
            secondaryButton.setText(R.string.export_action)
            secondaryButton.setOnClickListener { showExportFormatDialog() }
        } else {
            secondaryButton.isVisible = false
        }
    }

    private fun syncFilterChip(filter: WordFilter) {
        val chipId = when (filter) {
            WordFilter.ALL -> R.id.chip_all
            WordFilter.DUE -> R.id.chip_due
            WordFilter.MASTERED -> R.id.chip_mastered
        }
        if (binding.filterChips.checkedChipId != chipId) {
            binding.filterChips.check(chipId)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_WORD_ID = "wordId"
    }
}
