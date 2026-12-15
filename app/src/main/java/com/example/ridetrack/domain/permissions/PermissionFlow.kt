package com.example.ridetrack.domain.permissions

/**
 * SDK-independent rules for the permission flow.
 *
 * Kept free of Android types so the ordering rules can be unit tested on the JVM; the
 * ViewModel supplies the platform version and the actual grant state.
 */
object PermissionFlow {

    /** Android 13, where posting a notification requires a runtime permission. */
    const val NOTIFICATIONS_SDK = 33

    /**
     * The steps that apply on the given platform version. Notifications do not exist
     * below Android 13, so asking there would be a no-op or a straight denial.
     */
    fun stepsFor(sdkInt: Int): List<PermissionStep> = buildList {
        add(PermissionStep.Location)
        if (sdkInt >= NOTIFICATIONS_SDK) add(PermissionStep.Notifications)
    }

    /**
     * The step the user should be asked about next, or `null` when the flow is finished.
     *
     * [skipped] holds steps the user declined for now; skipping a step must let them
     * reach the app instead of trapping them on the permission screen.
     */
    fun nextStep(
        sdkInt: Int,
        isGranted: (PermissionStep) -> Boolean,
        skipped: Set<PermissionStep> = emptySet()
    ): PermissionStep? = stepsFor(sdkInt).firstOrNull { step ->
        !isGranted(step) && step !in skipped
    }
}
