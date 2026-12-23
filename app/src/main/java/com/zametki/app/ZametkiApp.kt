package com.zametki.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.zametki.app.data.AppDatabase
import com.zametki.app.data.MediaStorageManager
import com.zametki.app.data.NotesRepository
import com.zametki.app.data.UserPreferencesRepository

class ZametkiApp : Application(), ImageLoaderFactory {

    lateinit var database: AppDatabase
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    lateinit var mediaStorageManager: MediaStorageManager
        private set

    lateinit var notesRepository: NotesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        mediaStorageManager = MediaStorageManager(this)
        notesRepository = NotesRepository(
            dao = database.noteDao(),
            prefs = preferencesRepository,
            mediaStorage = mediaStorageManager
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .crossfade(150)
            .build()
    }
}
