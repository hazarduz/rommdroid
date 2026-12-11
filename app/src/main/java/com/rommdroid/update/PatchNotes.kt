package com.rommdroid.update

import android.content.Context

/** One version's patch notes, bundled from docs/release-notes. */
data class PatchNote(val version: String, val text: String)

object PatchNotes {
    /** Newest first. */
    fun load(context: Context): List<PatchNote> = runCatching {
        val dir = "patch-notes"
        context.assets.list(dir).orEmpty()
            .filter { it.startsWith("v") && it.endsWith(".md") }
            .map { name -> PatchNote(name.removePrefix("v").removeSuffix(".md"), context.assets.open("$dir/$name").bufferedReader().use { it.readText() }.trim()) }
            .sortedWith(compareByDescending<PatchNote> { versionKey(it.version) })
    }.getOrDefault(emptyList())

    /** "0.12.1" -> sortable number; unknown parts count as 0. */
    fun versionKey(v: String): Long = v.split('.', '-').take(3).map { it.toLongOrNull() ?: 0 }
        .let { p -> (p.getOrElse(0) { 0 } * 1_000_000) + (p.getOrElse(1) { 0 } * 1_000) + p.getOrElse(2) { 0 } }
}
