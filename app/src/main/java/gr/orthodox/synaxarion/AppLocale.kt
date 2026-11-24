package gr.orthodox.synaxarion

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** The app UI is Greek only, whatever the device language (docs/DESIGN.md, decision 15). */
val APP_LOCALE: Locale = Locale.forLanguageTag("el")

/** Context whose resources and configuration use [APP_LOCALE]; Compose pickers read it too. */
fun Context.withAppLocale(): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(APP_LOCALE)
    return createConfigurationContext(config)
}
