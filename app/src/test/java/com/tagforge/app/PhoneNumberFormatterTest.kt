package com.tagforge.app

import com.tagforge.app.core.contacts.PhoneNumberFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberFormatterTest {

    @Test
    fun formatsRussianAndInternationalPhoneNumbersWithSpacesAndDashes() {
        assertEquals("+7 999 123-45-67", PhoneNumberFormatter.formatForDisplay("+79991234567"))
        assertEquals("+7 999 123-45-67", PhoneNumberFormatter.formatForDisplay("+7 (999) 123-45-67"))
        assertEquals("8 999 123-45-67", PhoneNumberFormatter.formatForDisplay("89991234567"))
        assertEquals("7 999 123-45-67", PhoneNumberFormatter.formatForDisplay("79991234567"))
        assertEquals("999 123-45-67", PhoneNumberFormatter.formatForDisplay("9991234567"))
        assertEquals("+375 29 123-45-67", PhoneNumberFormatter.formatForDisplay("+375291234567"))
        assertEquals("+1 202 555-0143", PhoneNumberFormatter.formatForDisplay("+12025550143"))
        assertEquals("+49 170 123-45-67", PhoneNumberFormatter.formatForDisplay("+491701234567"))
    }

    @Test
    fun producesValidMonotonicOffsetMappingsForPartialAndFullInputs() {
        val samples = listOf(
            "", "+", "+7", "+79", "+7999", "+7999123", "+79991234567",
            "+74951234567,", "+74951234567,1234", "89991234567", "+375291234567"
        )
        for (sample in samples) {
            val res = PhoneNumberFormatter.formatWithMapping(sample)
            assertEquals(sample.length + 1, res.originalToTransformed.size)
            assertEquals(res.formatted.length + 1, res.transformedToOriginal.size)
            assertEquals(0, res.originalToTransformed.first())
            assertEquals(res.formatted.length, res.originalToTransformed.last())
            assertEquals(0, res.transformedToOriginal.first())
            assertEquals(sample.length, res.transformedToOriginal.last())
            for (i in 1 until res.originalToTransformed.size) {
                assertTrue(res.originalToTransformed[i] >= res.originalToTransformed[i - 1])
            }
            for (i in 1 until res.transformedToOriginal.size) {
                assertTrue(res.transformedToOriginal[i] >= res.transformedToOriginal[i - 1])
            }
        }
    }

    @Test
    fun splitsCombinesAndFormatsOfficeExtensions() {
        val fromComma = PhoneNumberFormatter.splitMainAndExtension("+74951234567,1234")
        assertEquals("+74951234567", fromComma.mainNumber)
        assertEquals("1234", fromComma.extension)

        val fromRuText = PhoneNumberFormatter.splitMainAndExtension("+7 (495) 123-45-67 доб. 402")
        assertEquals("+74951234567", fromRuText.mainNumber)
        assertEquals("402", fromRuText.extension)

        val fromEnText = PhoneNumberFormatter.splitMainAndExtension("+1 202 555-0143 ext. 55")
        assertEquals("+12025550143", fromEnText.mainNumber)
        assertEquals("55", fromEnText.extension)

        val fromSemicolonExt = PhoneNumberFormatter.splitMainAndExtension("+74951234567;ext=777")
        assertEquals("+74951234567", fromSemicolonExt.mainNumber)
        assertEquals("777", fromSemicolonExt.extension)

        assertEquals("+74951234567,1234", PhoneNumberFormatter.combineMainAndExtension("+7 (495) 123-45-67", "1234"))
        assertEquals("+74951234567", PhoneNumberFormatter.combineMainAndExtension("+7 (495) 123-45-67", ""))
        assertEquals("+7 495 123-45-67 · доб. 1234", PhoneNumberFormatter.formatForDisplay("+74951234567,1234", "доб."))
        assertEquals("+1 202 555-0143 · ext. 55", PhoneNumberFormatter.formatForDisplay("+12025550143,55", "ext."))
    }
}
