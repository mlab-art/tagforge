package com.tagforge.app.core.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.tagforge.app.core.contacts.PhoneNumberFormatter

/**
 * Formats sanitized phone input (`+79991234567`) live into `+7 999 123-45-67`
 * with exact bidirectional cursor mapping.
 */
class PhoneNumberVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val result = PhoneNumberFormatter.formatWithMapping(raw)
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safe = offset.coerceIn(0, result.originalToTransformed.lastIndex)
                return result.originalToTransformed[safe]
            }

            override fun transformedToOriginal(offset: Int): Int {
                val safe = offset.coerceIn(0, result.transformedToOriginal.lastIndex)
                return result.transformedToOriginal[safe]
            }
        }
        return TransformedText(AnnotatedString(result.formatted), mapping)
    }
}
