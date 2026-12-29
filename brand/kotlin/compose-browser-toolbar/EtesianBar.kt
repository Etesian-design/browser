// SPDX-License-Identifier: MPL-2.0
// The N9's toolbar and address field. Compiled into upstream's compose-browser-toolbar library by brand/brand.gradle.
package mozilla.components.compose.browser.toolbar

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.min
import mozilla.components.compose.base.EtesianSquircle
import mozilla.components.compose.browser.toolbar.concept.Action
import mozilla.components.compose.browser.toolbar.concept.Action.ActionButtonRes
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.NAVIGATION_BAR
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.ToolbarGravity

/** An event that does its work itself, so that upstream's middlewares need no case for it. */
fun interface EtesianToolbarEvent : BrowserToolbarEvent {
    fun run(activity: ComponentActivity)
}

/** Back on the bar does what the phone's own Back does, so it is always there, also on the first page of a tab. */
val EtesianBackClicked = EtesianToolbarEvent { it.onBackPressedDispatcher.onBackPressed() }

/** The colours of the bar: the same as in Etesian's other apps (etesian-android-ui, toolbar), and one for private mode. */
private class BarColors(
    val top: Color,
    val bottom: Color,
    val edge: Color,
    val highlight: Color,
    val icon: Color,
    val buttonTop: Color,
    val buttonBottom: Color,
    val buttonEdge: Color,
)

private val LIGHT =
    BarColors(
        top = Color(0xFFD6D6D8),
        bottom = Color(0xFFADADB0),
        edge = Color(0xFF8E8E90),
        highlight = Color(0xFFF4F4F4),
        icon = Color(0xFF262626),
        buttonTop = Color(0xFFF2F2F2),
        buttonBottom = Color(0xFFCDCDCF),
        buttonEdge = Color(0xFF9C9C9E),
    )

private val DARK =
    BarColors(
        top = Color(0xFF3C3D40),
        bottom = Color(0xFF141416),
        edge = Color(0xFF000000),
        highlight = Color(0xFF5C5E62),
        icon = Color.White,
        buttonTop = Color(0xFF4A4B4F),
        buttonBottom = Color(0xFF26272A),
        buttonEdge = Color(0xFF66686C),
    )

private val PRIVATE =
    BarColors(
        top = Color(0xFF4A3B70),
        bottom = Color(0xFF1B1330),
        edge = Color(0xFF0D0819),
        highlight = Color(0xFF6D5C98),
        icon = Color.White,
        buttonTop = Color(0xFF5B4A86),
        buttonBottom = Color(0xFF33264F),
        buttonEdge = Color(0xFF7A69A5),
    )

private const val BAR_HEIGHT = 64
private const val BUTTON_SIZE = 48
private const val ICON_SCALE = 30f / 24f

/** On the N9 the first and the last button are centred 44 of 480 pixels from the edge, whatever their number. */
private const val CELL = 88f / 480f

/** Takes the place of upstream's NavigationBar, with the same arguments. */
@Composable
fun EtesianNavigationBar(
    actions: List<Action> = emptyList(),
    @Suppress("UNUSED_PARAMETER") toolbarGravity: ToolbarGravity = ToolbarGravity.Top,
    @Suppress("UNUSED_PARAMETER") showDivider: Boolean = true,
    onInteraction: (BrowserToolbarEvent) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors =
        when {
            // The background tells the themes apart: violet in private browsing.
            scheme.background.luminance() > 0.5f -> LIGHT
            scheme.background.blue > scheme.background.green -> PRIVATE
            else -> DARK
        }
    val screen = LocalConfiguration.current
    val cell = (min(screen.screenWidthDp, screen.screenHeightDp) * CELL).coerceAtLeast(BUTTON_SIZE.toFloat()).dp
    val context = LocalContext.current
    InPlaceOfThePhonesToolbar(context.activity())
    val interact: (BrowserToolbarEvent) -> Unit = { event ->
        if (event is EtesianToolbarEvent) context.activity()?.let(event::run) else onInteraction(event)
    }

    MaterialTheme(colorScheme = scheme.copy(onSurface = colors.icon)) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .height(BAR_HEIGHT.dp)
                    .testTag(NAVIGATION_BAR)
                    // Touches between the buttons don't reach the page behind.
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                    .drawBehind {
                        val line = 1.dp.toPx()
                        drawRect(Brush.verticalGradient(listOf(colors.top, colors.bottom)))
                        drawRect(colors.edge, size = Size(size.width, line))
                        drawRect(colors.highlight, topLeft = Offset(0f, line), size = Size(size.width, line))
                    },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (action in actions) {
                val isBack = (action as? ActionButtonRes)?.onClick == EtesianBackClicked
                Box(modifier = Modifier.width(cell), contentAlignment = Alignment.Center) {
                    Box(
                        modifier =
                            Modifier.size(BUTTON_SIZE.dp).clip(EtesianSquircle).let {
                                if (isBack) it.litButton(colors) else it
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        // Upstream's own button, with its long press and its menu; its icon is 24dp, ours are 30dp.
                        Box(Modifier.graphicsLayer(scaleX = ICON_SCALE, scaleY = ICON_SCALE)) {
                            ActionContainer(actions = listOf(action), onInteraction = interact)
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.activity(): ComponentActivity? =
    when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

private fun Modifier.litButton(colors: BarColors) =
    background(Brush.verticalGradient(listOf(colors.buttonTop, colors.buttonBottom)), EtesianSquircle)
        .border(1.dp, colors.buttonEdge, EtesianSquircle)

/** The address field: white, with squircle ends, a grey line around it and a faint shade under its upper edge. */
@Composable
fun Modifier.etesianField(): Modifier {
    val fill = MaterialTheme.colorScheme.surfaceContainerHighest
    val light = fill.luminance() > 0.5f
    val line = if (light) Color(0xFFB5B4B8) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    val shade = Color.Black.copy(alpha = if (light) 0.07f else 0.35f)
    return clip(EtesianSquircle)
        .background(fill)
        .drawBehind {
            drawRect(
                Brush.verticalGradient(listOf(shade, Color.Transparent), endY = 4.dp.toPx()),
                size = Size(size.width, 4.dp.toPx()),
            )
        }
        .border(1.dp, line, EtesianSquircle)
}
