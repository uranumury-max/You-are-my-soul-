package com.karam.youaremysoul

import org.json.JSONObject

/**
 * A settings event is a field-level patch, not a replacement snapshot.
 * Events are replayed by ascending server sequence; edits to separate fields compose.
 */
internal data class WorldSettingsPatch(
    val worldName: String?,
    val relationshipStartDate: String?,
    val journeyStartDate: String? = null
) {
    fun applyTo(snapshot: WorldSnapshot): WorldSnapshot = snapshot.copy(
        worldName = worldName ?: snapshot.worldName,
        relationshipStartDate = relationshipStartDate ?: snapshot.relationshipStartDate,
        journeyStartDate = journeyStartDate ?: snapshot.journeyStartDate
    )

    companion object {
        fun fromPayload(payload: JSONObject): WorldSettingsPatch? {
            val name = if (payload.has("worldName")) payload.optString("worldName") else null
            val date = if (payload.has("relationshipStartDate")) payload.optString("relationshipStartDate") else null
            val journeyDate = if (payload.has("journeyStartDate")) payload.optString("journeyStartDate") else null
            if (name == null && date == null && journeyDate == null) return null
            if (!WorldEventValidation.settings(name, date, journeyDate)) return null
            return WorldSettingsPatch(name, date, journeyDate)
        }
    }
}
