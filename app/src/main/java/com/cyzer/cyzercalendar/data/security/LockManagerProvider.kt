package com.cyzer.cyzercalendar.data.security

import android.content.Context

object LockManagerProvider {
    @Volatile private var instance: LockManager? = null

    fun get(context: Context): LockManager =
        instance ?: synchronized(this) {
            instance ?: LockManager(context.applicationContext).also { instance = it }
        }
}
