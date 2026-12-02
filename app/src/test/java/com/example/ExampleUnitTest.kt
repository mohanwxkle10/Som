package com.example

import androidx.compose.ui.unit.LayoutDirection
import com.example.data.firebase.UserRepository
import com.example.i18n.AppLanguage
import com.example.i18n.stringsForLanguage
import com.example.model.MessageStatus
import com.example.model.PrivacyLevel
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `arabic uses rtl layout while english and somali use ltr`() {
        assertEquals(LayoutDirection.Rtl, AppLanguage.ARABIC.layoutDirection)
        assertEquals(LayoutDirection.Ltr, AppLanguage.ENGLISH.layoutDirection)
        assertEquals(LayoutDirection.Ltr, AppLanguage.SOMALI.layoutDirection)
    }

    @Test
    fun `all three languages provide complete distinct translations`() {
        val en = stringsForLanguage(AppLanguage.ENGLISH)
        val ar = stringsForLanguage(AppLanguage.ARABIC)
        val so = stringsForLanguage(AppLanguage.SOMALI)

        assertEquals("Chats", en.tabChats)
        assertEquals("الدردشات", ar.tabChats)
        assertEquals("Sheekooyin", so.tabChats)

        assertEquals("Settings", en.tabSettings)
        assertEquals("الإعدادات", ar.tabSettings)
        assertEquals("Dejinta", so.tabSettings)
    }

    @Test
    fun `username validation regex matches firestore rules`() {
        assertTrue(UserRepository.USERNAME_REGEX.matches("maxamed_dev"))
        assertTrue(UserRepository.USERNAME_REGEX.matches("som_123"))
        assertFalse(UserRepository.USERNAME_REGEX.matches("ab"))
        assertFalse(UserRepository.USERNAME_REGEX.matches("Maxamed"))
        assertFalse(UserRepository.USERNAME_REGEX.matches("bad-handle"))
        assertFalse(UserRepository.USERNAME_REGEX.matches("a".repeat(25)))
    }

    @Test
    fun `enum deserialization falls back safely on unknown values`() {
        assertEquals(PrivacyLevel.EVERYONE, PrivacyLevel.fromString("UNKNOWN_FUTURE_VALUE"))
        assertEquals(MessageStatus.SENT, MessageStatus.fromString(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("invalid"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("xx"))
    }
}
