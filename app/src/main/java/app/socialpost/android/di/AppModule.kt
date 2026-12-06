package app.socialpost.android.di

import android.content.Context
import androidx.room.Room
import app.socialpost.android.core.network.SupabaseClientProvider
import app.socialpost.android.data.local.SocialPostCacheDao
import app.socialpost.android.data.local.SocialPostCacheDatabase
import app.socialpost.android.data.local.UserPreferencesDataStore
import app.socialpost.android.data.repository.AuthRepositoryImpl
import app.socialpost.android.data.repository.DiscoveryAndSafetyRepositoryImpl
import app.socialpost.android.data.repository.PostRepositoryImpl
import app.socialpost.android.data.repository.ProfileRepositoryImpl
import app.socialpost.android.domain.repository.AuthRepository
import app.socialpost.android.domain.repository.DiscoveryAndSafetyRepository
import app.socialpost.android.domain.repository.PostRepository
import app.socialpost.android.domain.repository.ProfileRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideSupabaseClientProvider(): SupabaseClientProvider = SupabaseClientProvider()

    @Provides
    @Singleton
    fun provideUserPreferencesDataStore(@ApplicationContext context: Context): UserPreferencesDataStore =
        UserPreferencesDataStore(context)

    @Provides
    @Singleton
    fun provideCacheDatabase(@ApplicationContext context: Context): SocialPostCacheDatabase =
        Room.databaseBuilder(context, SocialPostCacheDatabase::class.java, "socialpost_cache.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideCacheDao(db: SocialPostCacheDatabase): SocialPostCacheDao = db.cacheDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindPostRepository(impl: PostRepositoryImpl): PostRepository

    @Binds
    @Singleton
    abstract fun bindDiscoveryAndSafetyRepository(impl: DiscoveryAndSafetyRepositoryImpl): DiscoveryAndSafetyRepository
}
