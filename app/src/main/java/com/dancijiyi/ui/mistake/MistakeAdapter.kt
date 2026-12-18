package com.dancijiyi.ui.mistake

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.dancijiyi.R
import com.dancijiyi.data.MistakeWord
import com.dancijiyi.databinding.ItemMistakeBinding
import com.dancijiyi.ui.common.formatTimestamp

/** 错题列表适配器：单词、释义、答错次数与最近答错时间，点击进入该单词测验。 */
class MistakeAdapter(
    private val onOpen: (MistakeWord) -> Unit,
) : ListAdapter<MistakeWord, MistakeAdapter.MistakeViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MistakeViewHolder {
        val binding = ItemMistakeBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return MistakeViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MistakeViewHolder, position: Int) {
        val mistake = getItem(position)
        with(holder.binding) {
            itemMistakeWord.text = mistake.word
            itemMistakeMeaning.text = mistake.meaning
            itemMistakeCount.text = root.context.getString(
                R.string.mistake_wrong_count_format,
                mistake.wrongCount,
            )
            itemMistakeLast.text = root.context.getString(
                R.string.mistake_last_wrong_format,
                formatTimestamp(mistake.lastWrongAt),
            )
            root.setOnClickListener { onOpen(mistake) }
        }
    }

    class MistakeViewHolder(
        val binding: ItemMistakeBinding,
    ) : RecyclerView.ViewHolder(binding.root)

    private object DiffCallback : DiffUtil.ItemCallback<MistakeWord>() {
        override fun areItemsTheSame(oldItem: MistakeWord, newItem: MistakeWord): Boolean =
            oldItem.wordId == newItem.wordId

        override fun areContentsTheSame(oldItem: MistakeWord, newItem: MistakeWord): Boolean =
            oldItem == newItem
    }
}