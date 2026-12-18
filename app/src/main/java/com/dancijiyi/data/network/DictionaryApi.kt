package com.dancijiyi.data.network

import org.json.JSONArray
import org.json.JSONException
import java.io.IOException
import java.net.URLEncoder

/** 一条词义里的具体解释。 */
data class SenseDefinition(
    val text: String,
    val example: String?,
)

/** 按词性聚合的一组释义。 */
data class WordSense(
    val partOfSpeech: String,
    val definitions: List<SenseDefinition>,
)

/** 在线词典返回的一条词条。 */
data class DictionaryEntry(
    val word: String,
    val phonetic: String?,
    val audioUrl: String?,
    val senses: List<WordSense>,
) {
    /** 供列表/详情页展示的一行摘要。 */
    fun summary(): String = senses
        .take(2)
        .joinToString("；") { sense ->
            val first = sense.definitions.firstOrNull()?.text.orEmpty()
            "${sense.partOfSpeech}. $first"
        }
}

/**
 * 在线词典数据源。
 *
 * 使用免费的 Free Dictionary API（无需 key）：`/api/v2/entries/en/{word}`。
 * 只依赖 HttpFetcher，便于用假实现替换后做单元测试。
 */
interface DictionarySource {
    suspend fun lookup(word: String): DictionaryEntry
}

class RemoteDictionarySource(
    private val fetcher: HttpFetcher = HttpFetcher,
) : DictionarySource {

    override suspend fun lookup(word: String): DictionaryEntry {
        val cleaned = word.trim().lowercase()
        if (cleaned.isEmpty()) throw IOException("请先输入单词")

        val url = "$BASE_URL/${URLEncoder.encode(cleaned, "UTF-8")}"
        val body = fetcher.fetchText(url).getOrThrow()
        return parse(body, cleaned)
    }

    /** 解析词典 JSON；接口找不到单词时返回 `{"title": "No Definitions Found"}`。 */
    internal fun parse(body: String, fallbackWord: String = ""): DictionaryEntry {
        val array = try {
            JSONArray(body)
        } catch (error: JSONException) {
            throw IOException("词典返回格式异常，无法解析")
        }

        if (array.length() == 0) throw IOException("没有查询到该单词的释义")

        val first = array.optJSONObject(0) ?: throw IOException("没有查询到该单词的释义")
        val word = first.optString("word")
        val phonetic = first.optString("phonetic").takeIf { it.isNotBlank() }

        var audio: String? = null
        val phonetics = first.optJSONArray("phonetics")
        if (phonetics != null) {
            for (index in 0 until phonetics.length()) {
                val item = phonetics.optJSONObject(index) ?: continue
                val candidate = item.optString("audio")
                if (audio == null && candidate.isNotBlank()) audio = candidate
            }
        }

        val senses = mutableListOf<WordSense>()
        val meanings = first.optJSONArray("meanings")
        if (meanings != null) {
            for (index in 0 until meanings.length()) {
                val meaning = meanings.optJSONObject(index) ?: continue
                val partOfSpeech = meaning.optString("partOfSpeech").ifBlank { "释义" }
                val definitions = mutableListOf<SenseDefinition>()
                val items = meaning.optJSONArray("definitions")
                if (items != null) {
                    for (itemIndex in 0 until minOf(items.length(), 3)) {
                        val item = items.optJSONObject(itemIndex) ?: continue
                        val text = item.optString("definition").trim()
                        if (text.isEmpty()) continue
                        definitions += SenseDefinition(
                            text = text,
                            example = item.optString("example").trim().takeIf { it.isNotEmpty() },
                        )
                    }
                }
                if (definitions.isNotEmpty()) {
                    senses += WordSense(partOfSpeech = partOfSpeech, definitions = definitions)
                }
            }
        }

        if (senses.isEmpty()) throw IOException("没有查询到该单词的释义")
        return DictionaryEntry(word = word.ifBlank { fallbackWord }, phonetic = phonetic, audioUrl = audio, senses = senses)
    }

    private companion object {
        const val BASE_URL = "https://api.dictionaryapi.dev/api/v2/entries/en"
    }
}