package com.digitalbd.lifepilot.learning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CatalogueCursorTest {
    @Test fun roundTripsVersionAndDocumentId() {
        val cursor = CatalogueCursor(version = 12, documentId = "course:advanced:part-2")
        assertEquals(cursor, CatalogueCursor.decode(cursor.encode()))
    }

    @Test fun rejectsMissingVersionSeparator() {
        assertThrows(IllegalArgumentException::class.java) {
            CatalogueCursor.decode("course-id")
        }
    }

    @Test fun rejectsNonNumericVersion() {
        assertThrows(IllegalArgumentException::class.java) {
            CatalogueCursor.decode("abc:course-id")
        }
    }

    @Test fun rejectsNegativeVersion() {
        assertThrows(IllegalArgumentException::class.java) {
            CatalogueCursor.decode("-1:course-id")
        }
    }

    @Test fun rejectsEmptyDocumentId() {
        assertThrows(IllegalArgumentException::class.java) {
            CatalogueCursor.decode("12:")
        }
    }
}
