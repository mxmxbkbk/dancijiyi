package com.dancijiyi.ui.mistake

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
import com.dancijiyi.data.MistakeWord
import com.dancijiyi.databinding.FragmentMistakeBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.ScreenStateController
import com.dancijiyi.ui.quiz.QuizFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 错题本页：展示复习/测验中答错的单词（按单词聚合），
 * 点击任意一条进入该单词的测验。
 */
class MistakeFragment : Fragment(R.layout.fragment_mistake) {

    private var _binding: FragmentMistakeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MistakeViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
        )
    }

    private lateinit var adapter: MistakeAdapter
    private lateinit var states: ScreenStateController

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentMistakeBinding.bind(view)
        states = ScreenStateController(binding.root, binding.mistakeContent)

        adapter = MistakeAdapter(onOpen = ::openQuiz)
        binding.mistakeRecycler.adapter = adapter

        setupEmptyState()
        observeUiState()
    }

    private fun openQuiz(mistake: MistakeWord) {
        findNavController().navigate(
            R.id.action_mistake_to_quiz,
            Bundle().apply { putLong(QuizFragment.ARG_WORD_ID, mistake.wordId) },
        )
    }

    private fun setupEmptyState() {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(R.string.empty_mistake_title)
        emptyState.findViewById<TextView>(R.id.empty_message).setText(R.string.empty_mistake_message)

        emptyState.findViewById<MaterialButton>(R.id.empty_primary_button).apply {
            setText(R.string.action_back_to_home)
            setOnClickListener { findNavController().navigateUp() }
        }
        emptyState.findViewById<MaterialButton>(R.id.empty_secondary_button).apply {
            isVisible = true
            setText(R.string.action_start_quiz)
            setOnClickListener {
                findNavController().navigate(R.id.action_mistake_to_quiz)
            }
        }
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: MistakeUiState) {
        when {
            state.isLoading -> states.showLoading()
            state.errorMessage != null && state.mistakes.isEmpty() -> states.showError(
                state.errorMessage,
                onRetry = viewModel::loadMistakes,
            )

            state.mistakes.isEmpty() -> states.showEmpty()
            else -> states.showContent()
        }

        binding.mistakeSummary.text = getString(
            R.string.mistake_summary_format,
            state.mistakes.size,
            state.totalWrongCount,
        )
        adapter.submitList(state.mistakes)

        if (state.errorMessage != null && state.mistakes.isNotEmpty()) {
            Snackbar.make(binding.root, state.errorMessage, Snackbar.LENGTH_LONG).show()
            viewModel.consumeError()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
