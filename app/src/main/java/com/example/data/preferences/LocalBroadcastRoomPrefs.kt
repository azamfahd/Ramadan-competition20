package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.CommitteeMember
import com.example.domain.model.CommitteePermissions
import com.example.domain.model.TeamLeaderAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.broadcastRoomDataStore by preferencesDataStore(name = "broadcast_room_prefs")

data class LocalBroadcastRoomState(
    val activeRoomId: String = "",
    val broadcastToken: String = "",
    val cloudBroadcastUrl: String = "",
    val isCloudLive: Boolean = false,
    val allowCommitteeJoin: Boolean = true,
    val lastViewerUrl: String = "",
    val lastTeamLeaderHost: String = "",
    val cachedCommitteeMembers: List<CommitteeMember> = emptyList(),
    val cachedTeamLeaders: List<TeamLeaderAccount> = emptyList()
)

class LocalBroadcastRoomPrefs(private val context: Context) {

    private object Keys {
        val ACTIVE_ROOM_ID = stringPreferencesKey("active_room_id")
        val BROADCAST_TOKEN = stringPreferencesKey("broadcast_token")
        val CLOUD_BROADCAST_URL = stringPreferencesKey("cloud_broadcast_url")
        val IS_CLOUD_LIVE = booleanPreferencesKey("is_cloud_live")
        val ALLOW_COMMITTEE_JOIN = booleanPreferencesKey("allow_committee_join")
        val LAST_VIEWER_URL = stringPreferencesKey("last_viewer_url")
        val LAST_TEAM_LEADER_HOST = stringPreferencesKey("last_team_leader_host")
        val CACHED_COMMITTEE_JSON = stringPreferencesKey("cached_committee_json")
        val CACHED_TEAM_LEADERS_JSON = stringPreferencesKey("cached_team_leaders_json")
    }

    val stateFlow: Flow<LocalBroadcastRoomState> = context.broadcastRoomDataStore.data.map { prefs ->
        LocalBroadcastRoomState(
            activeRoomId = prefs[Keys.ACTIVE_ROOM_ID].orEmpty(),
            broadcastToken = prefs[Keys.BROADCAST_TOKEN].orEmpty(),
            cloudBroadcastUrl = prefs[Keys.CLOUD_BROADCAST_URL].orEmpty(),
            isCloudLive = prefs[Keys.IS_CLOUD_LIVE] ?: false,
            allowCommitteeJoin = prefs[Keys.ALLOW_COMMITTEE_JOIN] ?: true,
            lastViewerUrl = prefs[Keys.LAST_VIEWER_URL].orEmpty(),
            lastTeamLeaderHost = prefs[Keys.LAST_TEAM_LEADER_HOST].orEmpty(),
            cachedCommitteeMembers = decodeMembers(prefs[Keys.CACHED_COMMITTEE_JSON].orEmpty()),
            cachedTeamLeaders = decodeTeamLeaders(prefs[Keys.CACHED_TEAM_LEADERS_JSON].orEmpty())
        )
    }

    suspend fun saveRoom(
        roomId: String,
        token: String,
        cloudUrl: String,
        isLive: Boolean,
        allowCommitteeJoin: Boolean
    ) {
        context.broadcastRoomDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ROOM_ID] = roomId
            prefs[Keys.BROADCAST_TOKEN] = token
            prefs[Keys.CLOUD_BROADCAST_URL] = cloudUrl
            prefs[Keys.IS_CLOUD_LIVE] = isLive
            prefs[Keys.ALLOW_COMMITTEE_JOIN] = allowCommitteeJoin
        }
    }

    suspend fun setCloudLive(isLive: Boolean) {
        context.broadcastRoomDataStore.edit { prefs ->
            prefs[Keys.IS_CLOUD_LIVE] = isLive
        }
    }

    suspend fun setAllowCommitteeJoin(allowed: Boolean) {
        context.broadcastRoomDataStore.edit { prefs ->
            prefs[Keys.ALLOW_COMMITTEE_JOIN] = allowed
        }
    }

    suspend fun saveLastViewerUrl(url: String) {
        context.broadcastRoomDataStore.edit { prefs ->
            prefs[Keys.LAST_VIEWER_URL] = url.trim()
        }
    }

    suspend fun saveLastTeamLeaderHost(hostOrCode: String) {
        context.broadcastRoomDataStore.edit { prefs ->
            prefs[Keys.LAST_TEAM_LEADER_HOST] = hostOrCode.trim()
        }
    }

    suspend fun saveCachedCommitteeMembers(members: List<CommitteeMember>) {
        context.broadcastRoomDataStore.edit { prefs ->
            prefs[Keys.CACHED_COMMITTEE_JSON] = encodeMembers(members)
        }
    }

    suspend fun saveTeamLeaders(leaders: List<TeamLeaderAccount>) {
        context.broadcastRoomDataStore.edit { prefs ->
            prefs[Keys.CACHED_TEAM_LEADERS_JSON] = encodeTeamLeaders(leaders)
        }
    }

    private fun encodeMembers(members: List<CommitteeMember>): String {
        val arr = JSONArray()
        for (m in members) {
            arr.put(
                JSONObject().apply {
                    put("memberId", m.memberId)
                    put("roomId", m.roomId)
                    put("managerUid", m.managerUid)
                    put("displayName", m.displayName)
                    put("normalizedName", m.normalizedName)
                    put("pinSalt", m.pinSalt)
                    put("pinHash", m.pinHash)
                    put("isActive", m.isActive)
                    put("permissions", JSONObject(m.permissions.toMap()))
                }
            )
        }
        return arr.toString()
    }

    private fun decodeMembers(raw: String): List<CommitteeMember> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pObj = obj.optJSONObject("permissions")
                    val pMap = mapOf(
                        "canManageSession" to (pObj?.optBoolean("canManageSession") ?: false),
                        "canSwitchQuestions" to (pObj?.optBoolean("canSwitchQuestions") ?: false),
                        "canControlTimer" to (pObj?.optBoolean("canControlTimer") ?: false),
                        "canRecordScores" to (pObj?.optBoolean("canRecordScores") ?: false),
                        "canRevealAnswer" to (pObj?.optBoolean("canRevealAnswer") ?: false)
                    )
                    add(
                        CommitteeMember(
                            memberId = obj.optString("memberId"),
                            roomId = obj.optString("roomId"),
                            managerUid = obj.optString("managerUid"),
                            displayName = obj.optString("displayName"),
                            normalizedName = obj.optString("normalizedName"),
                            pinSalt = obj.optString("pinSalt"),
                            pinHash = obj.optString("pinHash"),
                            isActive = obj.optBoolean("isActive", true),
                            permissions = CommitteePermissions.fromMap(pMap)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeTeamLeaders(leaders: List<TeamLeaderAccount>): String {
        val arr = JSONArray()
        for (l in leaders) {
            arr.put(
                JSONObject().apply {
                    put("slot", l.slot)
                    put("teamName", l.teamName)
                    put("leaderName", l.leaderName)
                    put("normalizedLeaderName", l.normalizedLeaderName)
                    put("passwordSalt", l.passwordSalt)
                    put("passwordHash", l.passwordHash)
                    put("isActive", l.isActive)
                    put("updatedAtMillis", l.updatedAtMillis)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeTeamLeaders(raw: String): List<TeamLeaderAccount> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        TeamLeaderAccount(
                            slot = obj.optInt("slot", i + 1),
                            teamName = obj.optString("teamName"),
                            leaderName = obj.optString("leaderName"),
                            normalizedLeaderName = obj.optString("normalizedLeaderName"),
                            passwordSalt = obj.optString("passwordSalt"),
                            passwordHash = obj.optString("passwordHash"),
                            isActive = obj.optBoolean("isActive", true),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
