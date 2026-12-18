package com.dancijiyi.ui.quiz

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
import com.dancijiyi.databinding.FragmentQuizBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/** 测验模式：4 选 1 选择题，系统判分并写回复习等级。 */
class QuizFragment : Fragment(R.layout.fragment_quiz) {

    private var _binding: FragmentQuizBinding? = null
    private val binding get() = _binding!!

    private var finishDialogShown = false

    /** 错题本传入的单词 id；-1 表示随机测验。 */
    private val focusWordId: Long by lazy {
        arguments?.getLong(ARG_WORD_ID, QuizViewModel.NO_FOCUS_WORD)
            ?: QuizViewModel.NO_FOCUS_WORD
    }

    private val viewModel: QuizViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
            studyRecordRepository = AppContainer.studyRecordRepository(requireContext()),
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentQuizBinding.bind(view)

        setupOptions()
        setupEmptyState()
        observeState()
        viewModel.start(focusWordId = focusWordId)
    }

    private fun setupOptions() {
        listOf(
            binding.quizOptionA,
            binding.quizOptionB,
            binding.quizOptionC,
            binding.quizOptionD,
        ).forEachIndexed { index, button ->
            button.setOnClickListener { viewModel.answer(index) }
        }
        binding.quizNextButton.setOnClickListener { viewModel.next() }
    }

    private fun setupEmptyState() {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(R.string.quiz_empty_title)
        emptyState.findViewById<TextView>(R.id.empty_message).setText(R.string.quiz_empty_message)
        emptyState.findViewById<MaterialButton>(R.id.empty_primary_button).apply {
            setText(R.string.action_back_to_list)
            setOnClickListener { findNavController().navigateUp() }
        }
        emptyState.findViewById<MaterialButton>(R.id.empty_secondary_button).isVisible = false
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: QuizUiState) {
        val question = state.current
        val showEmpty = !state.isLoading && question == null
        binding.root.findViewById<View>(R.id.loading_state).isVisible = state.isLoading
        binding.root.findViewById<View>(R.id.empty_state).isVisible = showEmpty
        binding.quizContent.isVisible = !state.isLoading && question != null

        if (state.isFinished && !finishDialogShown) {
            finishDialogShown = true
            showFinishDialog(state)
        }

        if (question == null) {
            state.message?.let { message ->
                binding.root.findViewById<TextView>(R.id.empty_message).text = message
            }
            return
        }

        val options = listOf(
            binding.quizOptionA,
            binding.quizOptionB,
            binding.quizOptionC,
            binding.quizOptionD,
        )

        binding.quizProgress.text =
            getString(R.string.quiz_progress_format, state.index + 1, state.total)
        binding.quizWord.text = question.word

        options.forEachIndexed { index, button ->
            val text = question.options.getOrNull(index)
            button.isVisible = text != null
            if (text != null) {
                button.text = text
                button.isEnabled = !state.answered
            }
        }

        val feedback = binding.quizFeedback
        if (state.answered) {
            val selected = state.selectedIndex ?: -1
            val correct = selected == question.correctIndex
            question.options.getOrNull(question.correctIndex)?.let { correctText ->
                options.getOrNull(question.correctIndex)?.text = "✓ $correctText"
            }
            if (!correct) {
                question.options.getOrNull(selected)?.let { wrongText ->
                    options.getOrNull(selected)?.text = "✗ $wrongText"
                }
            }
            feedback.isVisible = true
            feedback.text = if (correct) {
                getString(R.string.quiz_correct)
            } else {
                getString(R.string.quiz_wrong_format, question.correctMeaning)
            }
            feedback.setTextColor(
                requireContext().getColor(
                    if (correct) R.color.success_green else R.color.error_red,
                ),
            )
            binding.quizNextButton.isVisible = true
            binding.quizNextButton.setText(
                if (state.index + 1 >= state.total) R.string.quiz_finish else R.string.quiz_next,
            )
            // 选项文字可能换行把按钮顶出屏幕，答完自动滚到底部。
            binding.quizContent.post {
                binding.quizContent.smoothScrollTo(0, binding.quizNextButton.bottom)
            }
        } else {
            feedback.isVisible = false
            binding.quizNextButton.isVisible = false
        }
    }

    private fun showFinishDialog(state: QuizUiState) {
        if (!isAdded) return
        val total = state.total
        val correct = state.correctCount
        val rate = if (total == 0) 0 else correct * 100 / total
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.quiz_finished_title)
            .setMessage(getString(R.string.quiz_finished_message, total, correct, rate))
            .setPositiveButton(R.string.quiz_retry) { _, _ ->
                finishDialogShown = false
                viewModel.restart()
            }
            .setNegativeButton(R.string.quiz_back) { _, _ ->
                findNavController().navigateUp()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_WORD_ID = "wordId"
    }
}
