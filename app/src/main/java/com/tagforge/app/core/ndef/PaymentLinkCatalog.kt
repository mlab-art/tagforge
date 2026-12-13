package com.tagforge.app.core.ndef

import com.tagforge.app.core.settings.AppLanguage

enum class PaymentProvider(
    val titleRu: String,
    val titleEn: String,
    val urlPrefix: String,
    val placeholder: String
) {
    SBP(
        titleRu = "СБП",
        titleEn = "SBP (NSPK)",
        urlPrefix = "https://qr.nspk.ru/",
        placeholder = "https://qr.nspk.ru/AD1000..."
    ),
    T_BANK(
        titleRu = "Т-Банк",
        titleEn = "T-Bank",
        urlPrefix = "https://www.tbank.ru/cf/",
        placeholder = "https://www.tbank.ru/cf/..."
    ),
    SBER(
        titleRu = "Сбер",
        titleEn = "Sber",
        urlPrefix = "https://www.sberbank.com/sms/pbpn?requisiteNumber=",
        placeholder = "https://www.sberbank.com/sms/pbpn?requisiteNumber=79991234567"
    ),
    NETMONET(
        titleRu = "Нетмонет",
        titleEn = "Netmonet",
        urlPrefix = "https://netmonet.co/tip/",
        placeholder = "https://netmonet.co/tip/123456"
    ),
    CLOUDTIPS(
        titleRu = "CloudTips",
        titleEn = "CloudTips",
        urlPrefix = "https://pay.cloudtips.ru/p/",
        placeholder = "https://pay.cloudtips.ru/p/..."
    ),
    YANDEX_TIPS(
        titleRu = "Чаевые",
        titleEn = "Tips",
        urlPrefix = "https://tips.yandex.ru/",
        placeholder = "https://tips.yandex.ru/..."
    ),
    YOOMONEY(
        titleRu = "ЮMoney",
        titleEn = "YooMoney",
        urlPrefix = "https://yoomoney.ru/to/",
        placeholder = "https://yoomoney.ru/to/410011234567890"
    ),
    PAYPAL(
        titleRu = "PayPal",
        titleEn = "PayPal",
        urlPrefix = "https://paypal.me/",
        placeholder = "https://paypal.me/username"
    ),
    REVOLUT(
        titleRu = "Revolut",
        titleEn = "Revolut",
        urlPrefix = "https://revolut.me/",
        placeholder = "https://revolut.me/username"
    ),
    TON(
        titleRu = "TON",
        titleEn = "TON",
        urlPrefix = "ton://transfer/",
        placeholder = "ton://transfer/EQ..."
    ),
    BITCOIN(
        titleRu = "Bitcoin",
        titleEn = "Bitcoin",
        urlPrefix = "bitcoin:",
        placeholder = "bitcoin:bc1q..."
    );

    fun localizedTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) titleEn else titleRu
}

data class DetectedPaymentLink(
    val provider: PaymentProvider,
    val url: String
) {
    /**
     * True when the URL contains an actual account/payment identifier beyond the bare template prefix.
     */
    val isComplete: Boolean
        get() {
            val clean = url.trim()
            if (clean.equals(provider.urlPrefix, ignoreCase = true)) return false
            return when (provider) {
                PaymentProvider.SBER -> if (clean.contains("requisiteNumber=", ignoreCase = true)) {
                    clean.substringAfter("requisiteNumber=", "").isNotBlank()
                } else {
                    clean.removePrefix("https://").removePrefix("http://").removePrefix("www.")
                        .substringAfter('/', "").trim('/').isNotBlank()
                }
                PaymentProvider.TON -> clean.lowercase().removePrefix("ton://transfer/").isNotBlank()
                PaymentProvider.BITCOIN -> clean.lowercase().removePrefix("bitcoin:").isNotBlank()
                else -> clean.removePrefix("https://").removePrefix("http://").removePrefix("www.")
                    .substringAfter('/', "").trim('/').isNotBlank()
            }
        }
}

/**
 * Payment & Tips URI catalog + parser for NFC tags (`RTD_URI`) and Touch Share (HCE).
 * Works on any iPhone or Android device without requiring TagForge on the payer's phone.
 */
object PaymentLinkCatalog {

    fun presetsForLanguage(lang: AppLanguage): List<PaymentProvider> =
        if (lang == AppLanguage.ENGLISH) {
            listOf(
                PaymentProvider.PAYPAL,
                PaymentProvider.REVOLUT,
                PaymentProvider.TON,
                PaymentProvider.BITCOIN,
                PaymentProvider.SBP
            )
        } else {
            listOf(
                PaymentProvider.SBP,
                PaymentProvider.T_BANK,
                PaymentProvider.SBER,
                PaymentProvider.NETMONET,
                PaymentProvider.CLOUDTIPS,
                PaymentProvider.YOOMONEY,
                PaymentProvider.TON
            )
        }

    fun isGostRequisitesQr(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("ST00012|", ignoreCase = true) ||
            trimmed.startsWith("ST00011|", ignoreCase = true)
    }

    /**
     * Parses a QR code payload intended for the URL / Payment writer.
     * Accepts web links (`https://`, `http://`) and payment/deep-link URIs (`ton://`, `bitcoin:`, etc.),
     * while rejecting Wi-Fi, vCard, MECARD, and non-clickable GOST bank requisites strings.
     */
    fun parseQrUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("WIFI:", ignoreCase = true) ||
            trimmed.startsWith("BEGIN:VCARD", ignoreCase = true) ||
            trimmed.startsWith("MECARD:", ignoreCase = true) ||
            isGostRequisitesQr(trimmed)
        ) {
            return null
        }

        val lower = trimmed.lowercase()
        val isSupportedUri = lower.startsWith("https://") ||
            lower.startsWith("http://") ||
            lower.startsWith("ton://") ||
            lower.startsWith("bitcoin:") ||
            lower.startsWith("tg://") ||
            lower.startsWith("whatsapp://") ||
            lower.startsWith("tel:") ||
            lower.startsWith("mailto:") ||
            Regex("^[a-z][a-z0-9+.-]{1,20}://\\S+$").matches(lower)

        return if (isSupportedUri) trimmed else null
    }

    /**
     * Detects whether [rawUrl] belongs to a recognized payment, bank transfer, or tipping provider.
     */
    fun detect(rawUrl: String): DetectedPaymentLink? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()

        val provider = when {
            lower.startsWith("ton://") -> PaymentProvider.TON
            lower.startsWith("bitcoin:") -> PaymentProvider.BITCOIN
            else -> {
                val hostAndPath = lower
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .removePrefix("www.")
                when {
                    hostAndPath.startsWith("qr.nspk.ru") ||
                        hostAndPath.startsWith("sub.nspk.ru") ||
                        hostAndPath.startsWith("sbp.nspk.ru") -> PaymentProvider.SBP

                    hostAndPath.startsWith("tbank.ru/cf") ||
                        hostAndPath.startsWith("tbank.ru/rm") ||
                        hostAndPath.startsWith("tinkoff.ru/cf") ||
                        hostAndPath.startsWith("tinkoff.ru/rm") -> PaymentProvider.T_BANK

                    hostAndPath.startsWith("sberbank.com/sms/pbpn") ||
                        hostAndPath.startsWith("sberbank.ru/sms/pbpn") ||
                        hostAndPath.startsWith("sberbank.ru/ru/person/dl") ||
                        hostAndPath.startsWith("platiqr.ru") -> PaymentProvider.SBER

                    hostAndPath.startsWith("netmonet.co") -> PaymentProvider.NETMONET

                    hostAndPath.startsWith("pay.cloudtips.ru") ||
                        hostAndPath.startsWith("cloudtips.ru") -> PaymentProvider.CLOUDTIPS

                    hostAndPath.startsWith("tips.yandex.ru") -> PaymentProvider.YANDEX_TIPS

                    hostAndPath.startsWith("yoomoney.ru/to") -> PaymentProvider.YOOMONEY

                    hostAndPath.startsWith("paypal.me") -> PaymentProvider.PAYPAL

                    hostAndPath.startsWith("revolut.me") -> PaymentProvider.REVOLUT

                    else -> null
                }
            }
        } ?: return null

        return DetectedPaymentLink(provider = provider, url = trimmed)
    }
}
