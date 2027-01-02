package com.claude.webtoontranslator.studio

import java.util.Locale

internal data class LocalFolderEntry(
    val documentId: String,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val isDirectory: Boolean
)

internal data class LocalFolderLocation(
    val documentId: String,
    val displayName: String
)

internal data class LocalFolderListing(
    val entries: List<LocalFolderEntry>,
    val isTruncated: Boolean
)

/** Pure filtering and natural ordering for session-only SAF folder entries. */
internal object LocalFolderEntryPolicy {
    private val supportedExtensions = setOf("jpg", "jpeg", "png", "webp")
    private val supportedMimeTypes = setOf("image/jpeg", "image/png", "image/webp")

    fun isSupportedImage(displayName: String, mimeType: String?): Boolean {
        val extension = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        return extension in supportedExtensions || normalizedMime in supportedMimeTypes
    }

    fun include(displayName: String, mimeType: String?, isDirectory: Boolean): Boolean =
        isDirectory || isSupportedImage(displayName, mimeType)

    fun sort(entries: List<LocalFolderEntry>): List<LocalFolderEntry> =
        entries.sortedWith { left, right ->
            if (left.isDirectory != right.isDirectory) {
                if (left.isDirectory) -1 else 1
            } else {
                compareNatural(left.displayName, right.displayName)
            }
        }

    internal fun compareNatural(left: String, right: String): Int {
        var leftIndex = 0
        var rightIndex = 0
        while (leftIndex < left.length && rightIndex < right.length) {
            val leftChar = left[leftIndex]
            val rightChar = right[rightIndex]
            if (leftChar.isDigit() && rightChar.isDigit()) {
                val leftStart = leftIndex
                val rightStart = rightIndex
                while (leftIndex < left.length && left[leftIndex].isDigit()) leftIndex++
                while (rightIndex < right.length && right[rightIndex].isDigit()) rightIndex++

                var leftSignificant = leftStart
                var rightSignificant = rightStart
                while (leftSignificant < leftIndex - 1 && left[leftSignificant] == '0') leftSignificant++
                while (rightSignificant < rightIndex - 1 && right[rightSignificant] == '0') rightSignificant++

                val leftDigits = leftIndex - leftSignificant
                val rightDigits = rightIndex - rightSignificant
                if (leftDigits != rightDigits) return leftDigits.compareTo(rightDigits)
                for (offset in 0 until leftDigits) {
                    val difference = left[leftSignificant + offset].compareTo(right[rightSignificant + offset])
                    if (difference != 0) return difference
                }
                val leftRunLength = leftIndex - leftStart
                val rightRunLength = rightIndex - rightStart
                if (leftRunLength != rightRunLength) return leftRunLength.compareTo(rightRunLength)
            } else {
                val difference = leftChar.lowercaseChar().compareTo(rightChar.lowercaseChar())
                if (difference != 0) return difference
                leftIndex++
                rightIndex++
            }
        }
        return (left.length - leftIndex).compareTo(right.length - rightIndex)
    }
}

/** Bounded Previous/Next navigation for the active SAF folder image list. */
internal object LocalFolderReaderNavigationPolicy {
    /** Folders remain navigable but do not consume a page number. */
    fun imageEntries(entries: List<LocalFolderEntry>): List<LocalFolderEntry> =
        entries.filterNot { it.isDirectory }

    /** Returns an adjacent page without wrapping or accepting an invalid direction. */
    fun targetIndex(currentIndex: Int, pageCount: Int, direction: Int): Int? {
        if (pageCount <= 0 || currentIndex !in 0 until pageCount) return null
        if (direction != -1 && direction != 1) return null
        val target = currentIndex + direction
        return target.takeIf { it in 0 until pageCount }
    }
}
