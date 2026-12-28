package com.opennfc.model

/** A record the user wants to write to a tag. Mirrors the common NFC Tools set. */
sealed interface NdefRecordSpec {
    data class Url(val uri: String) : NdefRecordSpec
    data class Text(val text: String, val language: String = "en") : NdefRecordSpec
    data class Tel(val number: String) : NdefRecordSpec
    data class Email(val address: String, val subject: String = "", val body: String = "") : NdefRecordSpec
    data class Sms(val number: String, val message: String = "") : NdefRecordSpec
    data class Wifi(val ssid: String, val password: String, val auth: WifiAuth = WifiAuth.WPA2) : NdefRecordSpec
    data class Contact(val name: String, val phone: String = "", val email: String = "") : NdefRecordSpec
    data class App(val packageName: String) : NdefRecordSpec

    enum class WifiAuth(val wsc: Int, val enc: Int) {
        OPEN(0x0001, 0x0001),
        WPA2(0x0020, 0x0008),
        WPA(0x0002, 0x0004),
    }
}
