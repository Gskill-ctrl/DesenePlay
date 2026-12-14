package com.deseneplay.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.deseneplay.BuildConfig
import com.deseneplay.data.remote.HtmlBootstrapFetcher
import com.deseneplay.data.remote.MediaUrlFetcher
import com.deseneplay.data.remote.MediaUrlSource
import com.deseneplay.data.remote.NetTrafficLog
import com.deseneplay.data.remote.RobotsPolicy
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .apply { if (BuildConfig.DEBUG) eventListener(NetTrafficLog()) }
            .build()
    }

    @Provides
    @Singleton
    fun provideRobotsPolicy(client: OkHttpClient): RobotsPolicy = RobotsPolicy(client)

    @Provides
    @Singleton
    fun provideHtmlBootstrapFetcher(
        client: OkHttpClient,
        robotsPolicy: RobotsPolicy,
    ): HtmlBootstrapFetcher = HtmlBootstrapFetcher(client, robotsPolicy)

    @Provides
    @Singleton
    fun provideMediaUrlSource(fetcher: MediaUrlFetcher): MediaUrlSource = fetcher
}
