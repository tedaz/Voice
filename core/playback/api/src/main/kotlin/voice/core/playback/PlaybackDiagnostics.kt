package voice.core.playback

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.SingleIn

/** Playback facts that show why playback costs the battery it costs, for the developer menu. */
@SingleIn(AppScope::class)
interface PlaybackDiagnostics {

  fun snapshot(): Snapshot

  data class Snapshot(
    /** True when the player keeps a wake lock, which is the case for streaming servers only. */
    val wakeLock: Boolean,
    /** The offload preference the player was built with. */
    val offloadRequested: Boolean,
    /**
     * Audio decoders that run on a hardware codec, so that offload is possible at all. -1 when the
     * device is too old to report it.
     */
    val hardwareAudioDecoders: Int,
    /** A volume boost adds an audio effect, which ends offload. */
    val volumeBoostDb: Float,
    /** A debuggable build runs with fewer optimizations, which shows in a battery measurement. */
    val debuggable: Boolean,
    /** Position writes to the database in the last minute. */
    val positionWritesLastMinute: Int,
  )
}
