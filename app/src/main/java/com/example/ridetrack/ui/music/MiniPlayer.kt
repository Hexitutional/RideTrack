package com.example.ridetrack.ui.music

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.ridetrack.R
import com.example.ridetrack.ui.util.findComponentActivity

/*
 * material-icons-core has no pause or skip glyphs, and material-icons-extended would cost
 * megabytes; these three paths are drawn inline instead. PlayArrow is in core.
 */
private val PauseIcon: ImageVector by lazy {
    customIcon("Pause", "M6 5h4v14H6zM14 5h4v14h-4z")
}

private val NextIcon: ImageVector by lazy {
    customIcon("Next", "M6 18l8.5-6L6 6v12zM16 6v12h2V6h-2z")
}

private val PreviousIcon: ImageVector by lazy {
    customIcon("Previous", "M6 6h2v12H6zm3.5 6l8.5 6V6z")
}

private fun customIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = addPathNodes(pathData),
        fill = SolidColor(Color.Black)
    ).build()

/**
 * Compact music controller docked above the bottom navigation bar.
 *
 * Lives inside the Scaffold's bottom bar (not floating over the map), so it can never
 * cover the speed or telemetry HUD. Hidden entirely when nothing is playing.
 */
@Composable
fun MiniPlayer(
    modifier: Modifier = Modifier,
    viewModel: MiniPlayerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val activity = LocalContext.current.findComponentActivity()

    LaunchedEffect(activity, viewModel) {
        activity?.lifecycle?.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.playerState().collect(viewModel::onPlayerState)
        }
    }

    val player = state.player ?: return

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val artwork = player.artwork
            if (artwork != null) {
                Image(
                    bitmap = artwork.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = player.title ?: stringResource(R.string.music_unknown_title),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                player.artist?.let { artist ->
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            PlayerButton(
                icon = PreviousIcon,
                contentDescription = stringResource(R.string.music_previous),
                onClick = viewModel::skipPrevious
            )
            PlayerButton(
                icon = if (player.isPlaying) PauseIcon else Icons.Filled.PlayArrow,
                contentDescription = stringResource(
                    if (player.isPlaying) R.string.music_pause else R.string.music_play
                ),
                onClick = viewModel::togglePlayPause
            )
            PlayerButton(
                icon = NextIcon,
                contentDescription = stringResource(R.string.music_next),
                onClick = viewModel::skipNext
            )
        }
    }
}

@Composable
private fun PlayerButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(56.dp)
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}
