package com.dancijiyi.ui.study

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
import com.dancijiyi.databinding.FragmentStudyBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.ScreenStateController
import com.dancijiyi.widgetsync.WidgetRefreshScheduler
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 新词学习页骨架：展示今日剩余新词数量与单词卡片。
 * 完成本轮后由 ViewModel 把新词写入复习计划，弹窗提示已加入复习计划。
 */
class StudyFragment : Fragment(R.layout.fragment_study) {

    private var _binding: FragmentStudyBinding? = null
    private val binding get() = _binding!!

    private val viewModel: StudyViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
            studyRecordRepository = AppContainer.studyRecordRepository(requireContext()),
            newWordRepository = AppContainer.newWordRepository(requireContext()),
        )
    }

    private lateinit var states: ScreenStateController

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentStudyBinding.bind(view)
        states = ScreenStateController(binding.root, binding.studyContent)

        setupEmptyState()
        setupActions()
        observeUiState()
        observeEvents()
    }

    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is StudyEvent.Finished -> {
                            // 写回后 words.reviewAt 已变化，立即同步桌面小组件。
                            runCatching {
                                WidgetRefreshScheduler.refreshNow(
                                    requireContext().applicationContext,
                                )
                            }
                            showFinishedDialog(event.count)
                        }
                    }
                }
            }
        }
    }

    private fun showFinishedDialog(count: Int) {
        if (!isAdded) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.study_finished_title)
            .setMessage(getString(R.string.study_finished_message, count))
            .setPositiveButton(R.string.study_finished_back) { _, _ ->
                findNavController().navigateUp()
            }
            .setNegativeButton(R.string.action_ok, null)
            .show()
    }

    private fun setupActions() {
        binding.studyRevealButton.setOnClickListener { viewModel.revealAnswer() }
        binding.studyNextButton.setOnClickListener { viewModel.nextCard() }
    }

    private fun setupEmptyState() {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(R.string.empty_study_title)
        emptyState.findViewById<TextView>(R.id.empty_message).setText(R.string.empty_study_message)

        emptyState.findViewById<MaterialButton>(R.id.empty_primary_button).apply {
            setText(R.string.action_back_to_home)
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

    private fun render(state: StudyUiState) {
        val hasCard = state.currentCard != null && !state.isFinished

        when {
            state.isLoading -> states.showLoading()
            !hasCard && state.errorMessage != null -> states.showError(
                state.errorMessage,
                onRetry = viewModel::loadNewWords,
            )

            state.isEmpty || (!hasCard && !state.isLoading) -> states.showEmpty()
            else -> states.showContent()
        }

        binding.studyRemainingCount.text = state.remainingCount.toString()

        if (!hasCard) {
            return
        }

        val card = state.currentCard!!
        binding.studyProgressText.text = getString(
            R.string.study_progress_format,
            (state.currentIndex + 1).coerceAtMost(state.queue.size),
            state.queue.size,
        )

        binding.studyWord.text = card.word
        binding.studyMeaning.text = card.meaning
        binding.studyMeaning.isVisible = state.isAnswerRevealed
        binding.studyRevealButton.isVisible = !state.isAnswerRevealed

        val isLast = state.currentIndex >= state.queue.size - 1
        binding.studyNextButton.isEnabled = !state.isSaving
        binding.studyNextButton.setText(
            when {
                state.isSaving -> R.string.study_saving
                isLast -> R.string.study_finish
                else -> R.string.study_next
            },
        )

        state.errorMessage?.let { message ->
            Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
            viewModel.consumeError()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
