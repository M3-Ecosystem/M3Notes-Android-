package com.m3notes.app.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.m3notes.app.MainActivity
import org.json.JSONObject
import java.security.MessageDigest

/** Local-only one-shot reminders. No note title or content is stored or shown. */
object Reminders {
    private const val PREFS = "local-reminders-v1"
    private const val CHANNEL = "note-reminders-v1"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun key(user: String, note: String, vault: Boolean): String = MessageDigest.getInstance("SHA-256")
        .digest("$user\u0000$note\u0000$vault".toByteArray()).joinToString("") { "%02x".format(it) }
    private fun alarmIntent(context: Context, id: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction("com.m3notes.app.REMINDER")
            .setData(Uri.parse("m3notes-reminder://alarm/$id"))
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    private fun scheduleId(context: Context, id: String, time: Long) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        // Inexact by design: does not require the special exact-alarm permission.
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarmIntent(context, id))
    }
    fun get(context: Context, user: String, note: String, vault: Boolean): Long? =
        runCatching { JSONObject(prefs(context).getString(key(user, note, vault), null) ?: return null).getLong("time") }.getOrNull()
    fun set(context: Context, user: String, note: String, vault: Boolean, time: Long) {
        require(time > System.currentTimeMillis()) { "Choisis une date future" }
        val id = key(user, note, vault)
        val value = JSONObject().put("time", time).put("user", user).put("note", note).put("vault", vault).toString()
        check(prefs(context).edit().putString(id, value).commit()) { "Rappel non enregistré" }
        try { scheduleId(context, id, time) } catch (e: Exception) { prefs(context).edit().remove(id).commit(); throw e }
    }
    fun cancel(context: Context, user: String, note: String, vault: Boolean) {
        val id = key(user, note, vault)
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, id))
        prefs(context).edit().remove(id).apply()
    }
    fun reschedule(context: Context) {
        prefs(context).all.forEach { (id, raw) ->
            val time = runCatching { JSONObject(raw as String).getLong("time") }.getOrNull() ?: return@forEach
            runCatching { scheduleId(context, id, maxOf(time, System.currentTimeMillis() + 1000)) }
        }
    }
    fun fire(context: Context, id: String) {
        val raw = prefs(context).getString(id, null) ?: return
        val record = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val time = record.optLong("time")
        // An old alarm must not consume a reminder that was moved to a later date.
        if (time > System.currentTimeMillis() + 1000) { scheduleId(context, id, time); return }
        prefs(context).edit().remove(id).commit()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Rappels de notes", NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(context, MainActivity::class.java).setAction("com.m3notes.app.OPEN_REMINDER")
            .setData(Uri.parse("m3notes-reminder://open/$id"))
            .putExtra("reminder_user", record.optString("user"))
            .putExtra("reminder_note", record.optString("note"))
            .putExtra("reminder_vault", record.optBoolean("vault"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Rappel M3Notes")
            .setContentText("Une note a un rappel. Ouvre M3Notes pour la consulter.")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(pending).build()
        manager.notify(id.hashCode(), notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED || intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
            Reminders.reschedule(context)
        } else if (intent.action == "com.m3notes.app.REMINDER") {
            intent.data?.lastPathSegment?.let { Reminders.fire(context, it) }
        }
    }
}
