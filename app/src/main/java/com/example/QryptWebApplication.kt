package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.service.QuantumShieldService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class QryptWebApplication : Application() {

    private val _memoryTrimEvents = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val memoryTrimEvents: SharedFlow<Int> = _memoryTrimEvents.asSharedFlow()

    override fun onCreate() {
        super.onCreate()
        QuantumShieldService.ensureChannel(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            _memoryTrimEvents.tryEmit(level)
        }
    }
}
