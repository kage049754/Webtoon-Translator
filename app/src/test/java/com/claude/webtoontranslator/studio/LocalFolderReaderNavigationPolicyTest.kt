package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalFolderReaderNavigationPolicyTest {
    @Test
    fun imageEntriesExcludeDirectoriesAndPreserveNaturalOrder() {
        val entries = LocalFolderEntryPolicy.sort(
            listOf(
                LocalFolderEntry("page10", "page10.jpg", "image/jpeg", 100L, false),
                LocalFolderEntry("chapter", "Chapter 2", "vnd.android.document/directory", null, true),
                LocalFolderEntry("page2", "page2.jpg", "image/jpeg", 20L, false)
            )
        )

        assertEquals(
            listOf("page2", "page10"),
            LocalFolderReaderNavigationPolicy.imageEntries(entries).map { it.documentId }
        )
    }

    @Test
    fun movesToPreviousAndNextEntriesWithoutSkipping() {
        assertEquals(0, LocalFolderReaderNavigationPolicy.targetIndex(1, 4, -1))
        assertEquals(2, LocalFolderReaderNavigationPolicy.targetIndex(1, 4, 1))
    }

    @Test
    fun doesNotWrapAtEitherEndOfTheFolder() {
        assertNull(LocalFolderReaderNavigationPolicy.targetIndex(0, 3, -1))
        assertNull(LocalFolderReaderNavigationPolicy.targetIndex(2, 3, 1))
    }

    @Test
    fun rejectsEmptyListsInvalidIndicesAndUnsupportedDirections() {
        assertNull(LocalFolderReaderNavigationPolicy.targetIndex(0, 0, 1))
        assertNull(LocalFolderReaderNavigationPolicy.targetIndex(-1, 3, 1))
        assertNull(LocalFolderReaderNavigationPolicy.targetIndex(3, 3, -1))
        assertNull(LocalFolderReaderNavigationPolicy.targetIndex(1, 3, 0))
        assertNull(LocalFolderReaderNavigationPolicy.targetIndex(1, 3, 2))
    }
}
