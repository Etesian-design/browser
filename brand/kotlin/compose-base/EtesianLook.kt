// SPDX-License-Identifier: MPL-2.0
// The parts of the look that Compose keeps in code. Compiled into upstream's compose-base library by brand/brand.gradle.
package mozilla.components.compose.base

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Named like the steps of upstream's palette that AcornGradientScheme.kt uses; it imports these in their place. */
internal object EtesianGradientColors {
    val Violet10A50 = Color(0x80CCEDFA)
    val Violet20 = Color(0xFFC3A6F0)
    val Violet30 = Color(0xFF00A5E5)
    val Violet50 = Color(0xFF0088CC)
    val Violet60 = Color(0xFF0088CC)
    val VioletDesaturated80 = Color(0xFF3A2D59)
    val VioletDesaturated90A40 = Color(0x660B4660)
    val Orange10A50 = Color(0x80CCEDFA)
    val Orange30 = Color(0xFF0088CC)
    val Orange70A50 = Color(0x800B4660)
    val White = Color(0xFFFFFFFF)
}

/** White knob on a dark track that turns blue, as on the N9. */
@Composable
fun etesianSwitchColors(): SwitchColors =
    SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = Color(0xFF2989DA),
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = Color(0xFF4A4B4A),
        uncheckedBorderColor = Color(0xFF4A4B4A),
    )

/** Behind the tabs of a wide window: the title bars' gradient. */
@Composable
fun etesianChrome(): Brush {
    val scheme = MaterialTheme.colorScheme
    return Brush.verticalGradient(
        when {
            scheme.surface.luminance() > 0.5f -> listOf(Color(0xFFF7F8F8), Color(0xFFD5D6D8))
            scheme.surface.blue > scheme.surface.green -> listOf(Color(0xFF4A3B70), Color(0xFF1B1330))
            else -> listOf(Color(0xFF3A3A3A), Color(0xFF141414))
        }
    )
}

/** The open tab, standing out from the gradient. */
@Composable
fun etesianOpenTab(): Color {
    val scheme = MaterialTheme.colorScheme
    return when {
        scheme.surface.luminance() > 0.5f -> Color.White
        scheme.surface.blue > scheme.surface.green -> Color(0xFF6B45A8)
        else -> Color(0xFF4A4B4F)
    }
}
