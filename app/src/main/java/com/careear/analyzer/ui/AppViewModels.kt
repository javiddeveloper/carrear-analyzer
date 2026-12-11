package com.careear.analyzer.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.careear.analyzer.CareearApp
import com.careear.analyzer.ui.alerts.AlertsViewModel
import com.careear.analyzer.ui.detail.JobDetailViewModel
import com.careear.analyzer.ui.profile.AccountsViewModel
import com.careear.analyzer.ui.resume.ResumeViewModel
import com.careear.analyzer.ui.search.SearchViewModel

/** Builds ViewModels from the app's [com.careear.analyzer.AppContainer]. */
object AppViewModels {
    val Factory = viewModelFactory {
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            SearchViewModel(c.jobRepository, c.accountStore, c.searchHistory, c.watchStore, c.openQuery, c::setWatched)
        }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            AlertsViewModel(c.watchStore, c.searchHistory, c::setWatched, c::setAlertInterval)
        }
        initializer { ResumeViewModel(this[APPLICATION_KEY] as CareearApp) }
        initializer {
            AccountsViewModel((this[APPLICATION_KEY] as CareearApp).container.accountStore)
        }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            JobDetailViewModel(createSavedStateHandle(), c.jobRepository, c.reviewRepository)
        }
    }
}
