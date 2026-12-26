package com.prabath.peakriff.core.data.network

import com.prabath.peakriff.core.common.ApplicationScope
import com.prabath.peakriff.core.datastore.EncryptedSessionStore
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.stream.CatalogProvider
import com.prabath.peakriff.core.stream.Ipv4FirstDns
import com.prabath.peakriff.core.stream.LrclibClient
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import com.prabath.peakriff.core.stream.RemoteCatalogProvider
import com.prabath.peakriff.core.stream.SessionHeaderProvider
import com.prabath.peakriff.core.stream.SponsorBlockClient
import com.prabath.peakriff.core.stream.StreamResolver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideSessionHeaderProvider(
        sessionStore: EncryptedSessionStore,
    ): SessionHeaderProvider = SessionHeaderProvider { origin ->
        sessionStore.computeAuthHeaders(origin)
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        preferencesRepository: UserPreferencesRepository,
        @ApplicationScope scope: CoroutineScope,
    ): OkHttpClient {
        val preferIpv4 = AtomicBoolean(true)
        scope.launch {
            preferencesRepository.preferences
                .map { it.preferIpv4Dns }
                .distinctUntilChanged()
                .collect { preferIpv4.set(it) }
        }
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
            .dns(Ipv4FirstDns { preferIpv4.get() })
            // Keep IP-pinned stream URLs on one address family instead of racing IPv4/IPv6 mid-track.
            .fastFallback(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideCatalogProvider(
        client: OkHttpClient,
        sessionHeaders: SessionHeaderProvider,
    ): CatalogProvider = RemoteCatalogProvider(client, sessionHeaders)

    @Provides
    @Singleton
    fun provideMultiClientStreamResolver(
        client: OkHttpClient,
        sessionHeaders: SessionHeaderProvider,
    ): MultiClientStreamResolver = MultiClientStreamResolver(client, sessionHeaders)

    @Provides
    @Singleton
    fun provideStreamResolver(impl: MultiClientStreamResolver): StreamResolver = impl

    @Provides
    @Singleton
    fun provideSponsorBlockClient(client: OkHttpClient): SponsorBlockClient = SponsorBlockClient(client)

    @Provides
    @Singleton
    fun provideLrclibClient(
        client: OkHttpClient,
        sessionHeaders: SessionHeaderProvider,
    ): LrclibClient = LrclibClient(client, sessionHeaders)
}
