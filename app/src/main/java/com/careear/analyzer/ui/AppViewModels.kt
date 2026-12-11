package com.careear.analyzer.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.careear.analyzer.CareearApp
import com.careear.analyzer.ui.alerts.AlertsViewModel
import com.careear.analyzer.ui.ai.AiSettingsViewModel
import com.careear.analyzer.ui.analysis.AnalysesViewModel
import com.careear.analyzer.ui.analysis.JobAnalysisViewModel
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
        initializer {
            val app = this[APPLICATION_KEY] as CareearApp
            val c = app.container
            ResumeViewModel(app, c.resumeStore, c.analysisRepository, c.aiSettings)
        }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            AiSettingsViewModel(c.aiSettings, c.aiClient)
        }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            com.careear.analyzer.ui.resume.ResumeReviewViewModel(c.resumeStore, c.analysisRepository, c.analysisStore, c.aiSettings)
        }
        initializer { AnalysesViewModel((this[APPLICATION_KEY] as CareearApp).container.analysisStore) }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            JobAnalysisViewModel(
                createSavedStateHandle(), c.jobRepository, c.reviewRepository,
                c.resumeStore, c.analysisRepository, c.analysisStore, c.aiSettings,
            )
        }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            com.careear.analyzer.ui.applications.ApplicationsViewModel(c.applications, c.accountStore)
        }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            AccountsViewModel(c.accountStore, onAccountsChanged = { c.syncAlerts() }, forgetApplications = { c.applicationStore.forget(it) })
        }
        initializer {
            val c = (this[APPLICATION_KEY] as CareearApp).container
            JobDetailViewModel(createSavedStateHandle(), c.jobRepository, c.reviewRepository, c.analysisStore)
        }
    }
}
