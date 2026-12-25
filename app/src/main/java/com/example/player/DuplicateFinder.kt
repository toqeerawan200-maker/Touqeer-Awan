package com.example.player

import androidx.compose.runtime.Immutable
import com.example.data.model.MediaItemData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class DuplicateGroup(
    val key: String,
    val label: String,
    val sizeBytes: Long,
    val items: List<MediaItemData>,
)

/**
 * Finds probable duplicate video/audio files off the main thread using size + normalized title/duration.
 */
object DuplicateFinder {

    suspend fun findDuplicates(allItems: List<MediaItemData>): List<DuplicateGroup> =
        withContext(Dispatchers.Default) {
            if (allItems.size < 2) return@withContext emptyList()
            val buckets = HashMap<String, MutableList<MediaItemData>>()
            for (item in allItems) {
                if (item.sizeBytes <= 0L) continue
                val normTitle = item.title.trim().lowercase()
                val durBucket = item.durationMs / 2000L
                val key = "${item.kind.name}|${item.sizeBytes}|$durBucket|$normTitle"
                buckets.getOrPut(key) { ArrayList(2) }.add(item)
            }
            buckets.entries
                .asSequence()
                .filter { it.value.size > 1 }
                .map { (key, list) ->
                    val first = list.first()
                    DuplicateGroup(
                        key = key,
                        label = first.title,
                        sizeBytes = first.sizeBytes,
                        items = list.toList(),
                    )
                }
                .sortedByDescending { it.sizeBytes * it.items.size }
                .toList()
        }
}
