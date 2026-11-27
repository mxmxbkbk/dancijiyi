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
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * 复习页骨架：展示今日待复习数量与到期单词卡片。
 * 不做答题对错判断，也不更新记忆等级。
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

    private lateinit var adapter: ReviewCardAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentReviewBinding.bind(view)

        adapter = ReviewCardAdapter()
        binding.reviewRecycler.adapter = adapter

        setupEmptyState()
        observeUiState()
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

    private fun render(state: ReviewUiState) {
        val isEmpty = !state.isLoading && state.dueWords.isEmpty()

        binding.root.findViewById<View>(R.id.loading_state).isVisible = state.isLoading
        binding.root.findViewById<View>(R.id.empty_state).isVisible = isEmpty
        binding.reviewContent.isVisible = !state.isLoading && !isEmpty

        binding.reviewDueCount.text = state.dueCount.toString()
        adapter.submitList(state.dueWords)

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