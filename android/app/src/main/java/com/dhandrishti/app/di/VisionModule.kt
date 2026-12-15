package com.dhandrishti.app.di

import com.dhandrishti.app.vision.MlKitTextOcr
import com.dhandrishti.app.vision.TextOcr
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class VisionModule {
    @Binds abstract fun textOcr(impl: MlKitTextOcr): TextOcr
}
