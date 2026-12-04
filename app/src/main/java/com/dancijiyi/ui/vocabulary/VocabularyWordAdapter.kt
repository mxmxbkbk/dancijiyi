package com.dancijiyi.ui.vocabulary

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.dancijiyi.data.Word
import com.dancijiyi.databinding.ItemWordBinding
import com.dancijiyi.ui.common.stageLabel

/**
 * 词库内单词列表：复用 item_word 布局，只展示单词、释义与记忆阶段。
 */
class VocabularyWordAdapter : ListAdapter<Word, VocabularyWordAdapter.WordViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WordViewHolder {
        val binding = ItemWordBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return WordViewHolder(binding)
    }

    override fun onBindViewHolder(holder: WordViewHolder, position: Int) {
        val word = getItem(position)
        with(holder.binding) {
            itemWord.text = word.word
            itemMeaning.text = word.meaning
            itemStage.text = stageLabel(root.context, word.memoryStage)
            itemStage.isVisible = true
            // 词库详情不展示到期状态，避免与复习页语义混淆。
            itemDue.isVisible = false
        }
    }

    class WordViewHolder(
        val binding: ItemWordBinding,
    ) : RecyclerView.ViewHolder(binding.root)

    private object DiffCallback : DiffUtil.ItemCallback<Word>() {
        override fun areItemsTheSame(oldItem: Word, newItem: Word): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Word, newItem: Word): Boolean =
            oldItem == newItem
    }
}