package com.springrain.wintergreen.data.local

import androidx.room.TypeConverter

/**
 * Room TypeConverters：以分隔字元儲存清單，避免為小型陣列另開資料表。
 * 使用 U+001F（Unit Separator）避免與使用者輸入衝突。
 */
class Converters {
    @TypeConverter
    fun stringListToString(value: List<String>): String = value.joinToString(SEP)

    @TypeConverter
    fun stringToStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(SEP)

    @TypeConverter
    fun floatListToString(value: List<Float>): String = value.joinToString(",") { "%.3f".format(java.util.Locale.US, it) }

    @TypeConverter
    fun stringToFloatList(value: String): List<Float> =
        if (value.isBlank()) emptyList() else value.split(",").mapNotNull { it.toFloatOrNull() }

    private companion object { const val SEP = "\u001F" }
}
