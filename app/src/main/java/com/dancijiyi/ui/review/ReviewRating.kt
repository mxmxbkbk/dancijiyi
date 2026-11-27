package com.dancijiyi.ui.review

/**
 * 复习自评结果。
 *
 * 本期页面只暴露【认识】/【不认识】；
 * [FUZZY] 为后续「模糊」评分预留，当前不参与计算。
 */
enum class ReviewRating {
    UNKNOWN,
    FUZZY,
    KNOWN,
}