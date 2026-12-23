// SPDX-License-Identifier: MPL-2.0
// The N9's shapes for Compose. Compiled into upstream's compose-base library by brand/brand.gradle.
package mozilla.components.compose.base

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** The superellipse with which the N9 drew icons and buttons. */
private const val EXPONENT = 2.8
private const val STEPS = 64

/**
 * The squircle. In something wider than it is high, such as a field or a button with a word, each end is half a
 * squircle and the sides between them are straight.
 */
object EtesianSquircle : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = min(size.width, size.height) / 2
        val path = Path()
        for (step in 0..STEPS) {
            val angle = 2 * PI * step / STEPS
            val x = cos(angle).let { sign(it) * abs(it).pow(2 / EXPONENT) }.toFloat()
            val y = sin(angle).let { sign(it) * abs(it).pow(2 / EXPONENT) }.toFloat()
            val left = (if (x < 0) radius else size.width - radius) + x * radius
            val top = (if (y < 0) radius else size.height - radius) + y * radius
            if (step == 0) path.moveTo(left, top) else path.lineTo(left, top)
        }
        path.close()
        return Outline.Generic(path)
    }
}
