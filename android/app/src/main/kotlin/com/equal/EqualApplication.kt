package com.equal

import android.app.Application
import com.equal.core.Proven

/**
 * Sets the one policy switch of the app before anything else runs: which writes, resets and widened limits that no unit has proven yet are on ([Proven]).
 * The "perf" (Equal Private) and "debug" builds are review builds and run them, always labelled "not verified on hardware"; "release" and "beta" run only
 * what is proven.
 */
class EqualApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Local-only diagnostics (Amla pattern): a report is written to private storage on an unexpected exit;
        // nothing is sent, and the previous handler still ends the app normally.
        CrashLog.install(applicationContext)
        com.equal.audio.EqualAudioControl.init(applicationContext)
        com.equal.audio.EqualEffectSessionReceiver.register(applicationContext)
        Proven.channel = Proven.channelFor(BuildConfig.BUILD_TYPE)
    }
}
