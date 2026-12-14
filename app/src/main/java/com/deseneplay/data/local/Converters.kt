package com.deseneplay.data.local

import androidx.room.TypeConverter
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ShowType

class Converters {

    // ── Channel ──────────────────────────────────────────────

    @TypeConverter
    fun channelToString(channel: Channel): String = channel.name

    @TypeConverter
    fun stringToChannel(value: String): Channel =
        try { Channel.valueOf(value) } catch (_: Exception) { Channel.Unknown }

    // ── AgeRating ────────────────────────────────────────────

    @TypeConverter
    fun ageRatingToString(ageRating: AgeRating): String = ageRating.name

    @TypeConverter
    fun stringToAgeRating(value: String): AgeRating =
        try { AgeRating.valueOf(value) } catch (_: Exception) { AgeRating.Unknown }

    // ── ShowType ─────────────────────────────────────────────

    @TypeConverter
    fun showTypeToString(showType: ShowType): String = showType.name

    @TypeConverter
    fun stringToShowType(value: String): ShowType =
        try { ShowType.valueOf(value) } catch (_: Exception) { ShowType.Unknown }

    // ── Nullable Long (default 0) ────────────────────────────

    @TypeConverter
    fun longToNullableLong(value: Long): Long? = if (value == 0L) null else value

    @TypeConverter
    fun nullableLongToLong(value: Long?): Long = value ?: 0L
}