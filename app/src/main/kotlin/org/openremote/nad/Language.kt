package org.openremote.nad

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** This context in the language chosen in the app; unchanged when the app follows the phone. */
fun Context.withAppLanguage(): Context {
    val lang = getSharedPreferences("p", Context.MODE_PRIVATE).getString("lang", "system") ?: "system"
    if (lang == "system") return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) })
}
