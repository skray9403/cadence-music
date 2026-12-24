package com.cadence.music.data

data class PlaylistFolder(
    val id: String,
    val name: String,
    val parentFolderId: String? = null,
    val playlistIds: List<String> = emptyList(),
)

/**
 * Pure-Kotlin nested playlist folder manager with cycle guard + 6-pin cap enforcement.
 */
object PlaylistFolderRules {
    const val MAX_LIBRARY_PINS: Int = 6

    fun canSetParent(
        folderId: String,
        candidateParentId: String?,
        allFolders: Map<String, PlaylistFolder>,
    ): Boolean {
        if (candidateParentId == null) return true
        if (candidateParentId == folderId) return false
        var cursor: String? = candidateParentId
        val visited = mutableSetOf(folderId)
        while (cursor != null) {
            if (!visited.add(cursor)) return false
            cursor = allFolders[cursor]?.parentFolderId
        }
        return true
    }

    fun enforcePinLimit(existingIds: List<String>, newPinId: String): List<String> {
        val deduped = existingIds.filterNot { it == newPinId }
        return (listOf(newPinId) + deduped).take(MAX_LIBRARY_PINS)
    }
}
