package com.opennfc.ui.nav

object Routes {
    const val SCAN = "scan"
    const val CARDS = "cards"
    const val HCE = "hce"
    const val SETTINGS = "settings"

    const val DETAIL = "detail/{cardId}"
    const val WRITE = "write/{cardId}"

    fun detail(cardId: Long) = "detail/$cardId"
    fun write(cardId: Long) = "write/$cardId"
}
