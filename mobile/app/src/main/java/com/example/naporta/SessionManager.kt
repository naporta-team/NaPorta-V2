package com.example.naporta

import android.content.Context

object SessionManager {
    private const val PREFS = "naporta_session"
    private const val KEY_GUEST_TOKEN = "guest_token"
    private const val KEY_GUEST_ID = "guest_id"
    private const val KEY_GUEST_NAME = "guest_name"
    private const val KEY_ROOM_NUMBER = "room_number"
    private const val KEY_GUEST_CHECKED_IN = "guest_checked_in"
    private const val KEY_ADMIN_JWT = "admin_jwt"
    private const val KEY_ADMIN_ROLE = "admin_role"
    private const val KEY_ADMIN_NAME = "admin_name"

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- Hóspede ----------

    fun saveGuest(ctx: Context, token: String, id: String, name: String, room: String, checkedIn: String = "") {
        prefs(ctx).edit()
            .putString(KEY_GUEST_TOKEN, token)
            .putString(KEY_GUEST_ID, id)
            .putString(KEY_GUEST_NAME, name)
            .putString(KEY_ROOM_NUMBER, room)
            .putString(KEY_GUEST_CHECKED_IN, checkedIn)
            .apply()
    }

    fun getGuestToken(ctx: Context): String? = prefs(ctx).getString(KEY_GUEST_TOKEN, null)
    fun getGuestId(ctx: Context): String? = prefs(ctx).getString(KEY_GUEST_ID, null)
    fun getGuestName(ctx: Context): String? = prefs(ctx).getString(KEY_GUEST_NAME, null)
    fun getRoomNumber(ctx: Context): String? = prefs(ctx).getString(KEY_ROOM_NUMBER, null)
    fun getGuestCheckedIn(ctx: Context): String? = prefs(ctx).getString(KEY_GUEST_CHECKED_IN, null)

    fun clearGuest(ctx: Context) {
        prefs(ctx).edit()
            .remove(KEY_GUEST_TOKEN)
            .remove(KEY_GUEST_ID)
            .remove(KEY_GUEST_NAME)
            .remove(KEY_ROOM_NUMBER)
            .remove(KEY_GUEST_CHECKED_IN)
            .apply()
    }

    // ---------- Equipe (admin / employee) ----------

    fun saveAdmin(ctx: Context, jwt: String, role: String, name: String = "") {
        prefs(ctx).edit()
            .putString(KEY_ADMIN_JWT, jwt)
            .putString(KEY_ADMIN_ROLE, role)
            .putString(KEY_ADMIN_NAME, name)
            .apply()
    }

    fun saveAdminJwt(ctx: Context, jwt: String) {
        prefs(ctx).edit().putString(KEY_ADMIN_JWT, jwt).apply()
    }

    fun getAdminJwt(ctx: Context): String? = prefs(ctx).getString(KEY_ADMIN_JWT, null)
    fun getAdminRole(ctx: Context): String? = prefs(ctx).getString(KEY_ADMIN_ROLE, null)
    fun getAdminName(ctx: Context): String? = prefs(ctx).getString(KEY_ADMIN_NAME, null)

    fun adminBearer(ctx: Context): String = "Bearer ${getAdminJwt(ctx).orEmpty()}"

    fun clearAdmin(ctx: Context) {
        prefs(ctx).edit()
            .remove(KEY_ADMIN_JWT)
            .remove(KEY_ADMIN_ROLE)
            .remove(KEY_ADMIN_NAME)
            .apply()
    }
}