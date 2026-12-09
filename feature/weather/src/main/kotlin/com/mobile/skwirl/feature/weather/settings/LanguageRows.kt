package com.mobile.skwirl.feature.weather.settings

import android.os.LocaleList
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.R

private enum class Language(
    val tag: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    CROATIAN("hr", R.string.settings_language_croatian, R.drawable.weather_flag_hr),
    ENGLISH("en", R.string.settings_language_english, R.drawable.weather_flag_gb),
    SYSTEM("", R.string.settings_language_system, R.drawable.weather_ic_device),
    ;

    val locales: LocaleList = LocaleList.forLanguageTags(tag)
}

@Composable
internal fun LanguageRows(
    applicationLocales: LocaleList,
    onSelect: (LocaleList) -> Unit,
) {
    val currentTag = applicationLocales[0]?.language.orEmpty()
    Column(Modifier.selectableGroup()) {
        for (language in Language.entries) {
            val selected = currentTag == language.tag
            val state = stringResource(if (selected) R.string.settings_language_selected else R.string.settings_language_not_selected)
            Row(
                modifier =
                    Modifier
                        .rowFrame {
                            selectable(selected = selected, role = Role.RadioButton) {
                                if (!selected) onSelect(language.locales)
                            }
                        }.semantics { stateDescription = state },
                horizontalArrangement = Arrangement.spacedBy(SkwirlTheme.spacing.space3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(language.icon),
                    contentDescription = null,
                    modifier = Modifier.size(SkwirlTheme.spacing.space6),
                    tint = if (language == Language.SYSTEM) SkwirlTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                )
                Text(
                    text = stringResource(language.label),
                    modifier = Modifier.weight(1f),
                    color = SkwirlTheme.colorScheme.onSurface,
                    style = SkwirlTheme.typography.bodyLarge,
                )
                if (selected) {
                    Icon(
                        painter = painterResource(R.drawable.weather_ic_check),
                        contentDescription = null,
                        tint = SkwirlTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
