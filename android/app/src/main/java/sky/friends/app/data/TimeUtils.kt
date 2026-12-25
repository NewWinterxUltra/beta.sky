package sky.friends.app.data

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ru: Locale = Locale.forLanguageTag("ru")
private val dayFormat = DateTimeFormatter.ofPattern("d MMM", ru).withZone(ZoneId.systemDefault())
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", ru).withZone(ZoneId.systemDefault())
private val fullFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", ru).withZone(ZoneId.systemDefault())

fun parseInstant(iso: String?): Instant? {
    if (iso.isNullOrBlank()) return null
    return runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
        ?: runCatching { Instant.parse(iso) }.getOrNull()
}

fun epochMillis(iso: String?): Long = parseInstant(iso)?.toEpochMilli() ?: 0L

/** «сейчас», «5 мин», «3 ч», «2 д», «12 дек» */
fun timeAgo(iso: String?): String {
    val t = parseInstant(iso) ?: return ""
    val s = Duration.between(t, Instant.now()).seconds
    return when {
        s < 60 -> "сейчас"
        s < 3600 -> "${s / 60} мин"
        s < 86_400 -> "${s / 3600} ч"
        s < 7 * 86_400 -> "${s / 86_400} д"
        else -> dayFormat.format(t)
    }
}

fun clockTime(iso: String?): String = parseInstant(iso)?.let { clockFormat.format(it) } ?: ""

fun fullDate(iso: String?): String = parseInstant(iso)?.let { fullFormat.format(it) } ?: ""
