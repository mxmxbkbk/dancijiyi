package com.dancijiyi.ui.stats

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dancijiyi.R
import com.dancijiyi.data.AppContainer
import com.dancijiyi.data.DailyCount
import com.dancijiyi.databinding.FragmentStatsBinding
import com.dancijiyi.ui.common.AppViewModelFactory
import kotlinx.coroutines.launch

/** 学习统计页：关键指标 + 近 7 天复习量柱状图 + 掌握情况。 */
class StatsFragment : Fragment(R.layout.fragment_stats) {

    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: StatsViewModel by viewModels {
        AppViewModelFactory(
            repository = AppContainer.wordRepository(requireContext()),
            appContext = requireContext().applicationContext,
            studyRecordRepository = AppContainer.studyRecordRepository(requireContext()),
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentStatsBinding.bind(view)
        observeState()
        viewModel.load()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: StatsUiState) {
        binding.root.findViewById<View>(R.id.loading_state).isVisible = state.isLoading
        binding.statsContent.isVisible = !state.isLoading

        val stats = state.stats
        if (stats == null) {
            binding.statsEmpty.isVisible = true
            binding.statsEmpty.text = state.message ?: getString(R.string.stats_empty)
            return
        }

        binding.statsTotalValue.text = stats.totalReviews.toString()
        binding.statsTodayValue.text = stats.todayReviews.toString()
        binding.statsRateValue.text = "${(stats.correctRate * 100).toInt()}%"
        binding.statsStreakValue.text =
            "${stats.streakDays} ${getString(R.string.stats_streak_unit)}"

        binding.statsMasteryValue.text = getString(
            R.string.stats_mastery_format,
            state.masteredWords,
            state.dueWords,
        )

        binding.statsEmpty.isVisible = stats.totalReviews == 0
        renderBars(stats.dailyCounts)
    }

    /** 用动态 View 画 7 天柱状图，避免为一张图引入图表库。 */
    private fun renderBars(days: List<DailyCount>) {
        val container = binding.statsBars
        container.removeAllViews()

        val max = (days.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
        val density = resources.displayMetrics.density
        val maxHeightPx = (90 * density).toInt()

        days.forEach { day ->
            val column = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }

            val bar = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (18 * density).toInt(),
                    ((day.count.toFloat() / max) * maxHeightPx).toInt().coerceAtLeast(4),
                )
                setBackgroundResource(R.drawable.bg_bar)
            }

            val label = TextView(requireContext()).apply {
                text = if (day.date.dayOfMonth < 10) {
                    "${day.date.dayOfMonth}日"
                } else {
                    "${day.date.dayOfMonth}日"
                }
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(context.getColor(R.color.ink_500))
            }

            val count = TextView(requireContext()).apply {
                text = day.count.toString()
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(context.getColor(R.color.ink_500))
            }

            column.addView(count)
            column.addView(bar)
            column.addView(label)
            container.addView(column)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}