package ua.syt0r.kanji.di

import androidx.core.content.getSystemService
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.media3.exoplayer.ExoPlayer
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import ua.syt0r.kanji.core.AndroidThemeManager
import ua.syt0r.kanji.core.BuildConfig
import ua.syt0r.kanji.core.app_data.AppDataDatabaseProvider
import ua.syt0r.kanji.core.app_data.AndroidAppDataDatabaseProvider
import ua.syt0r.kanji.core.backup.AndroidBackupArchiveHandler
import ua.syt0r.kanji.core.backup.BackupArchiveHandler
import ua.syt0r.kanji.core.file.AndroidPlatformFileHandler
import ua.syt0r.kanji.core.file.PlatformFileHandler
import ua.syt0r.kanji.core.logger.LoggerConfiguration
import ua.syt0r.kanji.core.sync.AndroidSyncBackupFileProvider
import ua.syt0r.kanji.core.sync.SyncBackupFileProvider
import ua.syt0r.kanji.core.theme_manager.ThemeManager
import ua.syt0r.kanji.core.user_data.AndroidUserDataDatabasePlatformHandler
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import ua.syt0r.kanji.presentation.backupScreenComponents

actual val platformComponentsModule: Module = module {

    factory { LoggerConfiguration(isEnabled = BuildConfig.DEBUG) }

    factory { ExoPlayer.Builder(androidContext()).build() }

    factory<SyncBackupFileProvider> {
        AndroidSyncBackupFileProvider(
            context = androidContext()
        )
    }

    single<AppDataDatabaseProvider> {
        AndroidAppDataDatabaseProvider(
            context = androidContext()
        )
    }

    single<UserDataDatabaseContract.PlatformHandler> {
        AndroidUserDataDatabasePlatformHandler(
            context = androidContext(),
            migrationProvider = get()
        )
    }

    factory<PlatformFileHandler> {
        AndroidPlatformFileHandler(
            contentResolver = androidContext().contentResolver
        )
    }

    factory<BackupArchiveHandler> {
        AndroidBackupArchiveHandler(
            contentResolver = androidContext().contentResolver
        )
    }

    single<DataStore<*>> {
        PreferenceDataStoreFactory.create(
            migrations = DefaultUserPreferencesMigrationManager.DefaultMigrations,
            produceFile = { androidContext().preferencesDataStoreFile("preferences") }
        )
    }

    single<ThemeManager> {
        AndroidThemeManager(appPreferences = get())
    }

    backupScreenComponents()

}