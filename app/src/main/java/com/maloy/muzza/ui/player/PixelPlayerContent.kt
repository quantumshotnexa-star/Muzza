package com.maloy.muzza.ui.player

import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_ENDED
import androidx.navigation.NavController
import com.maloy.muzza.LocalListenTogetherManager
import com.maloy.muzza.LocalPlayerConnection
import com.maloy.muzza.R
import com.maloy.muzza.constants.PlayerHorizontalPadding
import com.maloy.muzza.constants.ShowLyricsKey
import com.maloy.muzza.constants.SongDurationTimeSkip
import com.maloy.muzza.constants.SongDurationTimeSkipKey
import com.maloy.muzza.extensions.togglePlayPause
import com.maloy.muzza.extensions.toggleRepeatMode
import com.maloy.muzza.extensions.toggleShuffleMode
import com.maloy.muzza.listentogether.RoomRole
import com.maloy.muzza.models.MediaMetadata
import com.maloy.muzza.ui.component.AsyncThumbnail
import com.maloy.muzza.ui.component.BottomSheetState
import com.maloy.muzza.ui.component.LocalMenuState
import com.maloy.muzza.ui.component.Lyrics
import com.maloy.muzza.ui.menu.PlayerMenu
import com.maloy.muzza.ui.theme.PixelPalette
import com.maloy.muzza.ui.theme.rememberArtworkPalette
import com.maloy.muzza.utils.makeTimeString
import com.maloy.muzza.utils.rememberEnumPreference
import com.maloy.muzza.utils.rememberPreference

private val ArtworkCornerRadius = 26.dp
private val TransportPillHeight = 78.dp
private val ActionCapsuleHeight = 56.dp

/**
 * Full screen player in the Pixel style.
 *
 * It reads the same [LocalPlayerConnection] state as the original player, so both
 * styles share one playback engine, one queue and one Media3 session. Nothing is
 * started, stopped or re-created here.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PixelPlayerContent(
    mediaMetadata: MediaMetadata?,
    navController: NavController,
    state: BottomSheetState,
    queueSheetState: BottomSheetState,
    positionProvider: () -> Long,
    durationProvider: () -> Long,
    sliderPositionProvider: () -> Long?,
    onSliderPositionChange: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    onShowDetailsDialog: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val playbackState by playerConnection.playbackState.collectAsState()
    val repeatMode by playerConnection.repeatMode.collectAsState()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
    val canSkipNext by playerConnection.canSkipNext.collectAsState()
    val isMuted by playerConnection.isMuted.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val error by playerConnection.finalError.collectAsState()

    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRoleState =
        listenTogetherManager?.role?.collectAsState(initial = RoomRole.GUEST)
    val isListenTogetherGuest = listenTogetherRoleState?.value == RoomRole.GUEST

    val menuState = LocalMenuState.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var showLyrics by rememberPreference(ShowLyricsKey, defaultValue = false)
    val (songDurationTimeSkip) = rememberEnumPreference(
        SongDurationTimeSkipKey,
        defaultValue = SongDurationTimeSkip.FIVE,
    )

    val palette = rememberArtworkPalette(mediaMetadata?.thumbnailUrl)

    val onTogglePlayPause: () -> Unit = {
        when {
            isListenTogetherGuest -> playerConnection.setMuted(!playerConnection.isMuted.value)
            playbackState == STATE_ENDED -> playerConnection.replay()
            else -> playerConnection.player.togglePlayPause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.background, palette.surface)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = PlayerHorizontalPadding)
                .padding(bottom = queueSheetState.collapsedBound)
        ) {
            PixelTopBar(
                palette = palette,
                onCollapse = { state.collapseSoft() },
                onQueue = { queueSheetState.expandSoft() },
                onShare = {
                    val intent = Intent().apply {
                        action = Intent.ACTION_SEND
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "https://music.youtube.com/watch?v=${mediaMetadata?.id}",
                        )
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                },
            )

            Spacer(Modifier.height(12.dp))

            PixelArtwork(
                mediaMetadata = mediaMetadata,
                palette = palette,
                showLyrics = showLyrics,
                sliderPositionProvider = sliderPositionProvider,
                error = error,
                onRetry = { playerConnection.player.prepare() },
                onClick = onTogglePlayPause,
            )

            Spacer(Modifier.height(20.dp))

            mediaMetadata?.let { metadata ->
                PixelTrackInfo(
                    mediaMetadata = metadata,
                    palette = palette,
                    onToggleLyrics = { showLyrics = !showLyrics },
                    onOpenMenu = {
                        menuState.show {
                            PlayerMenu(
                                mediaMetadata = metadata,
                                navController = navController,
                                bottomSheetState = state,
                                onShowDetailsDialog = onShowDetailsDialog,
                                onDismiss = menuState::dismiss,
                            )
                        }
                    },
                    navController = navController,
                    onCollapse = { state.collapseSoft() },
                )

                Spacer(Modifier.height(6.dp))

                PixelSeekbar(
                    palette = palette,
                    positionProvider = positionProvider,
                    durationProvider = durationProvider,
                    sliderPositionProvider = sliderPositionProvider,
                    onSliderPositionChange = onSliderPositionChange,
                    onSeek = onSeek,
                )

                Spacer(Modifier.height(16.dp))

                PixelTransportControls(
                    palette = palette,
                    playbackState = playbackState,
                    isPlaying = isPlaying,
                    isGuest = isListenTogetherGuest,
                    isMuted = isMuted,
                    canSkipPrevious = canSkipPrevious,
                    canSkipNext = canSkipNext,
                    songDurationTimeSkip = songDurationTimeSkip,
                    haptic = haptic,
                    positionProvider = positionProvider,
                    onSeekTo = { playerConnection.player.seekTo(it) },
                    onSeekToPrevious = { playerConnection.player.seekToPrevious() },
                    onSeekToNext = { playerConnection.player.seekToNext() },
                    onTogglePlayPause = onTogglePlayPause,
                )

                Spacer(Modifier.height(16.dp))

                PixelActionCapsule(
                    palette = palette,
                    shuffleModeEnabled = shuffleModeEnabled,
                    repeatMode = repeatMode,
                    isLiked = currentSong?.song?.liked == true,
                    enabled = !isListenTogetherGuest,
                    onToggleShuffle = { playerConnection.player.toggleShuffleMode() },
                    onToggleRepeat = { playerConnection.player.toggleRepeatMode() },
                    onToggleLike = {
                        playerConnection.toggleLike()
                        currentSong?.song?.localToggleLike()
                    },
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PixelTopBar(
    palette: PixelPalette,
    onCollapse: () -> Unit,
    onQueue: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        PixelIconButton(
            icon = R.drawable.arrow_downward,
            palette = palette,
            onClick = onCollapse,
        )

        Text(
            text = stringResource(R.string.now_playing),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.onBackground,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelIconButton(
                icon = R.drawable.share,
                palette = palette,
                onClick = onShare,
            )
            PixelIconButton(
                icon = R.drawable.queue_music,
                palette = palette,
                onClick = onQueue,
            )
        }
    }
}

@Composable
private fun PixelIconButton(
    @DrawableRes icon: Int,
    palette: PixelPalette,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .clickable(onClick = onClick),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = palette.onBackground,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PixelArtwork(
    mediaMetadata: MediaMetadata?,
    palette: PixelPalette,
    showLyrics: Boolean,
    sliderPositionProvider: () -> Long?,
    error: PlaybackException?,
    onRetry: () -> Unit,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(ArtworkCornerRadius))
            .background(palette.surface)
            .clickable(onClick = onClick),
    ) {
        if (showLyrics) {
            Lyrics(
                sliderPositionProvider = sliderPositionProvider,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            )
        } else {
            AsyncThumbnail(
                thumbnailUrl = mediaMetadata?.thumbnailUrl,
                isLocalImageThumbnail = mediaMetadata?.isLocal == true,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (error != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = 0.92f)),
            ) {
                PlaybackError(
                    error = error,
                    retry = onRetry,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelTrackInfo(
    mediaMetadata: MediaMetadata,
    palette: PixelPalette,
    onToggleLyrics: () -> Unit,
    onOpenMenu: () -> Unit,
    navController: NavController,
    onCollapse: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mediaMetadata.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .basicMarquee()
                    .clickable(enabled = mediaMetadata.album != null && !mediaMetadata.isVideoSong) {
                        mediaMetadata.album?.let { album ->
                            navController.navigate("album/${album.id}")
                            onCollapse()
                        }
                    },
            )

            Spacer(Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (mediaMetadata.explicit) {
                    Icon(
                        painter = painterResource(R.drawable.explicit),
                        contentDescription = null,
                        tint = palette.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(18.dp)
                            .padding(end = 4.dp),
                    )
                }
                Text(
                    text = mediaMetadata.artists.joinToString { it.name },
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onBackground.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(
                        enabled = mediaMetadata.artists.firstOrNull()?.id != null && !mediaMetadata.isLocal,
                    ) {
                        mediaMetadata.artists.firstOrNull()?.let { artist ->
                            navController.navigate("artist/${artist.id}")
                            onCollapse()
                        }
                    },
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .padding(4.dp),
        ) {
            PixelIconButton(
                icon = R.drawable.lyrics,
                palette = palette,
                onClick = onToggleLyrics,
            )
            PixelIconButton(
                icon = R.drawable.more_vert,
                palette = palette,
                onClick = onOpenMenu,
            )
        }
    }
}

@Composable
private fun PixelSeekbar(
    palette: PixelPalette,
    positionProvider: () -> Long,
    durationProvider: () -> Long,
    sliderPositionProvider: () -> Long?,
    onSliderPositionChange: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
) {
    val position = positionProvider()
    val duration = durationProvider()
    val sliderPosition = sliderPositionProvider()
    val total = if (duration > 0 && duration != C.TIME_UNSET) duration.toFloat() else 1f
    val value = (sliderPosition ?: position).toFloat().coerceIn(0f, total)

    Column {
        Slider(
            value = value,
            valueRange = 0f..total,
            onValueChange = { onSliderPositionChange(it.toLong()) },
            onValueChangeFinished = {
                sliderPosition?.let(onSeek)
                onSliderPositionChange(null)
            },
            colors = SliderDefaults.colors(
                thumbColor = palette.onBackground,
                activeTrackColor = palette.onBackground,
                inactiveTrackColor = palette.onBackground.copy(alpha = 0.22f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = makeTimeString(sliderPosition ?: position),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackground.copy(alpha = 0.7f),
                maxLines = 1,
            )
            Text(
                text = if (duration > 0 && duration != C.TIME_UNSET) makeTimeString(duration) else "",
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackground.copy(alpha = 0.7f),
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelTransportControls(
    palette: PixelPalette,
    playbackState: Int,
    isPlaying: Boolean,
    isGuest: Boolean,
    isMuted: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    songDurationTimeSkip: SongDurationTimeSkip,
    haptic: HapticFeedback,
    positionProvider: () -> Long,
    onSeekTo: (Long) -> Unit,
    onSeekToPrevious: () -> Unit,
    onSeekToNext: () -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    val skipMillis = when (songDurationTimeSkip) {
        SongDurationTimeSkip.FIVE -> 5000L
        SongDurationTimeSkip.TEN -> 10000L
        SongDurationTimeSkip.FIFTEEN -> 15000L
        SongDurationTimeSkip.TWENTY -> 20000L
        SongDurationTimeSkip.TWENTYFIVE -> 25000L
        SongDurationTimeSkip.THIRTY -> 30000L
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        PixelPill(
            containerColor = palette.pill,
            enabled = canSkipPrevious && !isGuest,
            onClick = onSeekToPrevious,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSeekTo(positionProvider() - skipMillis)
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.skip_previous),
                contentDescription = null,
                tint = palette.onPill,
                modifier = Modifier.size(28.dp),
            )
        }

        PixelPill(
            containerColor = palette.accent,
            weight = 1.15f,
            onClick = onTogglePlayPause,
        ) {
            if (isGuest) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
                    else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(30.dp),
                )
            } else {
                Icon(
                    painter = painterResource(
                        when {
                            playbackState == STATE_ENDED -> R.drawable.replay
                            isPlaying -> R.drawable.pause
                            else -> R.drawable.play
                        },
                    ),
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        PixelPill(
            containerColor = palette.pill,
            enabled = canSkipNext && !isGuest,
            onClick = onSeekToNext,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSeekTo(positionProvider() + skipMillis)
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.skip_next),
                contentDescription = stringResource(R.string.next),
                tint = palette.onPill,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.PixelPill(
    containerColor: Color,
    onClick: () -> Unit,
    weight: Float = 1f,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val pillModifier = Modifier
        .weight(weight)
        .height(TransportPillHeight)
        .clip(RoundedCornerShape(40.dp))
        .background(if (enabled) containerColor else containerColor.copy(alpha = 0.5f))

    Box(
        contentAlignment = Alignment.Center,
        modifier = if (onLongClick != null) {
            pillModifier.combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
            )
        } else {
            pillModifier.clickable(enabled = enabled, onClick = onClick)
        },
    ) {
        content()
    }
}

@Composable
private fun PixelActionCapsule(
    palette: PixelPalette,
    shuffleModeEnabled: Boolean,
    repeatMode: Int,
    isLiked: Boolean,
    enabled: Boolean,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(ActionCapsuleHeight)
            .clip(RoundedCornerShape(ActionCapsuleHeight))
            .background(palette.capsule)
            .padding(4.dp),
    ) {
        CapsuleSegment(
            palette = palette,
            icon = R.drawable.shuffle,
            active = shuffleModeEnabled,
            enabled = enabled,
            onClick = onToggleShuffle,
        )
        CapsuleSegment(
            palette = palette,
            icon = if (repeatMode == REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
            active = repeatMode != REPEAT_MODE_OFF,
            enabled = enabled,
            onClick = onToggleRepeat,
        )
        CapsuleSegment(
            palette = palette,
            icon = if (isLiked) R.drawable.favorite else R.drawable.favorite_border,
            active = isLiked,
            enabled = true,
            onClick = onToggleLike,
        )
    }
}

@Composable
private fun RowScope.CapsuleSegment(
    palette: PixelPalette,
    @DrawableRes icon: Int,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(24.dp))
            .background(if (active) palette.pill.copy(alpha = 0.35f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = palette.onBackground.copy(
                alpha = when {
                    !enabled -> 0.35f
                    active -> 0.95f
                    else -> 0.7f
                },
            ),
            modifier = Modifier.size(22.dp),
        )
    }
}
