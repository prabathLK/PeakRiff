package com.prabath.peakriff.core.player.di

import com.prabath.peakriff.core.player.Media3PlaybackController
import com.prabath.peakriff.core.player.PlaybackController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlayerModule {

    @Binds
    @Singleton
    abstract fun bindPlaybackController(impl: Media3PlaybackController): PlaybackController
}
