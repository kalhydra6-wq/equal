package com.equal.model

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One item in the local Gear Locker, ported from Amla (MIT, kalhydra6-wq; see THIRD_PARTY_NOTICES.md). Amla kept these
 * in Room; Equal keeps its whole library in JSON under filesDir, so the locker uses the same kind of storage instead
 * of adding a database dependency. No measurement data and no network.
 */
@Serializable
data class GearItem(
    val id: Long = 0,
    val name: String,
    val typeKey: String,
    val deviceId: String? = null,
    val deviceTypeName: String? = null,
    val photoPath: String? = null,
    val purchaseDateMillis: Long? = null,
    val notes: String = "",
    val linkedPreset: String = "FLAT",
    val createdAt: Long = System.currentTimeMillis(),
)

/** One user-made EQ change, kept locally for the optional "what Equal remembers" view. No audio or song titles. */
@Serializable
data class SoundEvent(
    val id: Long = 0,
    val timestamp: Long,
    val deviceType: String,
    val deviceId: String,
    val appPackage: String? = null,
    val hour: Int,
    val weekday: Int,
    val changeKind: String,
    val bandIndex: Int? = null,
    val effectName: String? = null,
    val oldValue: Float,
    val newValue: Float,
    val presetName: String? = null,
)

/** Pure counting helpers, ported from Amla's SoundEventSummary. */
object SoundEventSummary {
    fun countByDevice(events: List<SoundEvent>): Map<String, Int> = events.groupingBy { it.deviceType }.eachCount()
    fun countByApp(events: List<SoundEvent>): Map<String, Int> = events.mapNotNull { it.appPackage }.groupingBy { it }.eachCount()
    fun countByHour(events: List<SoundEvent>): Map<Int, Int> = events.groupingBy { it.hour }.eachCount()
}

/**
 * Local JSON storage for the gear locker and the sound-event log, with the same atomic-write rule as ProfileStore.
 * All reads and writes run on the process-owned IO dispatcher; callers hold only plain data.
 */
class ExtrasStore(private val filesDir: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val gearFile = File(filesDir, "gear.json")
    private val eventsFile = File(filesDir, "sound_events.json")
    private val photos = File(filesDir, "gear_photos")

    fun loadGear(): List<GearItem> = runCatching {
        if (!gearFile.isFile) emptyList() else json.decodeFromString<List<GearItem>>(gearFile.readText())
    }.getOrDefault(emptyList())

    fun saveGear(items: List<GearItem>) = atomic(gearFile, json.encodeToString(items))

    fun loadEvents(): List<SoundEvent> = runCatching {
        if (!eventsFile.isFile) emptyList() else json.decodeFromString<List<SoundEvent>>(eventsFile.readText())
    }.getOrDefault(emptyList())

    fun saveEvents(events: List<SoundEvent>) = atomic(eventsFile, json.encodeToString(events.take(200)))

    /** Copy a picked photo into private storage; the URI is never kept. */
    fun savePhoto(context: Context, uri: Uri, gearId: Long): String? = runCatching {
        if (!photos.isDirectory && !photos.mkdirs()) throw IOException("Cannot create photos directory")
        val file = File(photos, "gear_$gearId.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output -> input.copyTo(output) }
        }
        file.absolutePath.takeIf { file.length() > 0 }
    }.getOrNull()

    private fun atomic(file: File, text: String) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(tmp).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        if (file.exists() && !file.delete()) throw IOException("Cannot replace ${file.name}")
        if (!tmp.renameTo(file)) throw IOException("Cannot write ${file.name}")
    }
}
