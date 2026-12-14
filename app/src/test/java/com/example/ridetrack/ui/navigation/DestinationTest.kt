package com.example.ridetrack.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the bottom-navigation wiring: duplicate routes or a reshuffled start
 * destination would silently break tab selection.
 */
class DestinationTest {

    @Test
    fun routesAreUnique() {
        val routes = Destination.entries.map { it.route }
        assertEquals(routes.size, routes.toSet().size)
    }

    @Test
    fun mapIsTheStartDestination() {
        assertEquals(Destination.Map, Destination.entries.first())
    }

    @Test
    fun everyDestinationHasALabelAndAnIcon() {
        Destination.entries.forEach { destination ->
            assertTrue("${destination.name} has no label", destination.labelRes != 0)
            assertTrue("${destination.name} has no icon", destination.icon.name.isNotBlank())
        }
    }
}
