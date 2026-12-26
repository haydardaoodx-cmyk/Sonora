package com.example.core.companion

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.audio.playback.SonoraPlaybackService
import com.example.core.audio.playback.SonoraSessionCommands
import com.example.core.library.data.db.AlarmEntity
import java.util.Calendar

/**
 * Shared intent action constants for widgets, Quick Settings tile, alarms, and Tasker automation.
 */
object SonoraControlActions {
    const val ACTION_PLAY = "com.aistudio.sonora.control.PLAY"
    const val ACTION_PAUSE = "com.aistudio.sonora.control.PAUSE"
    const val ACTION_TOGGLE = "com.aistudio.sonora.control.TOGGLE"
    const val ACTION_NEXT = "com.aistudio.sonora.control.NEXT"
    const val ACTION_PREV = "com.aistudio.sonora.control.PREV"
    const val ACTION_ALARM_FIRE = "com.aistudio.sonora.control.ALARM_FIRE"

    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_ALARM_PLAYLIST_ID = "alarm_playlist_id"
    const val EXTRA_ALARM_FADE_SEC = "alarm_fade_sec"

    fun sendToPlaybackService(context: Context, action: String, extras: Intent.() -> Unit = {}) {
        val svcIntent = Intent(context, SonoraPlaybackService::class.java).apply {
            this.action = action
            extras()
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, svcIntent)
            } else {
                context.startService(svcIntent)
            }
        }
    }
}

/**
 * Lightweight in-memory snapshot published by [SonoraPlaybackService] for home widgets & QS tile.
 */
object SonoraPlaybackSnapshot {
    @Volatile var title: String = ""
    @Volatile var artist: String = ""
    @Volatile var isPlaying: Boolean = false
}

/**
 * Resizable home-screen widget showing active track info and Play/Pause/Prev/Next controls.
 */
class SonoraWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(appWidgetId, buildViews(context))
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SonoraWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.sonora_widget)
            val title = SonoraPlaybackSnapshot.title.ifBlank { context.getString(R.string.app_name) }
            val artist = SonoraPlaybackSnapshot.artist.ifBlank {
                context.getString(R.string.widget_idle_subtitle)
            }
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (SonoraPlaybackSnapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER, true)
            }
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    10,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            views.setOnClickPendingIntent(R.id.widget_prev, controlPi(context, 11, SonoraControlActions.ACTION_PREV))
            views.setOnClickPendingIntent(R.id.widget_play_pause, controlPi(context, 12, SonoraControlActions.ACTION_TOGGLE))
            views.setOnClickPendingIntent(R.id.widget_next, controlPi(context, 13, SonoraControlActions.ACTION_NEXT))
            return views
        }

        private fun controlPi(context: Context, reqCode: Int, action: String): PendingIntent {
            val intent = Intent(context, AutomationReceiver::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

/**
 * Quick Settings tile toggling Sonora playback directly from the notification shade.
 */
@RequiresApi(Build.VERSION_CODES.N)
class SonoraTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        SonoraControlActions.sendToPlaybackService(this, SonoraControlActions.ACTION_TOGGLE)
        SonoraPlaybackSnapshot.isPlaying = !SonoraPlaybackSnapshot.isPlaying
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        tile.state = if (SonoraPlaybackSnapshot.isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = SonoraPlaybackSnapshot.title.ifBlank { getString(R.string.app_name) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (SonoraPlaybackSnapshot.isPlaying) {
                getString(R.string.tile_playing)
            } else {
                getString(R.string.tile_paused)
            }
        }
        tile.updateTile()
    }
}

/**
 * BroadcastReceiver handling Tasker/automation intents and widget control clicks.
 */
class AutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action in setOf(
                SonoraControlActions.ACTION_PLAY,
                SonoraControlActions.ACTION_PAUSE,
                SonoraControlActions.ACTION_TOGGLE,
                SonoraControlActions.ACTION_NEXT,
                SonoraControlActions.ACTION_PREV
            )
        ) {
            SonoraControlActions.sendToPlaybackService(context, action)
        }
    }
}

/**
 * BroadcastReceiver triggered by [AlarmManager] for Sonora playlist alarms with gradual fade-in.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SonoraControlActions.ACTION_ALARM_FIRE) return
        val playlistId = intent.getLongExtra(SonoraControlActions.EXTRA_ALARM_PLAYLIST_ID, -1L)
        val fadeSec = intent.getIntExtra(SonoraControlActions.EXTRA_ALARM_FADE_SEC, 30)
        SonoraControlActions.sendToPlaybackService(context, SonoraControlActions.ACTION_ALARM_FIRE) {
            putExtra(SonoraControlActions.EXTRA_ALARM_PLAYLIST_ID, playlistId)
            putExtra(SonoraControlActions.EXTRA_ALARM_FADE_SEC, fadeSec)
        }
    }
}

/**
 * Play-policy compliant alarm scheduler using [AlarmManager.setAndAllowWhileIdle]
 * (does not require privileged SCHEDULE_EXACT_ALARM permissions).
 */
object SonoraAlarmScheduler {
    fun schedule(context: Context, alarm: AlarmEntity) {
        val mgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, alarm)
        if (!alarm.enabled) {
            mgr.cancel(pi)
            return
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } else {
            mgr.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    fun cancel(context: Context, alarmId: Long) {
        val mgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = SonoraControlActions.ACTION_ALARM_FIRE
            putExtra(SonoraControlActions.EXTRA_ALARM_ID, alarmId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        mgr.cancel(pi)
    }

    private fun buildPendingIntent(context: Context, alarm: AlarmEntity): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = SonoraControlActions.ACTION_ALARM_FIRE
            putExtra(SonoraControlActions.EXTRA_ALARM_ID, alarm.id)
            putExtra(SonoraControlActions.EXTRA_ALARM_PLAYLIST_ID, alarm.playlistId ?: -1L)
            putExtra(SonoraControlActions.EXTRA_ALARM_FADE_SEC, alarm.gradualFadeSec)
        }
        return PendingIntent.getBroadcast(
            context,
            alarm.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
