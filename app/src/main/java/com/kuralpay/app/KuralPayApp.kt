package com.kuralpay.app

import android.app.Application
import com.kuralpay.core.status.StatusNotifier
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point. Hosts the Hilt dependency graph.
 *
 * The process also starts when the system binds the notification listener (e.g. after
 * boot), so the status notification is started here, not in an Activity.
 */
@HiltAndroidApp
class KuralPayApp : Application() {

    @Inject lateinit var statusNotifier: StatusNotifier

    override fun onCreate() {
        super.onCreate() // Hilt injects here.
        statusNotifier.start()
    }
}
