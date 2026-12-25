package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TrackEntity
import java.io.File

/**
 * Foreground mediaPlayback service that integrates MSA PLAYER with Android's system media
 * controls: MediaSession, lock-screen & notification shade MediaStyle card, headset/Bluetooth
 * hardware buttons, and automatic pause when headphones/Bluetooth disconnect.
 */
class MusicPlaybackService : Service() {

  private lateinit var controller: PlaybackController
  private lateinit var notificationManager: NotificationManager
  private lateinit var mediaSession: MediaSession
  private val mainHandler = Handler(Looper.getMainLooper())

  private var isForeground = false
  private var noisyReceiverRegistered = false
  private var cachedArtPath: String? = null
  private var cachedArtBitmap: Bitmap? = null

  private val becomingNoisyReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
        controller.pause()
      }
    }
  }

  private val syncRunnable = Runnable { syncMediaSessionAndNotification() }

  override fun onCreate() {
    super.onCreate()
    controller = PlaybackController.get(this)
    notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    createNotificationChannel()
    setupMediaSession()
    registerNoisyReceiver()
    controller.onServiceSyncListener = {
      mainHandler.removeCallbacks(syncRunnable)
      mainHandler.post(syncRunnable)
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PLAY_PAUSE -> controller.togglePlayPause()
      ACTION_PLAY -> controller.play()
      ACTION_PAUSE -> controller.pause()
      ACTION_NEXT -> controller.playNext()
      ACTION_PREVIOUS -> controller.playPrevious()
      ACTION_STOP -> {
        controller.stopPlayback()
        stopForegroundSafely(removeNotification = true)
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_START -> {
        if (!isForeground) {
          val track = controller.currentTrack.value
          if (track != null) {
            val artwork = loadArtworkBitmap(track.artworkPath)
            startForegroundCompat(buildNotification(track, controller.audioState.value.isPlaying, artwork))
          } else {
            val fallback = buildFallbackNotification()
            startForegroundCompat(fallback)
            stopForegroundSafely(removeNotification = true)
            stopSelf()
            return START_NOT_STICKY
          }
        }
      }
    }
    syncMediaSessionAndNotification()
    return START_STICKY
  }

  private fun buildFallbackNotification(): Notification {
    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Notification.Builder(this, CHANNEL_ID)
    } else {
      @Suppress("DEPRECATION")
      Notification.Builder(this)
    }
    return builder
      .setSmallIcon(R.drawable.ic_stat_music)
      .setContentTitle(getString(R.string.app_name))
      .setContentText("تشغيل الموسيقى")
      .setOnlyAlertOnce(true)
      .setShowWhen(false)
      .build()
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    if (!controller.audioState.value.isPlaying) {
      stopForegroundSafely(removeNotification = true)
      stopSelf()
    }
    super.onTaskRemoved(rootIntent)
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    mainHandler.removeCallbacks(syncRunnable)
    controller.onServiceSyncListener = null
    unregisterNoisyReceiver()
    try {
      mediaSession.isActive = false
      mediaSession.release()
    } catch (_: Exception) {}
    cachedArtBitmap = null
    super.onDestroy()
  }

  private fun setupMediaSession() {
    mediaSession = MediaSession(this, "MSAPlayerSession").apply {
      setCallback(object : MediaSession.Callback() {
        override fun onPlay() {
          this@MusicPlaybackService.controller.play()
        }

        override fun onPause() {
          this@MusicPlaybackService.controller.pause()
        }

        override fun onSkipToNext() {
          this@MusicPlaybackService.controller.playNext()
        }

        override fun onSkipToPrevious() {
          this@MusicPlaybackService.controller.playPrevious()
        }

        override fun onSeekTo(pos: Long) {
          this@MusicPlaybackService.controller.seekTo(pos)
        }

        override fun onStop() {
          this@MusicPlaybackService.controller.stopPlayback()
          stopForegroundSafely(removeNotification = true)
          stopSelf()
        }
      })
      val openAppIntent = PendingIntent.getActivity(
        this@MusicPlaybackService,
        0,
        Intent(this@MusicPlaybackService, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
      setSessionActivity(openAppIntent)
      isActive = true
    }
  }

  private fun syncMediaSessionAndNotification() {
    val track = controller.currentTrack.value
    val audioState = controller.audioState.value
    val isPlaying = audioState.isPlaying

    if (track == null) {
      mediaSession.isActive = false
      stopForegroundSafely(removeNotification = true)
      return
    }

    mediaSession.isActive = true
    val artwork = loadArtworkBitmap(track.artworkPath)
    val durationMs = maxOf(audioState.durationMs, track.durationMs)

    val metadata = MediaMetadata.Builder()
      .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
      .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
      .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album)
      .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)
      .apply {
        if (artwork != null) {
          putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
        }
      }
      .build()
    mediaSession.setMetadata(metadata)

    val actions = PlaybackState.ACTION_PLAY or
      PlaybackState.ACTION_PAUSE or
      PlaybackState.ACTION_PLAY_PAUSE or
      PlaybackState.ACTION_SKIP_TO_NEXT or
      PlaybackState.ACTION_SKIP_TO_PREVIOUS or
      PlaybackState.ACTION_SEEK_TO or
      PlaybackState.ACTION_STOP

    val playbackState = PlaybackState.Builder()
      .setActions(actions)
      .setState(
        if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
        audioState.positionMs.coerceAtLeast(0L),
        if (isPlaying) 1.0f else 0.0f,
      )
      .build()
    mediaSession.setPlaybackState(playbackState)

    val notification = buildNotification(track, isPlaying, artwork)
    if (isPlaying) {
      if (!isForeground) {
        startForegroundCompat(notification)
      } else {
        try {
          notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (_: Exception) {}
      }
    } else {
      if (isForeground) {
        stopForegroundSafely(removeNotification = false)
      }
      try {
        notificationManager.notify(NOTIFICATION_ID, notification)
      } catch (_: Exception) {}
    }
  }

  private fun buildNotification(
    track: TrackEntity,
    isPlaying: Boolean,
    artwork: Bitmap?,
  ): Notification {
    val contentIntent = PendingIntent.getActivity(
      this,
      10,
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val prevAction = Notification.Action.Builder(
      android.R.drawable.ic_media_previous,
      getString(R.string.cd_previous),
      servicePendingIntent(ACTION_PREVIOUS, 11),
    ).build()

    val playPauseAction = Notification.Action.Builder(
      if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
      getString(if (isPlaying) R.string.cd_pause else R.string.cd_play),
      servicePendingIntent(ACTION_PLAY_PAUSE, 12),
    ).build()

    val nextAction = Notification.Action.Builder(
      android.R.drawable.ic_media_next,
      getString(R.string.cd_next),
      servicePendingIntent(ACTION_NEXT, 13),
    ).build()

    val deleteIntent = servicePendingIntent(ACTION_STOP, 14)

    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Notification.Builder(this, CHANNEL_ID)
    } else {
      @Suppress("DEPRECATION")
      Notification.Builder(this)
    }

    return builder
      .setSmallIcon(R.drawable.ic_stat_music)
      .setContentTitle(track.title)
      .setContentText(track.artist)
      .setSubText(getString(R.string.app_name))
      .setLargeIcon(artwork)
      .setContentIntent(contentIntent)
      .setDeleteIntent(deleteIntent)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setOnlyAlertOnce(true)
      .setShowWhen(false)
      .setOngoing(isPlaying)
      .addAction(prevAction)
      .addAction(playPauseAction)
      .addAction(nextAction)
      .setStyle(
        Notification.MediaStyle()
          .setMediaSession(mediaSession.sessionToken)
          .setShowActionsInCompactView(0, 1, 2)
      )
      .build()
  }

  private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
    val intent = Intent(this, MusicPlaybackService::class.java).apply {
      this.action = action
    }
    return PendingIntent.getService(
      this,
      requestCode,
      intent,
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private fun startForegroundCompat(notification: Notification) {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
          NOTIFICATION_ID,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
      } else {
        startForeground(NOTIFICATION_ID, notification)
      }
      isForeground = true
    } catch (_: Exception) {
      // Android 12+ may reject startForeground if triggered from restricted background state
      isForeground = false
    }
  }

  private fun stopForegroundSafely(removeNotification: Boolean) {
    if (isForeground) {
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          stopForeground(
            if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH
          )
        } else {
          @Suppress("DEPRECATION")
          stopForeground(removeNotification)
        }
      } catch (_: Exception) {}
      isForeground = false
    }
    if (removeNotification) {
      try {
        notificationManager.cancel(NOTIFICATION_ID)
      } catch (_: Exception) {}
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "تشغيل الموسيقى",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "عرض عناصر التحكم بالموسيقى في الإشعارات وشاشة القفل"
        setShowBadge(false)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      }
      notificationManager.createNotificationChannel(channel)
    }
  }

  private fun loadArtworkBitmap(artworkPath: String?): Bitmap? {
    if (artworkPath == cachedArtPath && cachedArtBitmap != null && !cachedArtBitmap!!.isRecycled) {
      return cachedArtBitmap
    }
    cachedArtPath = artworkPath
    cachedArtBitmap = try {
      if (!artworkPath.isNullOrBlank() && File(artworkPath).exists()) {
        decodeSampledFile(artworkPath, 512)
      } else {
        BitmapFactory.decodeResource(resources, R.drawable.img_default_album_art)
      }
    } catch (_: Exception) {
      null
    }
    return cachedArtBitmap
  }

  private fun decodeSampledFile(path: String, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(path, opts)
  }

  private fun registerNoisyReceiver() {
    if (noisyReceiverRegistered) return
    try {
      val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
      ContextCompat.registerReceiver(
        this,
        becomingNoisyReceiver,
        filter,
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
      noisyReceiverRegistered = true
    } catch (_: Exception) {}
  }

  private fun unregisterNoisyReceiver() {
    if (!noisyReceiverRegistered) return
    try {
      unregisterReceiver(becomingNoisyReceiver)
    } catch (_: Exception) {}
    noisyReceiverRegistered = false
  }

  companion object {
    const val CHANNEL_ID = "msa_playback_channel"
    const val NOTIFICATION_ID = 6600

    const val ACTION_START = "com.example.action.PLAYBACK_START"
    const val ACTION_PLAY_PAUSE = "com.example.action.PLAYBACK_PLAY_PAUSE"
    const val ACTION_PLAY = "com.example.action.PLAYBACK_PLAY"
    const val ACTION_PAUSE = "com.example.action.PLAYBACK_PAUSE"
    const val ACTION_NEXT = "com.example.action.PLAYBACK_NEXT"
    const val ACTION_PREVIOUS = "com.example.action.PLAYBACK_PREVIOUS"
    const val ACTION_STOP = "com.example.action.PLAYBACK_STOP"

    fun startForPlayback(context: Context) {
      val intent = Intent(context, MusicPlaybackService::class.java).apply {
        action = ACTION_START
      }
      try {
        ContextCompat.startForegroundService(context, intent)
      } catch (_: Exception) {
        try {
          context.startService(intent)
        } catch (_: Exception) {}
      }
    }
  }
}
