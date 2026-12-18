package com.dancijiyi.ui.common

import android.content.Context
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import com.dancijiyi.R
import com.dancijiyi.data.Word
import com.dancijiyi.databinding.DialogWordEditorBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** 在线查释义的轻量接口，调用方注入实现（真实网络或测试假实现）。 */
fun interface WordLookup {
    suspend fun meaning(word: String): Result<String>
}

/**
 * 新增/编辑单词共用的轻量对话框。只做输入校验与回调，
 * 数据库写入由页面 ViewModel 完成；传入 [lookup] 时额外提供「查释义」按钮。
 */
object WordEditorDialog {

    fun show(
        context: Context,
        inflater: LayoutInflater,
        existing: Word? = null,
        lookup: WordLookup? = null,
        onSave: (word: String, meaning: String) -> Unit,
    ) {
        val binding = DialogWordEditorBinding.inflate(inflater)
        existing?.let {
            binding.wordInput.setText(it.word)
            binding.meaningInput.setText(it.meaning)
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(
                if (existing == null) R.string.dialog_add_word else R.string.dialog_edit_word,
            )
            .setView(binding.root)
            .setPositiveButton(R.string.action_save, null)
            .setNegativeButton(R.string.action_cancel, null)
            .create()

        val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        dialog.setOnDismissListener { scope.cancel() }

        if (lookup != null) {
            binding.wordLookupButton.isVisible = true
            binding.wordLookupButton.setOnClickListener {
                val word = binding.wordInput.text?.toString()?.trim().orEmpty()
                if (word.isEmpty()) {
                    binding.wordLayout.error = context.getString(R.string.error_word_required)
                    return@setOnClickListener
                }
                binding.wordLayout.error = null
                binding.wordLookupButton.isEnabled = false
                binding.wordLookupButton.setText(R.string.lookup_loading)
                scope.launch {
                    lookup.meaning(word).fold(
                        onSuccess = { meaning ->
                            binding.meaningInput.setText(meaning)
                            binding.meaningLayout.error = null
                        },
                        onFailure = { error ->
                            binding.meaningLayout.error =
                                error.message?.takeIf { it.isNotBlank() }
                                    ?: context.getString(R.string.lookup_failed_format, "网络异常")
                        },
                    )
                    binding.wordLookupButton.isEnabled = true
                    binding.wordLookupButton.setText(R.string.dialog_lookup_meaning)
                }
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val word = binding.wordInput.text?.toString()?.trim().orEmpty()
                val meaning = binding.meaningInput.text?.toString()?.trim().orEmpty()

                binding.wordLayout.error = null
                binding.meaningLayout.error = null

                var valid = true
                if (word.isEmpty()) {
                    binding.wordLayout.error = context.getString(R.string.error_word_required)
                    valid = false
                }
                if (meaning.isEmpty()) {
                    binding.meaningLayout.error = context.getString(R.string.error_meaning_required)
                    valid = false
                }

                if (valid) {
                    onSave(word, meaning)
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }
}