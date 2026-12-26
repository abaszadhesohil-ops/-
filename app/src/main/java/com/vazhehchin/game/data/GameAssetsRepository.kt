package com.vazhehchin.game.data

import android.content.Context
import com.vazhehchin.game.domain.GameLevel
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.domain.WordEntry
import org.json.JSONObject

class GameAssetsRepository(private val context: Context) {

    @Volatile
    private var cachedDictionary: Set<String>? = null

    @Volatile
    private var cachedLevels: List<GameLevel>? = null

    fun loadDictionary(): Set<String> {
        cachedDictionary?.let { return it }
        val result = mutableSetOf<String>()
        context.assets.open("persian_dict.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                val norm = PersianNormalizer.normalize(line.trim())
                if (norm.length >= 2) {
                    result.add(norm)
                }
            }
        }
        cachedDictionary = result
        return result
    }

    fun loadLevels(): List<GameLevel> {
        cachedLevels?.let { return it }
        val jsonText = context.assets.open("levels.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("levels")
        val list = ArrayList<GameLevel>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val lettersArr = obj.getJSONArray("letters")
            val letters = List(lettersArr.length()) { idx -> lettersArr.getString(idx) }

            val targetArr = obj.getJSONArray("targetWords")
            val targets = List(targetArr.length()) { idx ->
                val w = targetArr.getJSONObject(idx)
                WordEntry(
                    key = PersianNormalizer.normalize(w.getString("key")),
                    display = w.getString("display"),
                )
            }

            val bonusArr = obj.getJSONArray("bonusWords")
            val bonus = List(bonusArr.length()) { idx ->
                val w = bonusArr.getJSONObject(idx)
                WordEntry(
                    key = PersianNormalizer.normalize(w.getString("key")),
                    display = w.getString("display"),
                )
            }

            list.add(
                GameLevel(
                    id = obj.getInt("id"),
                    zoneIndex = obj.getInt("zoneIndex"),
                    difficulty = obj.getString("difficulty"),
                    letters = letters,
                    targetWords = targets,
                    bonusWords = bonus,
                )
            )
        }
        cachedLevels = list
        return list
    }
}
