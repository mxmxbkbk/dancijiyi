package com.dancijiyi.ui.vocabulary

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.dancijiyi.R
import com.dancijiyi.data.AppContainer
import com.dancijiyi.databinding.FragmentVocabularyListBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.ScreenStateController
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 词库管理页：展示全部已导入词库，支持查看与删除（二次确认）。
 */
class VocabularyListFragment : Fragment(R.layout.fragment_vocabulary_list) {

    private var _binding: FragmentVocabularyListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: VocabularyListViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
            vocabularyRepository = AppContainer.vocabularyRepository(requireContext()),
        )
    }

    private lateinit var adapter: VocabularyAdapter
    private lateinit var states: ScreenStateController

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentVocabularyListBinding.bind(view)
        states = ScreenStateController(binding.root, binding.vocabularyContent)

        adapter = VocabularyAdapter(
            onOpen = { vocabulary ->
                findNavController().navigate(
                    R.id.action_vocabularyList_to_vocabularyDetail,
                    Bundle().apply { putLong(ARG_VOCABULARY_ID, vocabulary.id) },
                )
            },
            onDelete = ::confirmDelete,
        )
        binding.vocabularyRecycler.adapter = adapter

        setupEmptyState()
        observeUiState()
        observeEvents()
    }

    private fun setupEmptyState() {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(R.string.empty_vocabulary_title)
        emptyState.findViewById<TextView>(R.id.empty_message).setText(R.string.empty_vocabulary_message)

        emptyState.findViewById<MaterialButton>(R.id.empty_primary_button).apply {
            setText(R.string.action_back_to_home)
            setOnClickListener { findNavController().navigateUp() }
        }
        emptyState.findViewById<MaterialButton>(R.id.empty_secondary_button).isVisible = false
    }

    private fun confirmDelete(vocabulary: com.dancijiyi.data.VocabularySummary) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_delete_vocabulary)
            .setMessage(
                getString(
                    R.string.dialog_delete_vocabulary_message,
                    vocabulary.name,
                    vocabulary.wordCount,
                ),
            )
            .setPositiveButton(R.string.action_delete) { _, _ ->
                viewModel.deleteVocabulary(vocabulary)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect(::handleEvent)
            }
        }
    }

    private fun render(state: VocabularyUiState) {
        when {
            state.isLoading -> states.showLoading()
            state.errorMessage != null && state.vocabularies.isEmpty() -> states.showError(
                state.errorMessage,
                onRetry = viewModel::retry,
            )

            state.vocabularies.isEmpty() -> states.showEmpty()
            else -> states.showContent()
        }

        binding.vocabularySummary.text = getString(
            R.string.vocabulary_summary_format,
            state.vocabularies.size,
            state.totalWordCount,
        )
        adapter.submitList(state.vocabularies)

        if (state.errorMessage != null && state.vocabularies.isNotEmpty()) {
            Snackbar.make(binding.root, state.errorMessage, Snackbar.LENGTH_LONG).show()
            viewModel.consumeError()
        }
    }

    private fun handleEvent(event: VocabularyEvent) {
        when (event) {
            is VocabularyEvent.Deleted -> Snackbar.make(
                binding.root,
                getString(
                    R.string.vocabulary_deleted_format,
                    event.name,
                    event.wordCount,
                ),
                Snackbar.LENGTH_LONG,
            ).show()

            is VocabularyEvent.Error -> Snackbar.make(
                binding.root,
                event.message,
                Snackbar.LENGTH_LONG,
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_VOCABULARY_ID = "vocabularyId"
    }
}