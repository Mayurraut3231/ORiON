package raut.mayur.data.repository

import raut.mayur.data.db.datasource.LocalDataSource
import raut.mayur.data.extension.getFullDataFromDB
import raut.mayur.data.parser.parsePodcastContinueData
import raut.mayur.data.parser.parsePodcastData
import raut.mayur.data.parser.toListThumbnail
import raut.mayur.domain.data.entities.EpisodeEntity
import raut.mayur.domain.data.entities.PodcastWithEpisodes
import raut.mayur.domain.data.entities.PodcastsEntity
import raut.mayur.domain.data.model.podcast.PodcastBrowse
import raut.mayur.domain.data.model.searchResult.songs.Artist
import raut.mayur.domain.data.model.searchResult.songs.Thumbnail
import raut.mayur.domain.repository.PodcastRepository
import raut.mayur.domain.utils.Resource
import raut.mayur.kotlinytmusicscraper.YouTube
import raut.mayur.logger.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

internal class PodcastRepositoryImpl(
    private val localDataSource: LocalDataSource,
    private val youTube: YouTube,
) : PodcastRepository {
    override fun getPodcastData(podcastId: String): Flow<Resource<PodcastBrowse>> =
        flow {
            runCatching {
                youTube
                    .customQuery(browseId = podcastId)
                    .onSuccess { result ->
                        val listEpisode = arrayListOf<PodcastBrowse.EpisodeItem>()
                        val thumbnail =
                            result.background
                                ?.musicThumbnailRenderer
                                ?.thumbnail
                                ?.thumbnails
                                ?.toListThumbnail()
                        val title =
                            result.contents
                                ?.twoColumnBrowseResultsRenderer
                                ?.tabs
                                ?.firstOrNull()
                                ?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.firstOrNull()
                                ?.musicResponsiveHeaderRenderer
                                ?.title
                                ?.runs
                                ?.firstOrNull()
                                ?.text
                        val author =
                            result.contents
                                ?.twoColumnBrowseResultsRenderer
                                ?.tabs
                                ?.firstOrNull()
                                ?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.firstOrNull()
                                ?.musicResponsiveHeaderRenderer
                                ?.let {
                                    Artist(
                                        id =
                                            it.straplineTextOne
                                                ?.runs
                                                ?.firstOrNull()
                                                ?.navigationEndpoint
                                                ?.browseEndpoint
                                                ?.browseId,
                                        name =
                                            it.straplineTextOne
                                                ?.runs
                                                ?.firstOrNull()
                                                ?.text ?: "",
                                    )
                                }
                        val authorThumbnail =
                            result.contents
                                ?.twoColumnBrowseResultsRenderer
                                ?.tabs
                                ?.firstOrNull()
                                ?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.firstOrNull()
                                ?.musicResponsiveHeaderRenderer
                                ?.let {
                                    it.straplineThumbnail
                                        ?.musicThumbnailRenderer
                                        ?.thumbnail
                                        ?.thumbnails
                                        ?.lastOrNull()
                                        ?.url
                                }
                        val description =
                            result.contents
                                ?.twoColumnBrowseResultsRenderer
                                ?.tabs
                                ?.firstOrNull()
                                ?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.firstOrNull()
                                ?.musicResponsiveHeaderRenderer
                                ?.description
                                ?.musicDescriptionShelfRenderer
                                ?.description
                                ?.runs
                                ?.joinToString("") {
                                    it.text
                                }
                        val data =
                            result.contents
                                ?.twoColumnBrowseResultsRenderer
                                ?.secondaryContents
                                ?.sectionListRenderer
                                ?.contents
                                ?.firstOrNull()
                                ?.musicShelfRenderer
                                ?.contents
                        parsePodcastData(data, author).let {
                            listEpisode.addAll(it)
                        }
                        var continueParam =
                            result.contents
                                ?.twoColumnBrowseResultsRenderer
                                ?.secondaryContents
                                ?.sectionListRenderer
                                ?.contents
                                ?.firstOrNull()
                                ?.musicShelfRenderer
                                ?.continuations
                                ?.firstOrNull()
                                ?.nextContinuationData
                                ?.continuation
                        while (continueParam != null) {
                            youTube
                                .customQuery(continuation = continueParam, browseId = "")
                                .onSuccess { continueData ->
                                    parsePodcastContinueData(
                                        continueData.continuationContents?.musicShelfContinuation?.contents,
                                        author,
                                    ).let {
                                        listEpisode.addAll(it)
                                    }
                                    continueParam =
                                        continueData.continuationContents
                                            ?.musicShelfContinuation
                                            ?.continuations
                                            ?.firstOrNull()
                                            ?.nextContinuationData
                                            ?.continuation
                                }.onFailure {
                                    it.printStackTrace()
                                    continueParam = null
                                }
                        }
                        if (author != null) {
                            emit(
                                Resource.Success<PodcastBrowse>(
                                    PodcastBrowse(
                                        title = title ?: "",
                                        author = author,
                                        authorThumbnail = authorThumbnail,
                                        thumbnail = thumbnail ?: emptyList<Thumbnail>(),
                                        description = description,
                                        listEpisode = listEpisode,
                                    ),
                                ),
                            )
                        } else {
                            emit(Resource.Error<PodcastBrowse>("Error"))
                        }
                    }.onFailure { error ->
                        Logger.w("Podcast", "Error: ${error.message}")
                        emit(Resource.Error<PodcastBrowse>(error.message.toString()))
                    }
            }
        }

    override fun insertPodcast(podcastsEntity: PodcastsEntity) =
        flow {
            emit(localDataSource.insertPodcast(podcastsEntity))
        }.flowOn(Dispatchers.Default)

    override fun insertEpisodes(episodes: List<EpisodeEntity>) =
        flow {
            emit(localDataSource.insertEpisodes(episodes))
        }.flowOn(Dispatchers.Default)

    override fun getPodcastWithEpisodes(podcastId: String): Flow<PodcastWithEpisodes?> =
        flow {
            emit(localDataSource.getPodcastWithEpisodes(podcastId))
        }.flowOn(Dispatchers.Default)

    override fun getAllPodcasts(limit: Int): Flow<List<PodcastsEntity>> =
        flow {
            emit(localDataSource.getAllPodcasts(limit))
        }.flowOn(Dispatchers.Default)

    override fun getAllPodcastWithEpisodes(): Flow<List<PodcastWithEpisodes>> =
        flow {
            emit(
                getFullDataFromDB { limit, offset ->
                    localDataSource.getAllPodcastWithEpisodes(limit, offset)
                }
            )
        }.flowOn(Dispatchers.Default)

    override fun getPodcast(podcastId: String): Flow<PodcastsEntity?> =
        flow {
            emit(localDataSource.getPodcast(podcastId))
        }.flowOn(Dispatchers.Default)

    override fun getEpisode(videoId: String): Flow<EpisodeEntity?> =
        flow {
            emit(localDataSource.getEpisode(videoId))
        }.flowOn(Dispatchers.Default)

    override fun deletePodcast(podcastId: String) =
        flow {
            emit(localDataSource.deletePodcast(podcastId))
        }.flowOn(Dispatchers.Default)

    override fun favoritePodcast(
        podcastId: String,
        favorite: Boolean,
    ) = flow {
        emit(localDataSource.favoritePodcast(podcastId, favorite))
    }.flowOn(Dispatchers.Default)

    override fun getPodcastEpisodes(podcastId: String): Flow<List<EpisodeEntity>> =
        flow {
            emit(
                getFullDataFromDB { limit, offset ->
                    localDataSource.getPodcastEpisodes(podcastId, limit, offset)
                }
            )
        }.flowOn(Dispatchers.Default)

    override fun getFavoritePodcasts(): Flow<List<PodcastsEntity>> =
        flow {
            emit(
                getFullDataFromDB { limit, offset ->
                    localDataSource.getFavoritePodcasts(limit, offset)
                }
            )
        }.flowOn(Dispatchers.Default)

    override fun updatePodcastInLibraryNow(id: String) =
        flow {
            emit(localDataSource.updatePodcastInLibraryNow(id))
        }.flowOn(Dispatchers.Default)
}