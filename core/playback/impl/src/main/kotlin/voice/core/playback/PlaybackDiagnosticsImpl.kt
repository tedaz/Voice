package voice.core.playback

import android.content.Context
import android.content.pm.ApplicationInfo
import android.media.MediaCodecList
import android.os.Build
import android.os.SystemClock
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.concurrent.ConcurrentLinkedDeque
import voice.core.playback.misc.VolumeGain

private const val ONE_MINUTE = 60_000L

/** The wake mode the player last asked for, mirrored for the developer menu. */
@SingleIn(AppScope::class)
@Inject
class WakeLockUsage {
  @Volatile var used: Boolean = false
}

@SingleIn(AppScope::class)
@Inject
class PositionWriteStats {

  private val writes = ConcurrentLinkedDeque<Long>()

  fun record(now: Long = SystemClock.elapsedRealtime()) {
    writes.addLast(now)
    trim(now)
  }

  fun lastMinute(now: Long = SystemClock.elapsedRealtime()): Int {
    trim(now)
    return writes.size
  }

  private fun trim(now: Long) {
    while (true) {
      val oldest = writes.peekFirst() ?: break
      if (now - oldest <= ONE_MINUTE) break
      writes.pollFirst()
    }
  }
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class PlaybackDiagnosticsImpl(
  private val wakeLockUsage: WakeLockUsage,
  private val positionWriteStats: PositionWriteStats,
  private val offloadFeatureFlag: Media3AudioOffloadFeatureFlag,
  private val volumeGain: VolumeGain,
  private val context: Context,
) : PlaybackDiagnostics {

  override fun snapshot(): PlaybackDiagnostics.Snapshot =
    PlaybackDiagnostics.Snapshot(
      wakeLock = wakeLockUsage.used,
      offloadRequested = offloadFeatureFlag.get(),
      hardwareAudioDecoders = hardwareAudioDecoders,
      volumeBoostDb = volumeGain.gain.value,
      debuggable = debuggable,
      positionWritesLastMinute = positionWriteStats.lastMinute(),
    )

  // Reading the codec table asks another process, so it runs once, and offload needs a decoder that
  // isn't software only, which is what Media3 asks the codec selector for.
  private val hardwareAudioDecoders: Int by lazy {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      -1
    } else {
      MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.count { codec ->
        !codec.isEncoder &&
          !codec.isSoftwareOnly &&
          codec.supportedTypes.any { it.startsWith("audio/") }
      }
    }
  }

  private val debuggable: Boolean by lazy {
    context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
  }
}
