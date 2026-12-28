package com.opennfc.core

/** Resolves string resources outside Composables (ViewModels) for i18n. */
fun interface StringResolver {
    fun get(resId: Int, vararg args: Any): String
}
