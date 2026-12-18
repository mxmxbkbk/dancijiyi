package com.dancijiyi.ui.review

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
import com.dancijiyi.databinding.FragmentReviewBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import com.dancijiyi.ui.common.ScreenStateController
import com.dancijiyi.ui.common.formatTimestamp
import com.dancijiyi.widgetsync.WidgetRefreshScheduler
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 复习页：按队列逐张展示单词卡片，提供【看释义】【认识】【不认识】。
 * 自评结果经 ViewModel 写入 study_record；队列遍历完弹窗展示完成数量。
 */
class ReviewFragment : Fragment(R.layout.fragment_review) {

    private var _binding: FragmentReviewBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReviewViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
            studyRecordRepository = AppContainer.studyRecordRepository(requireContext()),
        )
    }

    private lateinit var states: ScreenStateController

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentReviewBinding.bind(view)
        states = ScreenStateController(binding.root, binding.reviewContent)

        setupEmptyState()
        setupCardActions()
        observeUiState()
        observeEvents()
    }

    private fun setupCardActions() {
        binding.reviewRevealButton.setOnClickListener { viewModel.revealAnswer() }
        binding.reviewKnownButton.setOnClickListener {
            viewModel.submitRating(ReviewRating.KNOWN)
        }
        binding.reviewUnknownButton.setOnClickListener {
            viewModel.submitRating(ReviewRating.UNKNOWN)
        }
    }

    private fun setupEmptyState() {
        val emptyState = binding.root.findViewById<View>(R.id.empty_state)
        emptyState.findViewById<TextView>(R.id.empty_title).setText(R.string.empty_review_title)
        emptyState.findViewById<TextView>(R.id.empty_message).setText(R.string.empty_review_message)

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

    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect(::handleEvent)
            }
        }
    }

    private fun render(state: ReviewUiState) {
        val hasCard = state.currentCard != null && !state.isFinished

        when {
            state.isLoading -> states.showLoading()
            !hasCard && state.errorMessage != null -> states.showError(
                state.errorMessage,
                onRetry = viewModel::loadQueue,
            )

            !hasCard -> states.showEmpty()
            else -> states.showContent()
        }

        if (!hasCard) {
            return
        }

        val card = state.currentCard!!
        binding.reviewProgress.text = getString(
            R.string.review_progress_format,
            (state.currentIndex + 1).coerceAtMost(state.dueCount),
            state.dueCount,
        )
        binding.reviewProgressBar.progress = state.progressPercent
        binding.reviewDueSummary.text = getString(
            R.string.review_due_summary_format,
            state.dueCount,
            card.memoryLevel,
        )

        binding.reviewCardLevel.text = getString(R.string.review_item_level_format, card.memoryLevel)
        binding.reviewWord.text = card.word
        binding.reviewCardDue.text = getString(
            R.string.review_item_due_format,
            formatTimestamp(card.nextReviewAt),
        )

        binding.reviewMeaning.text = card.meaning
        binding.reviewMeaning.isVisible = state.isAnswerRevealed
        binding.reviewRevealButton.isVisible = !state.isAnswerRevealed

        val enabled = !state.isSaving
        binding.reviewKnownButton.isEnabled = enabled
        binding.reviewUnknownButton.isEnabled = enabled
        binding.reviewRevealButton.isEnabled = enabled

        state.errorMessage?.let { message ->
            Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
            viewModel.consumeError()
        }
    }

    private fun handleEvent(event: ReviewEvent) {
        when (event) {
            is ReviewEvent.Finished -> {
                // 复习写回后立即同步桌面小组件。
                runCatching {
                    WidgetRefreshScheduler.refreshNow(requireContext().applicationContext)
                }
                showFinishedDialog(event.completedCount)
            }
            is ReviewEvent.Error -> Snackbar.make(
                binding.root,
                event.message,
                Snackbar.LENGTH_LONG,
            ).show()
        }
    }

    private fun showFinishedDialog(completedCount: Int) {
        if (!isAdded) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.review_finish_title)
            .setMessage(getString(R.string.review_finish_message, completedCount))
            .setPositiveButton(R.string.review_finish_back) { _, _ ->
                findNavController().navigateUp()
            }
            .setNegativeButton(R.string.review_finish_again) { _, _ ->
                // 还有到期单词时重新拉一轮队列。
                viewModel.restart()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}