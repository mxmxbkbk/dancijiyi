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
import com.dancijiyi.databinding.FragmentVocabularyDetailBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.ScreenStateController
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 词库详情页：展示某个词库下的全部单词。
 */
class VocabularyDetailFragment : Fragment(R.layout.fragment_vocabulary_detail) {

    private var _binding: FragmentVocabularyDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: VocabularyDetailViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
            vocabularyRepository = AppContainer.vocabularyRepository(requireContext()),
        )
    }

    private lateinit var adapter: VocabularyWordAdapter
    private lateinit var states: ScreenStateController

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentVocabularyDetailBinding.bind(view)
        states = ScreenStateController(binding.root, binding.vocabularyWordContent)

        adapter = VocabularyWordAdapter()
        binding.vocabularyWordRecycler.adapter = adapter

        setupEmptyState()
        observeUiState()

        val vocabularyId = arguments?.getLong(VocabularyListFragment.ARG_VOCABULARY_ID, -1L) ?: -1L
        viewModel.load(vocabularyId)
    }

    private fun setupEmptyState() {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(R.string.empty_vocabulary_words_title)
        emptyState.findViewById<TextView>(R.id.empty_message)
            .setText(R.string.empty_vocabulary_words_message)

        emptyState.findViewById<MaterialButton>(R.id.empty_primary_button).apply {
            setText(R.string.action_back_to_list)
            setOnClickListener { findNavController().navigateUp() }
        }
        emptyState.findViewById<MaterialButton>(R.id.empty_secondary_button).isVisible = false
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: VocabularyDetailUiState) {
        when {
            state.isLoading -> states.showLoading()
            state.errorMessage != null && state.words.isEmpty() -> states.showError(
                state.errorMessage,
                onRetry = viewModel::retry,
            )

            state.words.isEmpty() -> states.showEmpty()
            else -> states.showContent()
        }

        binding.vocabularyWordSummary.text = getString(
            R.string.vocabulary_word_summary_format,
            state.name.ifEmpty { getString(R.string.vocabulary_unnamed) },
            state.words.size,
        )
        adapter.submitList(state.words)

        if (state.errorMessage != null && state.words.isNotEmpty()) {
            Snackbar.make(binding.root, state.errorMessage, Snackbar.LENGTH_LONG).show()
            viewModel.consumeError()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}