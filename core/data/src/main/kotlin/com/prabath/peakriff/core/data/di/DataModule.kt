package com.prabath.peakriff.core.data.di

import com.prabath.peakriff.core.data.repository.DefaultMusicRepository
import com.prabath.peakriff.core.data.repository.MusicRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindMusicRepository(impl: DefaultMusicRepository): MusicRepository
}
