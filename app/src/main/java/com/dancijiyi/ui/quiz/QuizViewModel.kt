package com.dancijiyi.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.ReviewLogRepository
import com.dancijiyi.data.StudyRecordRepository
import com.dancijiyi.data.WordRepository
import com.dancijiyi.domain.ebbinghaus.EbbinghausUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** 一道选择题：给出单词，从 4 个释义里选正确的一个。 */
data class QuizQuestion(
    val wordId: Long,
    val word: String,
    val correctMeaning: String,
    val options: List<String>,
    val correctIndex: Int,
)

data class QuizUiState(
    val isLoading: Boolean = true,
    val questions: List<QuizQuestion> = emptyList(),
    val index: Int = 0,
    val selectedIndex: Int? = null,
    val correctCount: Int = 0,
    val isFinished: Boolean = false,
    val message: String? = null,
) {
    val current: QuizQuestion? get() = questions.getOrNull(index)
    val total: Int get() = questions.size
    val answered: Boolean get() = selectedIndex != null
}

/**
 * 测验模式：随机抽题做选择题，答对升级、答错重置，并把每次作答写入复习日志。
 *
 * 与「复习自评」的区别：这里由系统判分，用户无法自评，结果更接近真实测试。
 */
class QuizViewModel(
    private val wordRepository: WordRepository,
    private val studyRecordRepository: StudyRecordRepository,
    private val reviewLogRepository: ReviewLogRepository,
    private val random: Random = Random.Default,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    fun start(questionCount: Int = DEFAULT_QUESTIONS) {
        viewModelScope.launch {
            _uiState.value = QuizUiState(isLoading = true)
            val words = runCatching { wordRepository.getAll() }
                .getOrElse { error ->
                    _uiState.value = QuizUiState(
                        isLoading = false,
                        message = error.message ?: "读取单词失败",
                    )
                    return@launch
                }

            val usable = words.filter { it.meaning.isNotBlank() && it.word.isNotBlank() }
            if (usable.size < MIN_WORDS) {
                _uiState.value = QuizUiState(
                    isLoading = false,
                    message = "至少需要 $MIN_WORDS 个单词才能开始测验",
                )
                return@launch
            }

            val picked = usable.shuffled(random).take(questionCount)
            val questions = picked.map { word ->
                val distractors = usable
                    .asSequence()
                    .filter { it.id != word.id && it.meaning != word.meaning }
                    .map { it.meaning }
                    .distinct()
                    .shuffled(random)
                    .take(3)
                    .toList()
                val options = (distractors + word.meaning).shuffled(random)
                QuizQuestion(
                    wordId = word.id,
                    word = word.word,
                    correctMeaning = word.meaning,
                    options = options,
                    correctIndex = options.indexOf(word.meaning),
                )
            }
            _uiState.value = QuizUiState(isLoading = false, questions = questions)
        }
    }

    fun answer(index: Int) {
        val state = _uiState.value
        val question = state.current ?: return
        if (state.answered) return

        val correct = index == question.correctIndex
        _uiState.update {
            it.copy(
                selectedIndex = index,
                correctCount = it.correctCount + if (correct) 1 else 0,
            )
        }

        viewModelScope.launch {
            // 判分后的调度写回：答对升级，答错归零；满级不再排期。
            runCatching {
                val baseline = now()
                if (correct) {
                    val level = EbbinghausUtil.onReviewCorrect(studyRecordRepository.levelOf(question.wordId))
                    if (!EbbinghausUtil.isMastered(level)) {
                        EbbinghausUtil.calculateNextReviewTime(level, baseline)?.let { next ->
                            studyRecordRepository.updateSchedule(question.wordId, level, next)
                        }
                    }
                } else {
                    EbbinghausUtil.calculateNextReviewTime(EbbinghausUtil.onReviewWrong(), baseline)
                        ?.let { next ->
                            studyRecordRepository.updateSchedule(question.wordId, 0, next)
                        }
                }
                reviewLogRepository.record(question.wordId, correct, "QUIZ")
            }
        }
    }

    fun next() {
        val state = _uiState.value
        if (!state.answered) return
        val nextIndex = state.index + 1
        if (nextIndex >= state.questions.size) {
            _uiState.update { it.copy(isFinished = true, selectedIndex = null) }
        } else {
            _uiState.update { it.copy(index = nextIndex, selectedIndex = null) }
        }
    }

    fun restart() = start()

    private companion object {
        const val DEFAULT_QUESTIONS = 10
        const val MIN_WORDS = 4
    }
}