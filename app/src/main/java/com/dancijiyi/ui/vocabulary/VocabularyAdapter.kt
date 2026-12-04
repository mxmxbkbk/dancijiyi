package com.dancijiyi.ui.vocabulary

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.dancijiyi.R
import com.dancijiyi.data.VocabularySummary
import com.dancijiyi.databinding.ItemVocabularyBinding
import com.dancijiyi.ui.common.formatTimestamp

/**
 * 词库列表适配器：名称、单词总数、导入时间，点击进入词库，右侧按钮删除。
 */
class VocabularyAdapter(
    private val onOpen: (VocabularySummary) -> Unit,
    private val onDelete: (VocabularySummary) -> Unit,
) : ListAdapter<VocabularySummary, VocabularyAdapter.VocabularyViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VocabularyViewHolder {
        val binding = ItemVocabularyBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return VocabularyViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VocabularyViewHolder, position: Int) {
        val vocabulary = getItem(position)
        with(holder.binding) {
            vocabularyName.text = vocabulary.name
            vocabularyCount.text = root.context.getString(
                R.string.vocabulary_count_format,
                vocabulary.wordCount,
            )
            vocabularyImportedAt.text = root.context.getString(
                R.string.vocabulary_imported_format,
                formatTimestamp(vocabulary.importedAt),
            )
            root.setOnClickListener { onOpen(vocabulary) }
            vocabularyDeleteButton.setOnClickListener { onDelete(vocabulary) }
        }
    }

    class VocabularyViewHolder(
        val binding: ItemVocabularyBinding,
    ) : RecyclerView.ViewHolder(binding.root)

    private object DiffCallback : DiffUtil.ItemCallback<VocabularySummary>() {
        override fun areItemsTheSame(
            oldItem: VocabularySummary,
            newItem: VocabularySummary,
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: VocabularySummary,
            newItem: VocabularySummary,
        ): Boolean = oldItem == newItem
    }
}