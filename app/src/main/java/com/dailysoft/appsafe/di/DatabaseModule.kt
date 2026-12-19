package com.dailysoft.appsafe.di

import android.content.Context
import androidx.room.Room
import com.dailysoft.appsafe.data.local.AppSafeDao
import com.dailysoft.appsafe.data.local.AppSafeDatabase
import com.dailysoft.appsafe.data.security.SecurePreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private const val DATABASE_NAME = "appsafe_vault.db"

    @Provides
    @Singleton
    fun provideAppSafeDatabase(
        @ApplicationContext context: Context,
        securePreferences: SecurePreferences
    ): AppSafeDatabase {
        try {
            System.loadLibrary("sqlcipher")
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        val dpContext = context.createDeviceProtectedStorageContext()
        val passphrase = securePreferences.getOrCreateDatabasePassphrase()
        val factory = SupportOpenHelperFactory(passphrase)

        return Room.databaseBuilder(
            dpContext,
            AppSafeDatabase::class.java,
            DATABASE_NAME
        )
            .openHelperFactory(factory)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideAppSafeDao(database: AppSafeDatabase): AppSafeDao {
        return database.appSafeDao()
    }
}