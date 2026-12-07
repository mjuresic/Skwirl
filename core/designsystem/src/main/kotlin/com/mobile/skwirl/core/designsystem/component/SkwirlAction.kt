package com.mobile.skwirl.core.designsystem.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/**
 * A labelled button action of a component.
 *
 * @param contentDescription spoken instead of [label] when the label alone is ambiguous; keep the label's words in it.
 * @param stateDescription spoken state, e.g. why the action is disabled.
 */
@Immutable
data class SkwirlAction(
    val label: String,
    val onClick: () -> Unit,
    val contentDescription: String? = null,
    val enabled: Boolean = true,
    val stateDescription: String? = null,
)

internal fun Modifier.actionSemantics(action: SkwirlAction): Modifier =
    semantics {
        action.contentDescription?.let { contentDescription = it }
        action.stateDescription?.let { stateDescription = it }
    }
