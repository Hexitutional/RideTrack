package com.example.ridetrack.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ridetrack.data.bike.BikeRepository
import com.example.ridetrack.data.export.GpxExportRepository
import com.example.ridetrack.data.ride.RideRepository
import com.example.ridetrack.domain.export.GpxFormatter
import com.example.ridetrack.domain.model.Bike
import com.example.ridetrack.domain.model.RideSummary
import com.example.ridetrack.domain.model.TrackPoint
import com.example.ridetrack.ui.navigation.RIDE_DETAIL_ARG
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** Result of the last GPX export attempt, shown as a status line. */
enum class ExportResult { Success, Failure }

/** State of the ride detail screen. */
data class RideDetailUiState(
    val loading: Boolean = true,
    val ride: RideSummary? = null,
    val bike: Bike? = null,
    val points: List<TrackPoint> = emptyList(),
    val exportResult: ExportResult? = null,
    /** Set after the ride was deleted so the screen can navigate back. */
    val deleted: Boolean = false
)

/** Loads one ride with its points and exports it as GPX to a user-picked document URI. */
@HiltViewModel
class RideDetailViewModel @Inject constructor(
    private val rideRepository: RideRepository,
    private val bikeRepository: BikeRepository,
    private val gpxExportRepository: GpxExportRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val rideId: Long = checkNotNull(savedStateHandle[RIDE_DETAIL_ARG])

    private val _uiState = MutableStateFlow(RideDetailUiState())
    val uiState: StateFlow<RideDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val ride = rideRepository.getRideSummary(rideId)
            val bike = ride?.bikeId?.let { bikeRepository.getBike(it) }
            val points = rideRepository.getTrackPoints(rideId)
            _uiState.value = RideDetailUiState(
                loading = false,
                ride = ride,
                bike = bike,
                points = points
            )
        }
    }

    /** Filename suggested to the document picker, based on the ride's start time. */
    fun exportFileName(): String {
        val ride = _uiState.value.ride ?: return "ridetrack.gpx"
        val format = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US)
        return "ridetrack-${format.format(Date(ride.startedAtMillis))}.gpx"
    }

    /** Writes the ride as GPX to [uri], chosen by the user through the system picker. */
    fun exportTo(uri: android.net.Uri) {
        val ride = _uiState.value.ride ?: return
        val points = _uiState.value.points
        viewModelScope.launch {
            val gpx = GpxFormatter.format(ride, points)
            val written = gpxExportRepository.writeTo(uri, gpx)
            _uiState.update {
                it.copy(exportResult = if (written) ExportResult.Success else ExportResult.Failure)
            }
        }
    }

    /** Deletes the ride (and its points) after the user confirmed the dialog. */
    fun deleteRide() {
        viewModelScope.launch {
            rideRepository.deleteRide(rideId)
            _uiState.update { it.copy(deleted = true) }
        }
    }
}
