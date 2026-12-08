package com.mobile.skwirl.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * TOKENS.md §7. `largeIncreased` (20 dp) is the v2 detail tile shape. Fully rounded elements (buttons, range bar, hazard
 * badges) use `CircleShape`.
 */
internal val SkwirlShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(28.dp),
        largeIncreased = RoundedCornerShape(20.dp),
    )
