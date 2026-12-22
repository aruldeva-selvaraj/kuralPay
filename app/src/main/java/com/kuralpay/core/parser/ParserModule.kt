package com.kuralpay.core.parser

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ParserModule {

    @Provides
    @Singleton
    fun providePaymentParser(@ApplicationContext context: Context): PaymentParser =
        PaymentParser { RuleLoader.loadFromAssets(context) }
}
