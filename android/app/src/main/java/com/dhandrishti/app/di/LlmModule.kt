package com.dhandrishti.app.di

import com.dhandrishti.app.llm.LlmClient
import com.dhandrishti.app.llm.LiteRtLmClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LlmModule {
    @Provides @Singleton
    fun llmClient(impl: LiteRtLmClient): LlmClient = impl // reports UNAVAILABLE without the model file
}
