package com.careear.analyzer.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.careear.analyzer.data.analysis.AnalysisStore
import com.careear.analyzer.data.model.SavedAnalysis
import kotlinx.coroutines.flow.StateFlow

class AnalysesViewModel(private val store: AnalysisStore) : ViewModel() {
    val all: StateFlow<List<SavedAnalysis>> = store.all

    fun delete(a: SavedAnalysis) { viewModelScope.launch { store.remove(a.key) } }
}
