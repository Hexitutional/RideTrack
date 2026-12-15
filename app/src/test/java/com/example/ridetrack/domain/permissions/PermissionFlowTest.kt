package com.example.ridetrack.domain.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Locks down the permission flow rules: location first, notifications only on Android 13+
 * and never background location (the location-typed foreground service handles screen-off
 * recording with while-in-use access).
 */
class PermissionFlowTest {

    private fun nextStep(
        sdkInt: Int,
        granted: Set<PermissionStep> = emptySet(),
        skipped: Set<PermissionStep> = emptySet()
    ) = PermissionFlow.nextStep(sdkInt, { it in granted }, skipped)

    @Test
    fun locationIsAlwaysTheFirstStep() {
        assertEquals(PermissionStep.Location, nextStep(sdkInt = 34))
        assertEquals(PermissionStep.Location, nextStep(sdkInt = 26))
        assertEquals(PermissionStep.Location, nextStep(sdkInt = 29))
    }

    @Test
    fun notificationsComeAfterLocation() {
        val granted = setOf(PermissionStep.Location)
        assertEquals(PermissionStep.Notifications, nextStep(sdkInt = 34, granted = granted))
    }

    @Test
    fun nothingIsLeftAfterLocationAndNotifications() {
        val granted = setOf(PermissionStep.Location, PermissionStep.Notifications)
        assertNull(nextStep(sdkInt = 34, granted = granted))
    }

    @Test
    fun nothingIsAskedWhenEverythingIsGranted() {
        val granted = PermissionStep.entries.toSet()
        assertNull(nextStep(sdkInt = 34, granted = granted))
    }

    @Test
    fun stepsAreLocationThenNotificationsOnModernAndroid() {
        assertEquals(
            listOf(PermissionStep.Location, PermissionStep.Notifications),
            PermissionFlow.stepsFor(sdkInt = 34)
        )
    }

    @Test
    fun notificationsAreNeverRequestedBelowAndroid13() {
        assertEquals(
            listOf(PermissionStep.Location),
            PermissionFlow.stepsFor(sdkInt = 32)
        )
    }

    @Test
    fun oldPlatformsFinishAfterLocation() {
        val granted = setOf(PermissionStep.Location)
        assertNull(nextStep(sdkInt = 26, granted = granted))
    }

    @Test
    fun skippingAStepMovesTheFlowOn() {
        val skipped = setOf(PermissionStep.Location)
        assertEquals(PermissionStep.Notifications, nextStep(sdkInt = 34, skipped = skipped))
    }

    @Test
    fun skippingEverythingStillReachesTheApp() {
        assertNull(
            nextStep(
                sdkInt = 34,
                skipped = PermissionStep.entries.toSet()
            )
        )
    }

    @Test
    fun grantedStepsAreNotAskedAgainEvenIfSkippedEarlier() {
        // A rider who skipped location and later granted it must not see the step again.
        val granted = setOf(PermissionStep.Location, PermissionStep.Notifications)
        val skipped = setOf(PermissionStep.Location)
        assertNull(nextStep(sdkInt = 34, granted = granted, skipped = skipped))
    }
}
