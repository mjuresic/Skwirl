package com.mobile.skwirl.feature.weather

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role

/**
 * One spoken label for a Material button whose visible text is shorter than its meaning ("Retry" → "Retry search").
 * `clearAndSetSemantics` drops the button's own click action and role, so both are declared again here; without them
 * TalkBack and Switch Access could focus the button but not activate it.
 */
internal fun Modifier.buttonLabel(
    label: String,
    onClick: () -> Unit,
): Modifier =
    clearAndSetSemantics {
        contentDescription = label
        role = Role.Button
        onClick(label = null) {
            onClick()
            true
        }
    }
