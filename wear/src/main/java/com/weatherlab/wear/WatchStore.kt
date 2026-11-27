package com.weatherlab.wear

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.time.LocalTime

/**
 * The address, token and quiet hours, kept on the watch. They arrive from the phone app (see ConfigSync).
 * The address and token are encrypted (0.7.36), with a key kept in the watch's keystore, as on the phone.
 */
class WatchStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("weatherlab_watch", Context.MODE_PRIVATE)
    private val secure: SharedPreferences = shared(context.applicationContext, prefs)

    var address: String
        get() = secure.getString("address", "").orEmpty()
        set(value) = secure.edit().putString("address", value.trim()).apply()

    var token: String
        get() = secure.getString("token", "").orEmpty()
        set(value) = secure.edit().putString("token", value.trim()).apply()

    val configured: Boolean get() = address.isNotBlank() && token.isNotBlank()

    // Quiet hours (0.7.28): alerts still show, without a buzz. Set on the phone, in Settings > On your watch.
    var quietOn: Boolean
        get() = prefs.getBoolean("quiet_on", true)
        set(value) = prefs.edit().putBoolean("quiet_on", value).apply()

    var quietStart: Int
        get() = prefs.getInt("quiet_start", 22)
        set(value) = prefs.edit().putInt("quiet_start", value.coerceIn(0, 23)).apply()

    var quietEnd: Int
        get() = prefs.getInt("quiet_end", 7)
        set(value) = prefs.edit().putInt("quiet_end", value.coerceIn(0, 23)).apply()

    fun isQuiet(now: LocalTime = LocalTime.now()): Boolean = quietOn && inQuiet(now.hour, quietStart, quietEnd)

    companion object {
        private const val SECURE_FILE = "weatherlab_watch_secure"
        @Volatile private var opened: SharedPreferences? = null

        /** Opened once per run: tiles and complications make a WatchStore often, and the keystore is slow. */
        private fun shared(context: Context, plain: SharedPreferences): SharedPreferences =
            opened ?: synchronized(this) { opened ?: openSecure(context, plain).also { opened = it } }

        private fun create(context: Context): SharedPreferences = EncryptedSharedPreferences.create(
            context,
            SECURE_FILE,
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )

        /**
         * The encrypted file. If it can't be opened (a damaged key), it's made again and the phone sends the address
         * and token once more. An address and token from before 0.7.36 move over from the plain file and are removed
         * from it.
         */
        private fun openSecure(context: Context, plain: SharedPreferences): SharedPreferences {
            val secure = try {
                create(context)
            } catch (e: Exception) {
                context.deleteSharedPreferences(SECURE_FILE)
                create(context)
            }
            if (plain.contains("token") || plain.contains("address")) {
                secure.edit()
                    .putString("address", plain.getString("address", "").orEmpty())
                    .putString("token", plain.getString("token", "").orEmpty())
                    .commit()
                plain.edit().remove("address").remove("token").commit()
            }
            return secure
        }

        /** True when the hour falls in quiet hours. 22 to 7 crosses midnight; equal start and end means never. */
        fun inQuiet(hour: Int, start: Int, end: Int): Boolean = when {
            start == end -> false
            start < end -> hour in start until end
            else -> hour >= start || hour < end
        }
    }
}
