package com.kuralpay.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application entry point. Hosts the Hilt dependency graph.
 *
 * Later phases warm up the TTS engine and listener health tracking from here.
 */
@HiltAndroidApp
class KuralPayApp : Application()
