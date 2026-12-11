package com.careear.analyzer.ui.analysis

import androidx.lifecycle.ViewModel
import com.careear.analyzer.data.analysis.AnalysisStore
import com.careear.analyzer.data.model.SavedAnalysis
import kotlinx.coroutines.flow.StateFlow

class AnalysesViewModel(store: AnalysisStore) : ViewModel() {
    val all: StateFlow<List<SavedAnalysis>> = store.all
}
