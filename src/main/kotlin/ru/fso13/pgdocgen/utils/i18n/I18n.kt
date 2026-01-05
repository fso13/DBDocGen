package ru.fso13.pgdocgen.utils.i18n

import com.intellij.openapi.util.NlsContexts
import java.util.*

/**
 * Internationalization utility
 */
object I18n {
    private val bundle: ResourceBundle by lazy {
        val locale = Locale.getDefault()
        try {
            ResourceBundle.getBundle("messages", locale)
        } catch (e: MissingResourceException) {
            ResourceBundle.getBundle("messages", Locale.ENGLISH)
        }
    }
    
    @NlsContexts.Label
    fun get(key: String): String {
        return try {
            bundle.getString(key)
        } catch (e: MissingResourceException) {
            key
        }
    }
    
    @NlsContexts.Label
    fun get(key: String, vararg args: Any): String {
        return try {
            String.format(bundle.getString(key), *args)
        } catch (e: MissingResourceException) {
            "$key ${args.joinToString()}"
        }
    }
}

