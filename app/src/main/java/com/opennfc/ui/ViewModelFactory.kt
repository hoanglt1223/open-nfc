package com.opennfc.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import com.opennfc.di.AppContainer

/** Builds a [ViewModelProvider.Factory] for one ViewModel from the [AppContainer]. */
inline fun <reified VM : ViewModel> containerFactory(
    container: AppContainer,
    crossinline create: (AppContainer) -> VM,
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create(container) }
}

/** Pulls the AppContainer out of CreationExtras' application, for nav-graph VMs. */
val CreationExtras.appContainer: AppContainer
    get() = (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as com.opennfc.OpenNfcApp).container
