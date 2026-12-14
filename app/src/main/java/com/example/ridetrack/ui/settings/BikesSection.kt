package com.example.ridetrack.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.ridetrack.R
import com.example.ridetrack.domain.model.Bike
import com.example.ridetrack.ui.components.buildBikeSubtitle

/**
 * Bike profile management shown in Settings: list with edit/delete plus an add button.
 * Model is required; tyres and engine capacity may be left blank.
 */
@Composable
fun BikesSection(
    bikes: List<Bike>,
    onSave: (id: Long?, model: String, tyres: String, engineCapacityCc: Int?) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingBike by remember { mutableStateOf<Bike?>(null) }
    var deletingBike by remember { mutableStateOf<Bike?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_bikes_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = stringResource(R.string.settings_bikes_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (bikes.isEmpty()) {
            Text(
                text = stringResource(R.string.settings_bikes_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            bikes.forEach { bike ->
                BikeRow(
                    bike = bike,
                    onEdit = {
                        editingBike = bike
                        showEditor = true
                    },
                    onDelete = { deletingBike = bike }
                )
            }
        }
        Button(
            onClick = {
                editingBike = null
                showEditor = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.settings_bikes_add))
        }
    }

    if (showEditor) {
        BikeEditorDialog(
            bike = editingBike,
            onDismiss = { showEditor = false },
            onSave = { model, tyres, engineCapacityCc ->
                onSave(editingBike?.id, model, tyres, engineCapacityCc)
                showEditor = false
            }
        )
    }

    deletingBike?.let { bike ->
        AlertDialog(
            onDismissRequest = { deletingBike = null },
            title = { Text(stringResource(R.string.bike_delete_title)) },
            text = { Text(stringResource(R.string.bike_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(bike.id)
                        deletingBike = null
                    }
                ) {
                    Text(stringResource(R.string.bike_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBike = null }) {
                    Text(stringResource(R.string.bike_cancel))
                }
            }
        )
    }
}

@Composable
private fun BikeRow(
    bike: Bike,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitle = buildBikeSubtitle(bike)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp)
            ) {
                Text(text = bike.model, style = MaterialTheme.typography.titleMedium)
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.bike_edit)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.bike_delete)
                )
            }
        }
    }
}

@Composable
private fun BikeEditorDialog(
    bike: Bike?,
    onDismiss: () -> Unit,
    onSave: (model: String, tyres: String, engineCapacityCc: Int?) -> Unit
) {
    var model by remember(bike) { mutableStateOf(bike?.model ?: "") }
    var tyres by remember(bike) { mutableStateOf(bike?.tyres ?: "") }
    var engineText by remember(bike) { mutableStateOf(bike?.engineCapacityCc?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (bike == null) R.string.bike_editor_title_add
                    else R.string.bike_editor_title_edit
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text(stringResource(R.string.bike_field_model)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tyres,
                    onValueChange = { tyres = it },
                    label = { Text(stringResource(R.string.bike_field_tyres)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = engineText,
                    onValueChange = { input ->
                        engineText = input.filter { it.isDigit() }.take(5)
                    },
                    label = { Text(stringResource(R.string.bike_field_engine)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(model, tyres, engineText.toIntOrNull())
                },
                enabled = model.isNotBlank()
            ) {
                Text(stringResource(R.string.bike_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.bike_cancel))
            }
        }
    )
}
