package com.dancijiyi.data

import kotlinx.coroutines.flow.Flow

/**
 * 鏂拌瘝浠撳簱锛氭煡璇㈠皻鏈紑濮嬪涔狅紙澶嶄範绛夌骇涓?0锛夌殑鍗曡瘝銆? */
class NewWordRepository(private val newWordDao: NewWordDao) {

    fun observeNewWords(): Flow<List<DueReviewWord>> = newWordDao.observeNewWords()
}