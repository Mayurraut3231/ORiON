package raut.mayur.data.di.loader

import raut.mayur.common.Config.SERVICE_SCOPE
import raut.mayur.data.player.AvPlayerAdapter
import raut.mayur.data.player.IosAudioCache
import raut.mayur.domain.manager.DataStoreManager
import kotlinx.coroutines.flow.first
import raut.mayur.data.player.IosDownloads
import raut.mayur.domain.mediaservice.handler.DownloadHandler
import raut.mayur.domain.mediaservice.player.MediaPlayerInterface
import raut.mayur.domain.repository.CacheRepository
import raut.mayur.data.librarysync.LibrarySyncPhoneRepositoryImpl
import raut.mayur.data.librarysync.SyncApplier
import raut.mayur.data.librarysync.SyncEngine
import raut.mayur.data.librarysync.SyncedSettings
import raut.mayur.data.loginsync.LoginSyncSenderRepositoryImpl
import raut.mayur.data.loginsync.LoginSyncStore
import raut.mayur.domain.repository.LibrarySyncPhoneRepository
import raut.mayur.domain.repository.LibrarySyncRepository
import raut.mayur.domain.repository.LoginSyncSenderRepository
import org.simpmusic.loginsync.LoginSyncClient
import org.simpmusic.loginsync.PairedSyncClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.context.loadKoinModules
import org.koin.core.qualifier.named
import org.koin.dsl.module

actual fun loadMediaService() {
    loadKoinModules(module {
        single<CoroutineScope>(named(SERVICE_SCOPE)) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        }
        single { IosAudioCache { get<DataStoreManager>().maxSongCacheSize.first().toLong() } }
        single { AvPlayerAdapter(get(), get(), get()) }
        single<MediaPlayerInterface> { get<AvPlayerAdapter>() }
        single { IosDownloads(get(), get(), get(), get()) }
        single<DownloadHandler> { get<IosDownloads>() }
        single<CacheRepository> { get<IosDownloads>() }
    })
}

actual fun loadLoginSyncModule() {
    loadKoinModules(
        module {
            // The iPhone sends sign-ins to the Desktop and drives library sync rounds, as Android does.
            single { LoginSyncStore(get(), get(), get()) }
            single<LoginSyncSenderRepository> { LoginSyncSenderRepositoryImpl(get(), LoginSyncClient()) }
            single { SyncedSettings(get(), get()) }
            single { SyncEngine(get(), get(), SyncApplier(get(), get()), get()) }
            single<LibrarySyncPhoneRepository> {
                LibrarySyncPhoneRepositoryImpl(get(), get(), get(), get(), get(), get(), PairedSyncClient())
            }
            single<LibrarySyncRepository> { get<LibrarySyncPhoneRepository>() }
        },
    )
}
