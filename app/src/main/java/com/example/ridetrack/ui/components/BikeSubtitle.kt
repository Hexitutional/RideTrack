package com.example.ridetrack.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.ridetrack.R
import com.example.ridetrack.domain.model.Bike

/** "599 cc · Tyres: Michelin Road 6" for whichever of the two fields is filled in. */
@Composable
fun buildBikeSubtitle(bike: Bike): String {
    val engineText = bike.engineCapacityCc?.let { stringResource(R.string.bike_engine_format, it) }
    val tyresText = bike.tyres.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.bike_tyres_format, it) }
    return listOfNotNull(engineText, tyresText).joinToString(" · ")
}
