package com.kuralpay.data.db

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): KuralDatabase =
        Room.databaseBuilder(context, KuralDatabase::class.java, KuralDatabase.NAME)
            .addMigrations(*KuralMigrations.ALL)
            .build()

    @Provides
    fun provideRawSampleDao(db: KuralDatabase): RawSampleDao = db.rawSampleDao()

    @Provides
    fun providePaymentDao(db: KuralDatabase): PaymentDao = db.paymentDao()

    @Provides
    fun provideVpaNameDao(db: KuralDatabase): VpaNameDao = db.vpaNameDao()
}
