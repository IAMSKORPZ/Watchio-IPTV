package com.iamskorpz.watchioiptv.core.player

sealed interface WatchioPlayerState {
    val metadata: WatchioPlayerMetadata

    data class Idle(override val metadata: WatchioPlayerMetadata = WatchioPlayerMetadata()) : WatchioPlayerState
    data class Connecting(override val metadata: WatchioPlayerMetadata) : WatchioPlayerState
    data class Buffering(override val metadata: WatchioPlayerMetadata) : WatchioPlayerState
    data class Playing(override val metadata: WatchioPlayerMetadata) : WatchioPlayerState
    data class Paused(override val metadata: WatchioPlayerMetadata) : WatchioPlayerState
    data class Ended(override val metadata: WatchioPlayerMetadata) : WatchioPlayerState
    data class Recovering(val message: String, override val metadata: WatchioPlayerMetadata) : WatchioPlayerState
    data class Failed(val message: String, override val metadata: WatchioPlayerMetadata) : WatchioPlayerState
    data class Released(override val metadata: WatchioPlayerMetadata = WatchioPlayerMetadata()) : WatchioPlayerState
}

// Only bridge a short gap between progress samples, never a seek or a new load.
internal fun WatchioPlayerState.Recovering.advancedSince(previous: WatchioPlayerState): Boolean {
    if (previous !is WatchioPlayerState.Playing && previous !is WatchioPlayerState.Recovering) return false
    val before = previous.metadata
    return before.sessionId == metadata.sessionId && before.loadGeneration == metadata.loadGeneration &&
        before.currentMedia == metadata.currentMedia &&
        (metadata.firstFrameRendered || (metadata.hasAudio && !metadata.hasVideo)) &&
        metadata.positionMs - before.positionMs in 1L..(1_000L * metadata.playbackSpeed).toLong()
}

fun WatchioPlayerState.isLoadingPlayback(): Boolean =
    this is WatchioPlayerState.Buffering || this is WatchioPlayerState.Connecting

fun WatchioPlayerState.isAudioOnlyPlayback(): Boolean =
    this is WatchioPlayerState.Playing && metadata.hasAudio && !metadata.hasVideo
