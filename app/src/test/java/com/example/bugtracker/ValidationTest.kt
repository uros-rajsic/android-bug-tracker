package com.example.bugtracker

import org.junit.Assert.*
import org.junit.Test

class ValidationTest {
 @Test fun rejectsBlankAndOversizedInput() {
 assertNotNull(validationError("   ", ""))
 assertNotNull(validationError("a".repeat(121), ""))
 assertNotNull(validationError("Title", "a".repeat(4001)))
 assertNull(validationError("a".repeat(120), "a".repeat(4000)))
 }
}
