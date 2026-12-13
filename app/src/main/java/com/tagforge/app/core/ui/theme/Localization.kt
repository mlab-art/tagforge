package com.tagforge.app.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.tagforge.app.core.settings.AppLanguage

val LocalAppLanguage = compositionLocalOf { AppLanguage.RUSSIAN }

@Composable
fun tr(ru: String, en: String): String =
    if (LocalAppLanguage.current == AppLanguage.ENGLISH) en else ru

fun tr(lang: AppLanguage, ru: String, en: String): String =
    if (lang == AppLanguage.ENGLISH) en else ru
