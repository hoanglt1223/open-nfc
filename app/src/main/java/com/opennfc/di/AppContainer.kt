package com.opennfc.di

import android.content.Context
import com.opennfc.core.AppDispatchers
import com.opennfc.core.StringResolver
import com.opennfc.data.AppDatabase
import com.opennfc.data.ApkInstaller
import com.opennfc.data.AppLock
import com.opennfc.data.CardRepository
import com.opennfc.data.CardRepositoryImpl
import com.opennfc.nfc.CustomKeyStore
import com.opennfc.nfc.NfcCoordinator
import com.opennfc.nfc.hce.HcePayloadStore

/** Manual dependency wiring, held by the Application. Keeps the app Hilt-free. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val dispatchers = AppDispatchers()
    val strings = StringResolver { resId, args -> appContext.getString(resId, *args) }

    private val database by lazy { AppDatabase.get(appContext) }
    val cardRepository: CardRepository by lazy { CardRepositoryImpl(database.cardDao(), dispatchers) }
    val hcePayloadStore by lazy { HcePayloadStore(appContext) }
    val customKeyStore by lazy { CustomKeyStore(appContext) }
    val apkInstaller by lazy { ApkInstaller(appContext) }
    val appLock by lazy { AppLock(appContext) }
    val nfcCoordinator by lazy { NfcCoordinator(cardRepository, customKeyStore, dispatchers) }
}
