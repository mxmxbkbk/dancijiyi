package com.dancijiyi.ui.common

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dancijiyi.data.NewWordRepository
import com.dancijiyi.data.StudyRecordRepository
import com.dancijiyi.data.VocabularyRepository
import com.dancijiyi.data.WordRepository
import com.dancijiyi.data.exporter.WordExportManager
import com.dancijiyi.data.importer.LocalFileReader
import com.dancijiyi.ui.detail.WordDetailViewModel
import com.dancijiyi.ui.exporter.ExportViewModel
import com.dancijiyi.ui.importer.ImportViewModel
import com.dancijiyi.ui.review.ReviewViewModel
import com.dancijiyi.ui.study.StudyViewModel
import com.dancijiyi.ui.vocabulary.VocabularyDetailViewModel
import com.dancijiyi.ui.vocabulary.VocabularyListViewModel
import com.dancijiyi.ui.wordlist.WordListViewModel

/**
 * 为需要 Repository / 文件读取器的 ViewModel 提供依赖。
 */
class AppViewModelFactory(
    private val repository: WordRepository,
    private val appContext: Context,
    private val studyRecordRepository: StudyRecordRepository? = null,
    private val newWordRepository: NewWordRepository? = null,
    private val vocabularyRepository: VocabularyRepository? = null,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(WordListViewModel::class.java) ->
            WordListViewModel(repository) as T

        modelClass.isAssignableFrom(WordDetailViewModel::class.java) ->
            WordDetailViewModel(repository) as T

        modelClass.isAssignableFrom(ImportViewModel::class.java) ->
            ImportViewModel(
                vocabularyRepository = requireNotNull(vocabularyRepository) {
                    "ImportViewModel requires VocabularyRepository"
                },
                fileReader = LocalFileReader(appContext.contentResolver),
            ) as T

        modelClass.isAssignableFrom(ExportViewModel::class.java) ->
            ExportViewModel(
                repository = repository,
                exportManager = WordExportManager(appContext),
            ) as T

        modelClass.isAssignableFrom(ReviewViewModel::class.java) ->
            ReviewViewModel(
                repository = requireNotNull(studyRecordRepository) {
                    "ReviewViewModel requires StudyRecordRepository"
                },
            ) as T

        modelClass.isAssignableFrom(StudyViewModel::class.java) ->
            StudyViewModel(
                repository = requireNotNull(newWordRepository) {
                    "StudyViewModel requires NewWordRepository"
                },
            ) as T

        modelClass.isAssignableFrom(VocabularyListViewModel::class.java) ->
            VocabularyListViewModel(
                repository = requireNotNull(vocabularyRepository) {
                    "VocabularyListViewModel requires VocabularyRepository"
                },
            ) as T

        modelClass.isAssignableFrom(VocabularyDetailViewModel::class.java) ->
            VocabularyDetailViewModel(
                repository = requireNotNull(vocabularyRepository) {
                    "VocabularyDetailViewModel requires VocabularyRepository"
                },
            ) as T

        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}