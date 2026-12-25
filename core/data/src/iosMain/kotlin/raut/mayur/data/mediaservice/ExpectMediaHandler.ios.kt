package raut.mayur.data.mediaservice

import raut.mayur.domain.repository.AnalyticsRepository
import raut.mayur.domain.repository.DiscordRepository
import raut.mayur.domain.repository.EqualizerRepository
import raut.mayur.domain.repository.PlaybackPositionRepository

actual fun createMediaServiceHandler(
    dataStoreManager: raut.mayur.domain.manager.DataStoreManager,
    songRepository: raut.mayur.domain.repository.SongRepository,
    streamRepository: raut.mayur.domain.repository.StreamRepository,
    localPlaylistRepository: raut.mayur.domain.repository.LocalPlaylistRepository,
    analyticsRepository: AnalyticsRepository,
    discordRepository: DiscordRepository,
    playbackPositionRepository: PlaybackPositionRepository,
    equalizerRepository: EqualizerRepository,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
): raut.mayur.domain.mediaservice.handler.MediaPlayerHandler =
    SharedMediaPlayerHandler(
        dataStoreManager = dataStoreManager,
        songRepository = songRepository,
        streamRepository = streamRepository,
        localPlaylistRepository = localPlaylistRepository,
        analyticsRepository = analyticsRepository,
        discordRepository = discordRepository,
        playbackPositionRepository = playbackPositionRepository,
        equalizerRepository = equalizerRepository,
        coroutineScope = coroutineScope,
    )