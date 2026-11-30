package ru.nyxsed.thetome.core.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import ru.nyxsed.thetome.core.domain.models.ResourceIdSerializer

@HiltAndroidApp
class TheTomeApplication: Application() {
    override fun onCreate() {
        super.onCreate()
        ResourceIdSerializer.init(resources, packageName)
    }
}