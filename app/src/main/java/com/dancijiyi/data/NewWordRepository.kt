package com.dancijiyi.data

import kotlinx.coroutines.flow.Flow

/**
 * 新词仓库：查询尚未开始学习（复习等级为 0）的单词。
 */
class NewWordRepository(private val newWordDao: NewWordDao) {

    fun observeNewWords(): Flow<List<DueReviewWord>> = newWordDao.observeNewWords()

    fun observeNewWordCount(): Flow<Int> = newWordDao.observeNewWordCount()
}