package com.example.ridetrack.ui.permissions

import android.os.Build
import androidx.lifecycle.ViewModel
import com.example.ridetrack.data.permissions.PermissionsRepository
import com.example.ridetrack.domain.permissions.PermissionFlow
import com.example.ridetrack.domain.permissions.PermissionStep
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * State of the permission gate.
 *
 * [step] is `null` once nothing is left to ask for, which is the signal to show the app.
 */
data class PermissionsUiState(
    val step: PermissionStep? = null,
    val steps: List<PermissionStep> = emptyList(),
    val sdkInt: Int = Build.VERSION.SDK_INT
)

/**
 * Decides which permission to ask for next and keeps skips for the current process only.
 *
 * Skips are deliberately not persisted: tracking is the core function, so a rider who
 * declined should be asked again on the next launch rather than silently losing the
 * feature with no way back.
 */
@HiltViewModel
class PermissionsViewModel @Inject constructor(
    private val repository: PermissionsRepository
) : ViewModel() {

    private val skipped = mutableSetOf<PermissionStep>()

    private val _uiState = MutableStateFlow(PermissionsUiState())
    val uiState: StateFlow<PermissionsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    /** Re-reads the platform state. Safe to call on every resume. */
    fun refresh() {
        val sdkInt = Build.VERSION.SDK_INT
        _uiState.value = PermissionsUiState(
            step = PermissionFlow.nextStep(
                sdkInt = sdkInt,
                isGranted = repository::isGranted,
                skipped = skipped
            ),
            steps = PermissionFlow.stepsFor(sdkInt),
            sdkInt = sdkInt
        )
    }

    /** Moves past [step] for this session after the user chose "Not now". */
    fun skip(step: PermissionStep) {
        skipped += step
        refresh()
    }
}
