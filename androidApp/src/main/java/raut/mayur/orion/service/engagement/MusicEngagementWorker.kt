package raut.mayur.orion.service.engagement

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import raut.mayur.domain.data.entities.NotificationEntity
import raut.mayur.domain.extension.now
import raut.mayur.domain.repository.AnalyticsRepository
import raut.mayur.domain.repository.ArtistRepository
import raut.mayur.domain.repository.CommonRepository
import raut.mayur.domain.repository.SearchRepository
import raut.mayur.domain.repository.SongRepository
import raut.mayur.domain.utils.Resource
import raut.mayur.logger.Logger
import raut.mayur.orion.service.test.notification.NotificationHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * Intelligent Music Engagement Worker
 *
 * Automatically sends music discovery, trending mashup, and contextual
 * recommendations (like Spotify, YouTube Music, and Apple Music) periodically
 * even when the app is completely closed.
 */
class MusicEngagementWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params),
    KoinComponent {
    private val commonRepository: CommonRepository by inject()
    private val songRepository: SongRepository by inject()
    private val analyticsRepository: AnalyticsRepository by inject()
    private val artistRepository: ArtistRepository by inject()
    private val searchRepository: SearchRepository by inject()

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            try {
                val prefs = applicationContext.getSharedPreferences("orion_engagement_prefs", Context.MODE_PRIVATE)
                val lastNotificationTime = prefs.getLong(KEY_LAST_NOTIFICATION_TIME, 0L)
                val now = System.currentTimeMillis()

                // Spacing interval: minimum 4 hours between notifications so user isn't spammed
                if (now - lastNotificationTime < MIN_INTERVAL_MS) {
                    Logger.d(TAG, "Notification skipped: sent recently within 4 hours")
                    return@withContext Result.success()
                }

                val dateStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val dayOfWeek = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)

                val personalizedCandidates = mutableListOf<CandidateNotification>()
                val fallbackCandidates = mutableListOf<CandidateNotification>()

                val recentSongs = runCatching { songRepository.getAllSongs(limit = 50).firstOrNull().orEmpty() }.getOrDefault(emptyList())
                val likedSongs = runCatching { songRepository.getLikedSongs().firstOrNull().orEmpty() }.getOrDefault(emptyList())
                val mostPlayedSongs = runCatching { songRepository.getMostPlayedSongs().firstOrNull().orEmpty() }.getOrDefault(emptyList())
                val topPlayedTracks = runCatching { analyticsRepository.queryTopPlayedSongsLastXDays(14).firstOrNull().orEmpty() }.getOrDefault(emptyList())
                val topArtists = runCatching { analyticsRepository.queryTopArtistsLastXDays(14).firstOrNull().orEmpty() }.getOrDefault(emptyList())
                val searchHistory = runCatching { searchRepository.getSearchHistory().firstOrNull().orEmpty() }.getOrDefault(emptyList())

                val knownVideoIds = buildSet {
                    recentSongs.forEach { add(it.videoId) }
                    topPlayedTracks.forEach { add(it.videoId) }
                }

                // 1A. Fresh Song Discovery from Top Played Artist (last 14 days)
                runCatching {
                    val artistEntity =
                        topArtists
                            .take(5)
                            .shuffled(Random(now))
                            .firstNotNullOfOrNull { top ->
                                artistRepository.getArtistById(top.channelId).firstOrNull()
                            }
                    if (artistEntity != null) {
                        val res = searchRepository.getSearchDataSong(artistEntity.name).lastOrNull()
                        val songs = (res as? Resource.Success)?.data.orEmpty()
                        val pick =
                            songs.firstOrNull { !knownVideoIds.contains(it.videoId) }
                                ?: songs.firstOrNull()
                        if (pick != null) {
                            val artistNames = pick.artists?.mapNotNull { it.name }?.joinToString(", ").orEmpty().ifBlank { artistEntity.name }
                            personalizedCandidates.add(
                                CandidateNotification(
                                    id = "artist_rec_${pick.videoId}_$dateStr",
                                    title = "Because you listen to ${artistEntity.name}",
                                    message = "Try \"${pick.title ?: "New Track"}\" by $artistNames on ORiON.",
                                    url = "simpmusic://watch?v=${pick.videoId}",
                                    imageUrl = pick.thumbnails?.lastOrNull()?.url,
                                ),
                            )
                        }
                    }
                }

                // 1B. Fresh Song Discovery from Recent Search Activity
                runCatching {
                    val query = searchHistory.take(8).shuffled(Random(now)).firstOrNull()?.query
                    if (!query.isNullOrBlank()) {
                        val res = searchRepository.getSearchDataSong(query).lastOrNull()
                        val songs = (res as? Resource.Success)?.data.orEmpty()
                        val pick =
                            songs.firstOrNull { !knownVideoIds.contains(it.videoId) }
                                ?: songs.firstOrNull()
                        if (pick != null) {
                            val artistNames = pick.artists?.mapNotNull { it.name }?.joinToString(", ").orEmpty().ifBlank { "Artist" }
                            personalizedCandidates.add(
                                CandidateNotification(
                                    id = "search_rec_${pick.videoId}_$dateStr",
                                    title = "Based on your recent search",
                                    message = "Listen to \"${pick.title ?: query}\" by $artistNames on ORiON.",
                                    url = "simpmusic://watch?v=${pick.videoId}",
                                    imageUrl = pick.thumbnails?.lastOrNull()?.url,
                                ),
                            )
                        }
                    }
                }

                // 1C. Fresh Song Discovery from Top Played / Liked Songs
                runCatching {
                    val seedSong =
                        topPlayedTracks
                            .take(10)
                            .shuffled(Random(now))
                            .firstNotNullOfOrNull { songRepository.getSongById(it.videoId).firstOrNull() }
                            ?: likedSongs.shuffled(Random(now)).firstOrNull()
                            ?: mostPlayedSongs.shuffled(Random(now)).firstOrNull()
                    if (seedSong != null) {
                        val seedArtist = seedSong.artistName?.firstOrNull().orEmpty()
                        val searchQuery = if (seedArtist.isNotBlank()) "$seedArtist ${seedSong.title}" else seedSong.title
                        val res = searchRepository.getSearchDataSong(searchQuery).lastOrNull()
                        val songs = (res as? Resource.Success)?.data.orEmpty()
                        val pick =
                            songs.firstOrNull { it.videoId != seedSong.videoId && !knownVideoIds.contains(it.videoId) }
                                ?: songs.firstOrNull { it.videoId != seedSong.videoId }
                        if (pick != null) {
                            val artistNames = pick.artists?.mapNotNull { it.name }?.joinToString(", ").orEmpty().ifBlank { seedArtist.ifBlank { "Artist" } }
                            personalizedCandidates.add(
                                CandidateNotification(
                                    id = "song_rec_${pick.videoId}_$dateStr",
                                    title = "Because you loved \"${seedSong.title}\"",
                                    message = "You might like \"${pick.title ?: "New Track"}\" by $artistNames.",
                                    url = "simpmusic://watch?v=${pick.videoId}",
                                    imageUrl = pick.thumbnails?.lastOrNull()?.url,
                                ),
                            )
                        }
                    }
                }

                // 1D. Personalized Song Recall (Liked / Most Played / Library)
                val recallPool = (likedSongs + mostPlayedSongs + recentSongs).distinctBy { it.videoId }
                if (recallPool.isNotEmpty()) {
                    val pick = recallPool.random(Random(now))
                    val artist = pick.artistName?.joinToString(", ") ?: "Artist"
                    personalizedCandidates.add(
                        CandidateNotification(
                            id = "recall_${pick.videoId}_$dateStr",
                            title = "Back in Your Rotation",
                            message = "Continue listening to \"${pick.title}\" by $artist on ORiON.",
                            url = "simpmusic://watch?v=${pick.videoId}",
                            imageUrl = pick.thumbnails,
                        ),
                    )
                }

                // 2. Fallback: Trending Mashups & Viral Releases (used only when no personalized picks are available)
                fallbackCandidates.add(
                    CandidateNotification(
                        id = "mashup_trend_1_$dateStr",
                        title = "🔥 Trending Mashups on ORiON",
                        message = "Have you heard today's viral mashup release? Tap to vibe out!",
                        url = "simpmusic://search",
                    ),
                )
                fallbackCandidates.add(
                    CandidateNotification(
                        id = "mashup_trend_2_$dateStr",
                        title = "🎶 Fresh Mashups & Remixes",
                        message = "New mashups are heating up the charts. Explore what everyone is listening to!",
                        url = "simpmusic://search",
                    ),
                )
                fallbackCandidates.add(
                    CandidateNotification(
                        id = "mashup_trend_3_$dateStr",
                        title = "⚡ Must-Listen Beat Drops",
                        message = "Looking for fresh energy? Discover trending remixes and mashups now on ORiON.",
                        url = "simpmusic://search",
                    ),
                )

                // 3. Time-of-Day Contextual Recommendations
                when (hour) {
                    in 6..11 -> {
                        // Morning
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "morning_acoustic_$dateStr",
                                title = "☀️ Morning Acoustic & Chill",
                                message = "Start your day with refreshing melodies and gentle morning acoustic tracks.",
                                url = "simpmusic://home",
                            ),
                        )
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "morning_coffee_$dateStr",
                                title = "☕ Coffee & Smooth Beats",
                                message = "The perfect morning soundtrack is ready. Wake up with ORiON!",
                                url = "simpmusic://home",
                            ),
                        )
                    }
                    in 12..16 -> {
                        // Afternoon
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "afternoon_focus_$dateStr",
                                title = "⚡ Afternoon Focus & Flow",
                                message = "Power through your workday with upbeat lo-fi and deep focus playlists.",
                                url = "simpmusic://home",
                            ),
                        )
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "afternoon_energy_$dateStr",
                                title = "🎧 Midday Energy Boost",
                                message = "Need a rhythm reset? Tune in to high-energy hits and mixes on ORiON.",
                                url = "simpmusic://home",
                            ),
                        )
                    }
                    in 17..20 -> {
                        // Evening
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "evening_sunset_$dateStr",
                                title = "🌆 Sunset Vibes & Lounge",
                                message = "Wind down this evening with relaxing sunset rhythms and smooth vocals.",
                                url = "simpmusic://home",
                            ),
                        )
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "evening_unwind_$dateStr",
                                title = "✨ Unwind with ORiON",
                                message = "Take a break after a busy day. Your favorite evening soundtrack awaits.",
                                url = "simpmusic://home",
                            ),
                        )
                    }
                    else -> {
                        // Night
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "night_chill_$dateStr",
                                title = "🌙 Late Night Melodies",
                                message = "Relax and drift off with peaceful, ambient late-night tunes on ORiON.",
                                url = "simpmusic://home",
                            ),
                        )
                        fallbackCandidates.add(
                            CandidateNotification(
                                id = "night_calm_$dateStr",
                                title = "🌌 Midnight Soundscapes",
                                message = "Calm your mind with mellow beats and soothing nighttime melodies.",
                                url = "simpmusic://home",
                            ),
                        )
                    }
                }

                // 4. Weekend / Activity Vibes
                if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
                    fallbackCandidates.add(
                        CandidateNotification(
                            id = "weekend_party_$dateStr",
                            title = "🎉 Weekend Party Anthems",
                            message = "It's the weekend! Crank up the volume with hot club mixes and party chartbusters.",
                            url = "simpmusic://home",
                        ),
                    )
                } else {
                    fallbackCandidates.add(
                        CandidateNotification(
                            id = "workout_energy_$dateStr",
                            title = "💪 Workout Motivation Beats",
                            message = "Crush your workout today with heart-pumping gym beats and high BPM anthems!",
                            url = "simpmusic://home",
                        ),
                    )
                    fallbackCandidates.add(
                        CandidateNotification(
                            id = "romantic_hits_$dateStr",
                            title = "❤️ Feel-Good Romantic Hits",
                            message = "Fall in love with timeless melodies and soulful acoustic songs on ORiON.",
                            url = "simpmusic://home",
                        ),
                    )
                }

                // Prioritize personalized activity-based picks; fall back to time-of-day/trending only if none available
                personalizedCandidates.shuffle(Random(now))
                fallbackCandidates.shuffle(Random(now))
                val orderedCandidates = personalizedCandidates + fallbackCandidates
                var selected: CandidateNotification? = null
                for (cand in orderedCandidates) {
                    val dedupKey = "engagement:${cand.id}"
                    if (!commonRepository.isNotificationExists(dedupKey)) {
                        selected = cand
                        break
                    }
                }

                if (selected != null) {
                    val dedupKey = "engagement:${selected.id}"
                    NotificationHandler.createMusicNotification(
                        applicationContext,
                        title = selected.title,
                        text = selected.message,
                        url = selected.url,
                        imageUrl = selected.imageUrl,
                    )

                    commonRepository.insertNotification(
                        NotificationEntity(
                            channelId = "orion_music_discovery",
                            name = selected.title,
                            description = selected.message,
                            link = dedupKey,
                            type = NotificationEntity.TYPE_BLOG,
                            time = now(),
                        ),
                    )

                    prefs.edit().putLong(KEY_LAST_NOTIFICATION_TIME, now).apply()
                    Logger.d(TAG, "Music recommendation notification pushed: ${selected.title}")
                }

                Result.success()
            } catch (e: Exception) {
                Logger.e(TAG, "Error running music engagement worker: ${e.message}")
                Result.retry()
            }
        }

    private data class CandidateNotification(
        val id: String,
        val title: String,
        val message: String,
        val url: String,
        val imageUrl: String? = null,
    )

    companion object {
        private const val TAG = "MusicEngagementWorker"
        private const val KEY_LAST_NOTIFICATION_TIME = "last_notification_time"
        private const val MIN_INTERVAL_MS = 4 * 60 * 60 * 1000L // 4 hours
    }
}
