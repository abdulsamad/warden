package app.warden.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Window
import androidx.compose.runtime.DisposableEffectResult
import androidx.compose.runtime.DisposableEffectScope
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.view.WindowCompat
import android.view.View
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Shared building blocks used by every section. FROZEN for feature work: if a section needs a
 * variant, define it privately in that section's file instead of changing these. The motion specs
 * at the bottom are the app-wide motion system; change them here, never per screen.
 */

/** Content width cap: phones use the full width, tablets and foldables get a centered column. */
internal val ContentMaxWidth = 600.dp

/*
 * Insets for full-screen Scaffolds and their top bars. The window draws edge to edge including
 * the camera cutout (enableEdgeToEdge), but Material's defaults only clear the system bars. On a
 * phone in landscape the cutout sits on a side edge and could cover the title, the action or the
 * content. safeDrawing clears the bars and the cutout.
 */
internal val ScreenInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing
internal val TopBarInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/**
 * Colored status indicator. Color alone is not accessible, so pass [description] whenever the dot
 * is the only thing conveying state; pass null when adjacent text already says it.
 */
@Composable
fun StatusDot(
    active: Boolean,
    description: String?,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.outline,
) {
    val color by animateColorAsState(
        targetValue = if (active) activeColor else inactiveColor,
        animationSpec = colorSpec(),
        label = "statusDot",
    )
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .then(
                if (description != null) Modifier.semantics { contentDescription = description }
                else Modifier,
            ),
    )
}

@Composable
fun TonalButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    FilledTonalButton(
        onClick = onClick,
        interactionSource = source,
        modifier = modifier.pressScale(source),
    ) { Text(label) }
}

/**
 * Where [AnimatedDialog]s draw: over [content], in the same window. Put it at the root of a screen
 * that shows dialogs, so they cover everything, the system bars included (the window draws edge to
 * edge).
 *
 * Dialogs used to open their own window. Its backdrop is a window attribute, and changing it on
 * every frame of the fade made the window manager relayout each time: about 1 frame in 7 dropped
 * on a low-end phone while a dialog opened or closed. Here the backdrop is an ordinary draw.
 *
 * While a dialog is open, what is behind it is hidden from screen readers and keyboard focus, as a
 * separate window would be, and the dialog's [BackHandler] (added last) takes Back first.
 */
// focusProperties.enter: stable as onEnter from Compose UI 1.8; rename it when the BOM moves there.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DialogHost(content: @Composable () -> Unit) {
    val host = remember { DialogHostState() }
    val open = host.dialogs.isNotEmpty()
    val focusManager = LocalFocusManager.current
    LaunchedEffect(open) { if (open) focusManager.clearFocus() }
    val view = LocalView.current
    DisposableEffect(open, view) {
        val window = if (open) view.context.findActivity()?.window else null
        if (window == null) onDispose {} else dimSystemBars(window, view)
    }
    CompositionLocalProvider(LocalDialogHost provides host) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (open) {
                            Modifier
                                .clearAndSetSemantics {}
                                .focusProperties { enter = { FocusRequester.Cancel } }
                                .focusGroup()
                        } else {
                            Modifier
                        },
                    ),
            ) { content() }
            // Keyed by where each dialog is called from, which is the same after a rotation or
            // process death, so rememberSaveable inside a dialog (its scroll position) comes back.
            host.dialogs.forEach { dialog -> key(dialog.siteKey) { dialog.content() } }
        }
    }
}

/**
 * The system bars under an open dialog, as they were under a dialog window's dim. With button
 * navigation, the bar behind the buttons gets a translucent backdrop that the window frame draws
 * over the app's content, so the scrim couldn't dim it: a bright strip stayed at the bottom of a
 * dimmed screen. While a dialog is open the bar is left clear, so the scrim shows through, and the
 * bar icons are light, since dark icons on the scrim are hard to see. Set once on open and put back
 * once closed, never per frame; whatever edge-to-edge set is restored as it was.
 */
@Suppress("DEPRECATION") // navigationBarColor: ignored from Android 15, where contrast does the job.
private fun DisposableEffectScope.dimSystemBars(window: Window, view: View): DisposableEffectResult {
    val bars = WindowCompat.getInsetsController(window, view)
    val lightStatus = bars.isAppearanceLightStatusBars
    val lightNavigation = bars.isAppearanceLightNavigationBars
    val color = window.navigationBarColor
    val enforced = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && window.isNavigationBarContrastEnforced
    window.navigationBarColor = android.graphics.Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
    bars.isAppearanceLightStatusBars = false
    bars.isAppearanceLightNavigationBars = false
    return onDispose {
        window.navigationBarColor = color
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = enforced
        bars.isAppearanceLightStatusBars = lightStatus
        bars.isAppearanceLightNavigationBars = lightNavigation
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private class HostedDialog(val siteKey: Int, val content: @Composable () -> Unit)

private class DialogHostState {
    val dialogs = mutableStateListOf<HostedDialog>()
}

private val LocalDialogHost = staticCompositionLocalOf<DialogHostState?> { null }

/**
 * Dialog that animates out as well as in. The surface fades and scales up from
 * [MODAL_INITIAL_SCALE] on open and returns the same way on close, quicker; only once the exit has
 * finished is [onDismissRequest] called, so the caller still owns whether the dialog is shown.
 * Modals stay centered: they are not anchored to a trigger. [content] gets a `dismiss` callback
 * that plays the exit - buttons inside should call it rather than [onDismissRequest].
 *
 * Drawn by the nearest [DialogHost], with the composition locals of the place it is called from
 * (theme, reduced motion, snackbar host), so callers use it like any dialog.
 */
@Composable
fun AnimatedDialog(
    onDismissRequest: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable (dismiss: () -> Unit) -> Unit,
) {
    val host = checkNotNull(LocalDialogHost.current) { "AnimatedDialog needs a DialogHost above it" }
    // Shown from the first frame: drawn in the screen's own window, there is nothing to wait for.
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    val dismiss: () -> Unit = remember {
        {
            closing = true
            visibility.targetState = false
        }
    }
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    LaunchedEffect(closing, visibility.isIdle) {
        // The exit has finished: hand control back to the caller.
        if (closing && visibility.isIdle) latestOnDismiss()
    }

    // Read by the host's composition, so they're states: it sees each new value from this caller.
    val locals by rememberUpdatedState(currentCompositionLocalContext)
    val latestDismissible by rememberUpdatedState(dismissible)
    val latestContent by rememberUpdatedState(content)
    val siteKey = currentCompositeKeyHash
    val hosted = remember {
        HostedDialog(siteKey) {
            CompositionLocalProvider(locals) {
                DialogLayer(visibility, closing, latestDismissible, dismiss, latestContent)
            }
        }
    }
    DisposableEffect(host) {
        host.dialogs += hosted
        onDispose { host.dialogs -= hosted }
    }
}

@Composable
private fun DialogLayer(
    visibility: MutableTransitionState<Boolean>,
    closing: Boolean,
    dismissible: Boolean,
    dismiss: () -> Unit,
    content: @Composable (dismiss: () -> Unit) -> Unit,
) {
    // Back never reaches the screen behind: it closes the dialog, or does nothing while it can't.
    BackHandler { if (dismissible && !closing) dismiss() }

    val enter = modalTween<Float>()
    val exit = exitTween<Float>()
    val transition = rememberTransition(visibility, label = "dialog")
    val scrim by transition.animateFloat(
        transitionSpec = { if (targetState) enter else exit },
        label = "dialogScrim",
    ) { shown -> if (shown) SCRIM_ALPHA else 0f }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // The backdrop. Its strength is a layer property read in the draw phase, so each frame of
        // the fade changes only that: nothing recomposes or re-records. ModulateAlpha, because the
        // default would render it through a full-screen offscreen buffer. Its tap handler also
        // keeps every touch from reaching the screen behind.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = scrim
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .background(Color.Black)
                .pointerInput(dismissible) { detectTapGestures { if (dismissible) dismiss() } },
        )
        transition.AnimatedVisibility(
            visible = { it },
            enter = fadeIn(enter) + scaleIn(enter, initialScale = MODAL_INITIAL_SCALE),
            exit = fadeOut(exit) + scaleOut(exit, targetScale = MODAL_INITIAL_SCALE),
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 40.dp, vertical = 24.dp)
                .widthIn(max = 560.dp),
        ) {
            // Card is a Surface, which swallows taps, so touching it never reaches the backdrop.
            // Hidden from accessibility while leaving, like the touch shield below.
            Card(Modifier.hiddenWhileExiting(this)) { content(dismiss) }
        }
        // Once closing, nothing inside takes input. A tap during the exit (Run right after
        // Cancel) could change the caller's state so it refuses the dismissal, leaving the dialog
        // up: invisible and swallowing every touch.
        if (closing) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    },
            )
        }
    }
}

/** Backdrop strength once fully shown, matching the platform dialog dim. */
private const val SCRIM_ALPHA = 0.6f

// ---- animation specs honoring reduced motion ----

/** In-place reveals (expand/collapse) and crossfades. */
@Composable
fun <T> motionTween(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(DURATION_ENTER, easing = EaseOut)

/** Dialogs and full-screen overlays coming in. */
@Composable
fun <T> modalTween(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(DURATION_MODAL, easing = EaseOut)

/** Anything leaving. */
@Composable
fun <T> exitTween(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(DURATION_EXIT, easing = EaseOut)

/** Content already on screen changing size (cards growing, chips reflowing). */
@Composable
fun <T> morphTween(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(DURATION_MODAL, easing = EaseInOut)

@Composable
fun colorSpec(): AnimationSpec<Color> =
    if (LocalReducedMotion.current) snap() else tween(DURATION_COLOR, easing = Ease)

/**
 * Shows "[message] - Undo" and runs [undo] if it is tapped. Replaces any snackbar already showing,
 * so quick repeated actions don't queue a backlog of stale offers.
 */
fun offerUndo(
    host: SnackbarHostState,
    scope: CoroutineScope,
    message: String,
    undoLabel: String,
    undo: () -> Unit,
) {
    host.currentSnackbarData?.dismiss()
    scope.launch {
        val result = host.showSnackbar(
            message = message,
            actionLabel = undoLabel,
            withDismissAction = false,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) undo()
    }
}
