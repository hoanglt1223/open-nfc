# Room / Kotlin serialization keep rules are handled by their own consumer rules.
# Keep the HCE service entry point referenced from the manifest.
-keep class com.opennfc.nfc.hce.OpenNfcHostApduService { *; }
