package com.example.ridetrack.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ridetrack.data.ride.RideRepository
import com.example.ridetrack.domain.model.RideSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Exposes the recorded rides, newest first, for the history list. */
@HiltViewModel
class HistoryViewModel @Inject constructor(
    rideRepository: RideRepository
) : ViewModel() {

    val rides: StateFlow<List<RideSummary>> = rideRepository.observeRides()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())
}
