package com.m3notes.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteWhitespaceTest {
    @Test fun contentWhitespaceIsPreservedOnSave() {
        val original = "\n  fun x() {}\n\n"
        assertEquals(original, NoteDraft(content = original).fields()["content"])
    }
}
