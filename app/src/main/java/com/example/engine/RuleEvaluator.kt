package com.example.engine

import com.example.data.local.LocationZoneEntity
import com.example.data.local.WallpaperRuleEntity
import com.example.data.model.TimeOfDayPhase
import java.util.Calendar

data class ActiveRuleResult(
    val matchingRule: WallpaperRuleEntity?,
    val activeZone: LocationZoneEntity?,
    val timePhase: TimeOfDayPhase,
    val formattedTime: String
)

object RuleEvaluator {

    fun parseFolderIds(csv: String): List<Long> =
        csv.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .distinct()

    fun encodeFolderIds(ids: Collection<Long>): String =
        ids.distinct().joinToString(",")

    fun isTimeMatching(
        rule: WallpaperRuleEntity,
        hour: Int,
        minute: Int,
        dayOfWeekCalendar: Int
    ): Boolean {
        val dayBit = when (dayOfWeekCalendar) {
            Calendar.MONDAY -> 1 shl 0
            Calendar.TUESDAY -> 1 shl 1
            Calendar.WEDNESDAY -> 1 shl 2
            Calendar.THURSDAY -> 1 shl 3
            Calendar.FRIDAY -> 1 shl 4
            Calendar.SATURDAY -> 1 shl 5
            Calendar.SUNDAY -> 1 shl 6
            else -> 1 shl 0
        }
        if (rule.daysOfWeekMask and dayBit == 0) return false

        val now = hour * 60 + minute
        val start = rule.startHour * 60 + rule.startMinute
        val end = rule.endHour * 60 + rule.endMinute

        return if (start <= end) {
            now in start..end
        } else {
            // Overnight range (e.g., 21:00 -> 06:00)
            now >= start || now <= end
        }
    }

    fun evaluate(
        rules: List<WallpaperRuleEntity>,
        zones: List<LocationZoneEntity>,
        latitude: Double?,
        longitude: Double?,
        overrideZoneId: Long? = null,
        calendar: Calendar = Calendar.getInstance()
    ): ActiveRuleResult {
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val day = calendar.get(Calendar.DAY_OF_WEEK)
        val phase = TimeOfDayPhase.fromHour(hour)
        val formattedTime = String.format("%02d:%02d", hour, minute)

        val matchedZone = LocationHelper.findMatchingZone(
            latitude = latitude,
            longitude = longitude,
            zones = zones,
            overrideZoneId = overrideZoneId
        )

        val candidates = rules.filter { rule ->
            rule.enabled &&
                isTimeMatching(rule, hour, minute, day) &&
                (rule.zoneId == null || (matchedZone != null && rule.zoneId == matchedZone.id))
        }

        // Location-specific rules always beat global time-only rules, then higher priority wins
        val winner = candidates.maxWithOrNull(
            compareBy<WallpaperRuleEntity>(
                { if (it.zoneId != null) 1 else 0 },
                { it.priority },
                { it.createdAt }
            )
        )

        return ActiveRuleResult(
            matchingRule = winner,
            activeZone = matchedZone,
            timePhase = phase,
            formattedTime = formattedTime
        )
    }

    fun formatTimeRange(rule: WallpaperRuleEntity): String {
        if (rule.startHour == 0 && rule.startMinute == 0 && rule.endHour == 23 && rule.endMinute == 59) {
            return "Todo el día"
        }
        return String.format(
            "%02d:%02d – %02d:%02d",
            rule.startHour,
            rule.startMinute,
            rule.endHour,
            rule.endMinute
        )
    }

    fun formatDaysMask(mask: Int): String {
        if (mask and 0b1111111 == 0b1111111) return "Todos los días"
        if (mask == 0b0011111) return "Lun – Vie"
        if (mask == 0b1100000) return "Fin de semana"
        val labels = listOf("L", "M", "X", "J", "V", "S", "D")
        return labels.mapIndexedNotNull { idx, label ->
            if (mask and (1 shl idx) != 0) label else null
        }.joinToString(" ")
    }
}
