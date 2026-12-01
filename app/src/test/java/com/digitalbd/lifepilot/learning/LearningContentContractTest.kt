package com.digitalbd.lifepilot.learning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LearningContentContractTest {
    @Test fun requestDefaultsToSmallBanglaPage() {
        val request = ContentPageRequest()
        assertEquals(20, request.pageSize)
        assertEquals("bn", request.languageCode)
        assertNull(request.cursor)
    }

    @Test fun rejectsOversizedPage() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentPageRequest(pageSize = 101)
        }
    }

    @Test fun rejectsBlankCursor() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentPageRequest(cursor = "  ")
        }
    }

    @Test fun rejectsBlankLanguage() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentPageRequest(languageCode = " ")
        }
    }

    @Test fun rejectsNegativeVersion() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentPageRequest(updatedAfterVersion = -1)
        }
    }

    @Test fun pageWithoutMoreResultsHasNoCursor() {
        val page = ContentPage(items = emptyList<LearningCourse>(), nextCursor = null, contentVersion = 1, hasMore = false)
        assertEquals(false, page.hasMore)
    }

    @Test fun rejectsMoreResultsWithoutCursor() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentPage(items = emptyList<LearningCourse>(), nextCursor = null, contentVersion = 1, hasMore = true)
        }
    }

    @Test fun rejectsBlankNextCursor() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentPage(items = emptyList<LearningCourse>(), nextCursor = " ", contentVersion = 1, hasMore = true)
        }
    }

    @Test fun rejectsNegativeContentVersion() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentPage(items = emptyList<LearningCourse>(), nextCursor = null, contentVersion = -1, hasMore = false)
        }
    }
}
