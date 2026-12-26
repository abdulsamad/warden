package app.warden.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Every dropdown menu in the app. Material's default menu surface is a tone darker than the cards
 * these open over (see Theme's true-black levels), so it looked sunk into them, and its corners
 * were nearly square. The brightest surface and the cards' own corners make it float above.
 */
@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceBright,
        content = content,
    )
}
