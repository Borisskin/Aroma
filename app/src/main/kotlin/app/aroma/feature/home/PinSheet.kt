package app.aroma.feature.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.aroma.R
import app.aroma.ui.components.AromaBottomSheet
import app.aroma.ui.components.ChoiceRow
import app.aroma.ui.components.EmptyState
import app.aroma.ui.components.NameDialog
import app.aroma.ui.components.SettingsRow
import app.aroma.ui.components.Text
import app.aroma.ui.theme.AromaTheme
import app.aroma.ui.theme.BoxPadding
import app.aroma.ui.theme.PageMargin
import app.aroma.ui.theme.Space

/**
 * Home's lists of its own, each with a check for holding the recipe [recipeId]: a tap pins it to the list or takes it
 * out at once, and the sheet stays open, as for cookbooks. A new list starts with the recipe in it and stands where
 * Home is seen first. [lists] is null while loading.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PinSheet(
    recipeId: String,
    lists: List<PinnedList>?,
    onToggle: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var naming by rememberSaveable { mutableStateOf(false) }
    val fallback = stringResource(R.string.home_kind_pinned)
    AromaBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.recipe_pin),
        modifier = modifier,
        meta = { Text(stringResource(R.string.recipe_pin_hint), style = AromaTheme.type.bodySmall) },
    ) {
        when {
            lists == null -> {}

            lists.isEmpty() -> {
                EmptyState(
                    text = stringResource(R.string.home_lists_none),
                    actionLabel = stringResource(R.string.home_list_new),
                    onAction = { naming = true },
                    modifier = Modifier.padding(bottom = Space.s16),
                )
            }

            else -> {
                LazyColumn(contentPadding = PaddingValues(bottom = Space.s16)) {
                    items(lists, key = { it.block.id }) { (list, count) ->
                        val held = recipeId in list.arranged
                        ChoiceRow(
                            label = list.title ?: fallback,
                            chosen = held,
                            description = pluralStringResource(R.plurals.home_list_recipes, count, count),
                            modifier =
                                Modifier.toggleable(value = held, role = Role.Checkbox, onValueChange = {
                                    haptics.performHapticFeedback(if (held) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                                    onToggle(list.id)
                                }),
                        )
                    }
                    item(key = "new") {
                        // Aligned with the list rows above, not inset as inside a box.
                        SettingsRow(
                            title = stringResource(R.string.home_list_new),
                            icon = R.drawable.ic_add,
                            onClick = { naming = true },
                            chevron = false,
                            titleColor = AromaTheme.colors.accent,
                            modifier = Modifier.padding(horizontal = PageMargin - BoxPadding),
                        )
                    }
                }
            }
        }
    }
    if (naming) {
        NameDialog(
            title = stringResource(R.string.home_list_new),
            initial = "",
            confirmLabel = stringResource(R.string.home_list_pin),
            onConfirm = { name ->
                naming = false
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onCreate(name)
            },
            onDismiss = { naming = false },
        )
    }
}
