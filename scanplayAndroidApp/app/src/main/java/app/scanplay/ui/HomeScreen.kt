package app.scanplay.ui

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
//import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
//import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
//import androidx.compose.ui.graphics.FilterQuality
//import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
//import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.scanplay.data.GameEntry
import app.scanplay.data.ThemeMode
//import app.scanplay.qr.Ecc
//import app.scanplay.qr.encodeQr
import kotlin.math.sin


/** Colour of a filled star. It is readable on both light and dark cards. */
private val FavoriteColor = Color(0xFFF5A623)

@Composable
fun HomeScreen(
    games: List<GameEntry>,
    themeMode: ThemeMode,
    onScan: () -> Unit,
    onGallery: () -> Unit,
    onOpen: (GameEntry) -> Unit,
    onShare: (GameEntry) -> Unit,
    onToggleFavorite: (GameEntry) -> Unit,
    onDelete: (GameEntry) -> Unit,
    onCycleTheme: () -> Unit,
) {
    var toDelete by remember { mutableStateOf<GameEntry?>(null) }
    var showAbout by remember { mutableStateOf(false) }   // true = the "?" popup is open

    // List order: 1) latest scanned  2) favorites  3) everything else (newest first).
    // The latest game is removed from the other two groups, so no card shows twice.
    val latest = remember(games) { games.maxByOrNull { it.addedAt } }
    val (favorites, others) = remember(games) {
        games.filter { it.id != latest?.id }
            .sortedByDescending { it.addedAt }
            .partition { it.favorite }
    }

    val listState = rememberLazyListState()
    // A new scan changes the top card, so scroll up to show it.
    LaunchedEffect(latest?.id) { listState.scrollToItem(0) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // Top row: logo and buttons only, so the buttons centre on the logo.
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Animated pixel logo (HeaderLogo.kt). weight(1f) pushes the buttons to the right.
                HeaderLogo(Modifier.weight(1f))
                // "?" button: opens the "What is SCANPLAY?" popup (text is in AboutDialog.kt).
                IconButton({ showAbout = true }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.HelpOutline, "What is SCANPLAY?",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (showAbout) AboutDialog { showAbout = false }
                IconButton(onCycleTheme) {
                    AnimatedContent(
                        themeMode, label = "theme",
                        transitionSpec = { scaleIn() togetherWith scaleOut() },
                    ) { mode ->
                        Icon(
                            when (mode) {
                                ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                ThemeMode.DARK -> Icons.Outlined.DarkMode
                            },
                            "Theme: ${mode.name.lowercase()}",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
            // Subtitle sits below the row, so it does not shift the buttons down.
            // It uses the same left padding as the logo.
            Text(
                "Scan a SCANPLAY code. A game is inside.",
                Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                // This text sits directly on the screen background (red in light theme),
                // so use onBackground. The grey onSurfaceVariant is hard to read there.
                color = MaterialTheme.colorScheme.onBackground,
            )

            if (games.isEmpty()) EmptyState(Modifier.weight(1f))
            else LazyColumn(
                Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 150.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // One card, written once and used by all three sections.
                val card: @Composable (GameEntry, Int) -> Unit = { g, order ->
                    GameCard(
                        g, order,
                        onOpen = { onOpen(g) },
                        onShare = { onShare(g) },
                        onToggleFavorite = {
                            // Keep the current scroll position while the card moves.
                            listState.requestScrollToItem(
                                listState.firstVisibleItemIndex,
                                listState.firstVisibleItemScrollOffset,
                            )
                            onToggleFavorite(g)
                        },
                        onDelete = { toDelete = g },
                    )
                }

                // Titles are only useful when there is a Favorites group.
                val titled = favorites.isNotEmpty()
                gameSection("Latest", titled, listOfNotNull(latest), 0, card)
                gameSection("Favorites", titled, favorites, 1, card)
                gameSection("Others", titled, others, 1 + favorites.size, card)

                // Friendly hint while the player only has a single game (e.g. the built-in one).
                if (games.size == 1) item(key = "hint-next-game") {
                    Text(
                        "Scan a SCANPLAY code for the next game.",
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        // Drawn on the screen background, so it needs the stronger colour.
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        ScanDock(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
            onScan, onGallery,
        )
    }

    toDelete?.let { g ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete ${g.title}?") },
            text = { Text("You can add it again by scanning its code.") },
            confirmButton = {
                TextButton({ onDelete(g); toDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ toDelete = null }) { Text("Cancel") } },
        )
    }
}

/**
 * Adds one group of cards to the list, with an optional title above it.
 * An empty group adds nothing. [startOrder] keeps the pop-in animation in sequence.
 */
private fun LazyListScope.gameSection(
    label: String,
    showLabel: Boolean,
    games: List<GameEntry>,
    startOrder: Int,
    card: @Composable (GameEntry, Int) -> Unit,
) {
    if (games.isEmpty()) return

    if (showLabel) item(key = "header-$label") {
        Text(
            label,
            Modifier.animateItem().padding(start = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            // Drawn on the screen background, so it needs the stronger colour.
            color = MaterialTheme.colorScheme.onBackground,
        )
    }

    // The key is the card id, so a card slides smoothly when it changes group.
    itemsIndexed(games, key = { _, g -> g.id }) { i, g ->
        Box(Modifier.animateItem()) { card(g, startOrder + i) }
    }
}

@Composable
private fun GameCard(
    entry: GameEntry, order: Int,
    onOpen: () -> Unit, onShare: () -> Unit, onToggleFavorite: () -> Unit, onDelete: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val view = LocalView.current
    var menu by remember { mutableStateOf(false) }


    Card(
        onClick = { view.tick(); onOpen() },
        modifier = Modifier.fillMaxWidth().popIn(order).bouncy(source),
        interactionSource = source,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        // Text on the left, star (favorites only) and three-dot menu on the right.
        // The left padding is larger so the title does not touch the card edge.
        Row(
            Modifier.padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val ago = DateUtils.getRelativeTimeSpanString(
                    entry.addedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
                )
                Text(
                    "${entry.payload.size} bytes · $ago",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // The star shows only on favorite cards. Tapping it removes the favorite.
            // To add a favorite, use the three-dot menu.
            if (entry.favorite) {
                IconButton({ view.tick(); onToggleFavorite() }) {
                    Icon(Icons.Filled.Star, "Remove from favorites", tint = FavoriteColor)
                }
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Options") }
                DropdownMenu(menu, { menu = false }) {
                    // Same action as the star button, written in words.
                    DropdownMenuItem(
                        { Text(if (entry.favorite) "Remove from favorites" else "Add to favorites") },
                        { menu = false; onToggleFavorite() },
                        leadingIcon = {
                            Icon(
                                if (entry.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                null,
                            )
                        },
                    )
                    DropdownMenuItem(
                        { Text("Share QR") }, { menu = false; onShare() },
                        leadingIcon = { Icon(Icons.Outlined.Share, null) },
                    )
                    DropdownMenuItem(
                        { Text("Delete") }, { menu = false; onDelete() },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanDock(modifier: Modifier, onScan: () -> Unit, onGallery: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val view = LocalView.current
    val wiggle by rememberInfiniteTransition(label = "dock").animateFloat(
        0f, 0f,
        infiniteRepeatable(keyframes {
            durationMillis = 3500
            0f at 2600
            -12f at 2750
            10f at 2900
            -6f at 3050
            0f at 3200
        }),
        label = "wiggle",
    )
    Surface(
        modifier, shape = RoundedCornerShape(36.dp),
        color = MaterialTheme.colorScheme.surface, shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton({ view.tick(); onGallery() }, Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Image, "Choose from gallery")
            }
            Button(
                { view.tick(); onScan() },
                Modifier.height(56.dp).bouncy(source),
                interactionSource = source,
                contentPadding = PaddingValues(horizontal = 32.dp),
            ) {
                Icon(Icons.Outlined.QrCodeScanner, null, Modifier.graphicsLayer { rotationZ = wiggle })
                Spacer(Modifier.width(10.dp))
                Text("Scan", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Little blocks hopping in a wave. */
@Composable
private fun EmptyState(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "empty").animateFloat(
        0f, 6.2832f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "t"
    )
    val color = MaterialTheme.colorScheme.primary
    Column(
        modifier.fillMaxWidth().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(120.dp)) {
            val cell = size.width / 3
            for (x in 0..2) for (y in 0..2) {
                val lift = sin(t + (x + y) * 0.8f) * cell * 0.14f
                drawRoundRect(
                    color.copy(alpha = if ((x + y) % 2 == 0) 1f else 0.35f),
                    Offset(x * cell + 3.dp.toPx(), y * cell + lift),
                    Size(cell - 6.dp.toPx(), cell - 6.dp.toPx()),
                    CornerRadius(8.dp.toPx()),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "No games yet", style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            "Scan your first SCANPLAY code.", textAlign = TextAlign.Center,
            // Drawn on the screen background, so it needs the stronger colour.
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}