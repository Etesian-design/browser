// SPDX-License-Identifier: MPL-2.0
// The parts of the look that Compose keeps in code. Compiled into upstream's compose-base library by brand/brand.gradle.
package mozilla.components.compose.base

import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
