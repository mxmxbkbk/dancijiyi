package com.dancijiyi.data.network

import android.util.Base64
import org.json.JSONObject

/** 一份可下载的词库。 */
data class RemoteWordList(
    val id: String,
    val title: String,
    val subtitle: String,
    val primaryUrl: String,
    val fallbackUrl: String?,
)

/**
 * 内置的在线词库目录。
 *
 * 词库文本来自公开的英语词表仓库；主源走镜像加速，备源走 GitHub API（返回 base64），
 * 两者都不需要账号或 API key。
 */
object RemoteWordListCatalog {

    private const val REPO = "mahavivo/english-wordlists"
    private const val BRANCH = "master"

    private fun primary(path: String): String =
        "https://ghproxy.net/https://raw.githubusercontent.com/$REPO/$BRANCH/$path"

    private fun fallback(path: String): String =
        "https://api.github.com/repos/$REPO/contents/$path?ref=$BRANCH"

    val LISTS: List<RemoteWordList> = listOf(
        RemoteWordList(
            id = "cet4",
            title = "大学英语四级",
            subtitle = "CET-4 · 约 4600 词",
            primaryUrl = primary("CET4_edited.txt"),
            fallbackUrl = fallback("CET4_edited.txt"),
        ),
        RemoteWordList(
            id = "cet6",
            title = "大学英语六级",
            subtitle = "CET-6 · 约 5400 词",
            primaryUrl = primary("CET6_edited.txt"),
            fallbackUrl = fallback("CET6_edited.txt"),
        ),
        RemoteWordList(
            id = "kaoyan",
            title = "考研英语",
            subtitle = "考研大纲 · 约 5500 词",
            primaryUrl = primary("KaoYan_edited.txt"),
            fallbackUrl = fallback("KaoYan_edited.txt"),
        ),
        RemoteWordList(
            id = "toefl",
            title = "托福核心",
            subtitle = "TOEFL · 约 4200 词",
            primaryUrl = primary("TOEFL_edited.txt"),
            fallbackUrl = fallback("TOEFL_edited.txt"),
        ),
    )

    fun find(id: String): RemoteWordList? = LISTS.firstOrNull { it.id == id }
}

/**
 * 下载在线词库并转换成导入器可直接解析的 TSV 文本。
 */
class RemoteWordListRepository(
    private val fetcher: HttpFetcher = HttpFetcher,
) {

    suspend fun download(
        list: RemoteWordList,
        onProgress: (Float) -> Unit = {},
    ): Result<String> = runCatching {
        onProgress(0.05f)
        val raw = fetchWithFallback(list)
        onProgress(0.75f)
        val normalized = WordListNormalizer.normalize(raw)
        if (normalized.isBlank()) {
            throw java.io.IOException("词库内容为空，可能是源文件格式变化")
        }
        onProgress(0.95f)
        normalized
    }

    private suspend fun fetchWithFallback(list: RemoteWordList): String {
        val primary = fetcher.fetchText(list.primaryUrl)
        primary.getOrNull()?.let { return it }

        val fallback = list.fallbackUrl ?: throw (primary.exceptionOrNull()
            ?: java.io.IOException("下载失败"))

        val body = fetcher.fetchText(fallback).getOrElse { throw it }
        return decodeGitHubContents(body)
    }

    /** GitHub Contents API 返回 `{"content": "<base64>", ...}`。 */
    private fun decodeGitHubContents(body: String): String {
        val json = runCatching { JSONObject(body) }.getOrElse {
            throw java.io.IOException("备用源返回格式异常")
        }
        val content = json.optString("content")
        if (content.isBlank()) throw java.io.IOException("备用源没有取到文件内容")
        val bytes = Base64.decode(content.replace("\n", ""), Base64.DEFAULT)
        return bytes.toString(Charsets.UTF_8)
    }
}

/**
 * 把各种公开词表的格式统一成「单词<TAB>释义」。
 *
 * 公开词表常见形态：
 * - 标题行、`(共 4615 条)` 统计行、章节字母 `A`；
 * - 每行 `word 释义`（以第一个空格分隔），中间可能没有逗号或 Tab。
 * 规范化后交给既有的 [com.dancijiyi.data.importer.VocabularyParser] 处理。
 */
object WordListNormalizer {

    private val allowedWord = Regex("^[A-Za-z][A-Za-z'\\- ]{0,39}$")

    fun normalize(raw: String): String {
        val output = StringBuilder()
        raw.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lineSequence()
            .forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) return@forEach
                if (trimmed.startsWith("#") || trimmed.startsWith("(")) return@forEach

                val tabIndex = trimmed.indexOf('\t')
                if (tabIndex > 0) {
                    val word = trimmed.substring(0, tabIndex).trim()
                    val meaning = trimmed.substring(tabIndex + 1).trim()
                    if (word.isNotEmpty() && meaning.isNotEmpty()) {
                        output.append(word).append('\t').append(meaning).append('\n')
                    }
                    return@forEach
                }

                val spaceIndex = trimmed.indexOf(' ')
                if (spaceIndex <= 0) return@forEach

                val word = trimmed.substring(0, spaceIndex).trim()
                val meaning = trimmed.substring(spaceIndex + 1).trim()
                if (!allowedWord.matches(word)) return@forEach
                if (meaning.isEmpty()) return@forEach
                // 释义必须包含中文或英文字母，过滤掉纯符号行。
                if (meaning.none { it.isLetter() }) return@forEach

                output.append(word).append('\t').append(meaning).append('\n')
            }
        return output.toString()
    }
}