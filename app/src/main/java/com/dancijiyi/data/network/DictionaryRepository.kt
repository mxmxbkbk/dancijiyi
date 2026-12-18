package com.dancijiyi.data.network

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import java.io.IOException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** 在线释义的本地缓存，`payload` 为序列化后的 [DictionaryEntry]。 */
@Entity(tableName = "lookup_cache")
data class LookupCache(
    @PrimaryKey val word: String,
    val payload: String,
    val fetchedAt: Long,
)

@Dao
interface LookupCacheDao {

    @Query("SELECT * FROM lookup_cache WHERE word = :word LIMIT 1")
    suspend fun find(word: String): LookupCache?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cache: LookupCache)

    @Query("SELECT COUNT(*) FROM lookup_cache")
    suspend fun count(): Int

    @Query("DELETE FROM lookup_cache WHERE fetchedAt < :before")
    suspend fun deleteOlderThan(before: Long): Int
}

/** 一次查词的结果，`fromCache` 用于提示「离线，展示的是缓存」。 */
data class LookupResult(
    val entry: DictionaryEntry,
    val fromCache: Boolean,
)

/** 词条的 JSON 编解码（缓存用，避免再引入序列化框架）。 */
internal object DictionaryCodec {

    fun encode(entry: DictionaryEntry): String {
        val root = JSONObject()
        root.put("word", entry.word)
        root.put("phonetic", entry.phonetic ?: "")
        root.put("audio", entry.audioUrl ?: "")
        val senses = JSONArray()
        entry.senses.forEach { sense ->
            val senseJson = JSONObject()
            senseJson.put("pos", sense.partOfSpeech)
            val definitions = JSONArray()
            sense.definitions.forEach { definition ->
                definitions.put(
                    JSONObject()
                        .put("text", definition.text)
                        .put("example", definition.example ?: ""),
                )
            }
            senseJson.put("definitions", definitions)
            senses.put(senseJson)
        }
        root.put("senses", senses)
        return root.toString()
    }

    fun decode(raw: String): DictionaryEntry {
        val root = try {
            JSONObject(raw)
        } catch (error: JSONException) {
            throw IOException("缓存已损坏，请重新查询")
        }
        val senses = mutableListOf<WordSense>()
        val senseArray = root.optJSONArray("senses")
        if (senseArray != null) {
            for (index in 0 until senseArray.length()) {
                val senseJson = senseArray.optJSONObject(index) ?: continue
                val definitions = mutableListOf<SenseDefinition>()
                val definitionArray = senseJson.optJSONArray("definitions")
                if (definitionArray != null) {
                    for (definitionIndex in 0 until definitionArray.length()) {
                        val item = definitionArray.optJSONObject(definitionIndex) ?: continue
                        definitions += SenseDefinition(
                            text = item.optString("text"),
                            example = item.optString("example").takeIf { it.isNotEmpty() },
                        )
                    }
                }
                senses += WordSense(
                    partOfSpeech = senseJson.optString("pos").ifBlank { "释义" },
                    definitions = definitions,
                )
            }
        }
        return DictionaryEntry(
            word = root.optString("word"),
            phonetic = root.optString("phonetic").takeIf { it.isNotEmpty() },
            audioUrl = root.optString("audio").takeIf { it.isNotEmpty() },
            senses = senses,
        )
    }
}

/**
 * 查词仓库：先看本地缓存，未命中再联网；联网失败时若有旧缓存则降级使用。
 */
class DictionaryRepository(
    private val cacheDao: LookupCacheDao,
    private val source: DictionarySource = RemoteDictionarySource(),
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend fun lookup(word: String, forceRefresh: Boolean = false): Result<LookupResult> =
        runCatching {
            val key = word.trim().lowercase()
            if (key.isEmpty()) throw IOException("请先输入单词")

            val cached = runCatching { cacheDao.find(key) }.getOrNull()
            val cacheFresh = cached != null && now() - cached.fetchedAt < CACHE_TTL_MS
            if (!forceRefresh && cacheFresh) {
                return@runCatching LookupResult(DictionaryCodec.decode(cached!!.payload), true)
            }

            try {
                val entry = source.lookup(key)
                runCatching {
                    cacheDao.upsert(
                        LookupCache(
                            word = key,
                            payload = DictionaryCodec.encode(entry),
                            fetchedAt = now(),
                        ),
                    )
                }
                LookupResult(entry, fromCache = false)
            } catch (error: IOException) {
                // 网络失败时，有旧缓存就用旧缓存，让功能在离线状态下仍可用。
                if (cached != null) {
                    LookupResult(DictionaryCodec.decode(cached.payload), fromCache = true)
                } else {
                    throw error
                }
            }
        }

    private companion object {
        /** 缓存有效期 7 天。 */
        const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}