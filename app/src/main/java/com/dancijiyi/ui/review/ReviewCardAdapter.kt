package com.dancijiyi.ui.review

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.dancijiyi.databinding.ItemReviewWordBinding
import com.dancijiyi.ui.common.formatTimestamp

/**
 * 待复习单词卡片列表：只展示单词、等级与应复习时间。
 */
class ReviewCardAdapter : ListAdapter<ReviewCard, ReviewCardAdapter.ReviewCardViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewCardViewHolder {
        val binding = ItemReviewWordBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ReviewCardViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ReviewCardViewHolder, position: Int) {
        val card = getItem(position)
        with(holder.binding) {
            reviewItemWord.text = card.word
            reviewItemMeaning.text = card.meaning
            reviewItemLevel.text = root.context.getString(
                com.dancijiyi.R.string.review_item_level_format,
                card.memoryLevel,
            )
            reviewItemDue.text = root.context.getString(
                com.dancijiyi.R.string.review_item_due_format,
                formatTimestamp(card.nextReviewAt),
            )
        }
    }

    class ReviewCardViewHolder(
        val binding: ItemReviewWordBinding,
    ) : RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<ReviewCard>() {
        override fun areItemsTheSame(oldItem: ReviewCard, newItem: ReviewCard): Boolean =
            oldItem.wordId == newItem.wordId

        override fun areContentsTheSame(oldItem: ReviewCard, newItem: ReviewCard): Boolean =
            oldItem == newItem
    }
}