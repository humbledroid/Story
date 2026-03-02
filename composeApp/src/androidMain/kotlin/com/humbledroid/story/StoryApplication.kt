package com.humbledroid.story

import android.app.Application
import com.humbledroid.story.crypto.AndroidSecureKeyStorage
import com.humbledroid.story.crypto.SecureKeyStorage
import com.humbledroid.story.data.local.DatabaseDriverFactory
import com.humbledroid.story.di.sharedModule
import com.humbledroid.story.sync.SyncEngine
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.dsl.bind
import org.koin.dsl.module

class StoryApplication : Application() {

    private val syncEngine: SyncEngine by inject()

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@StoryApplication)
            modules(
                sharedModule(),
                module {
                    single { DatabaseDriverFactory(androidContext()) }
                    single { AndroidSecureKeyStorage(androidContext()) } bind SecureKeyStorage::class
                }
            )
        }
        syncEngine.start()
    }
}
