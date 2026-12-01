@file:JvmName("EqualEngineJni")

package com.equal.player

/**
 * Thin JNI surface for the C++ Equal Engine, adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * Loading is guarded so a missing or incompatible library never crashes the
 * app: callers check [engineAvailable] before doing any DSP work. The symbol
 * names here must stay in sync with `cpp/equal_jni.cpp` — the file facade above
 * is what makes them `Java_com_equal_player_EqualEngineJni_native...`.
 */
private val libraryLoaded: Boolean = runCatching { System.loadLibrary("equal-engine") }.isSuccess

fun engineAvailable(): Boolean = libraryLoaded

external fun nativeCreate(): Long
external fun nativeRelease(handle: Long)
external fun nativeChannels(handle: Long): Int
external fun nativeGainReductionDb(handle: Long): Float
external fun nativeConfigure(handle: Long, sampleRate: Int, channels: Int)
external fun nativeSetBypass(handle: Long, bypass: Boolean)
external fun nativeSetRampMs(handle: Long, ms: Float)
external fun nativeSetEq(handle: Long, bandCount: Int, frequencies: FloatArray, gains: FloatArray, q: Float)
external fun nativeProcess16(handle: Long, data: ByteArray, frames: Int)
external fun nativeProcessFloat(handle: Long, data: FloatArray, frames: Int)
