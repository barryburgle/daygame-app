package com.barryburgle.gameapp.ui.utilities

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.ui.input.dialog.text.WavyTextComponent
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton

@Composable
fun FolderPickerTextbox(
    value: String,
    placeholder: String,
    folderPicker: (onFolderPicked: (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    disableDelete: Boolean = true,
    firstCustomActionIcon: ImageVector? = null,
    firstCustomAction: (() -> Unit)? = null,
    secondCustomActionIcon: ImageVector? = null,
    secondCustomAction: (() -> Unit)? = null,
    onValueChange: (String) -> Unit,
    onFolderPicked: ((String) -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WavyTextComponent(
            value = value,
            placeholder = placeholder,
            singleLine = singleLine,
            disableDelete = disableDelete,
            firstCustomActionIcon = firstCustomActionIcon,
            firstCustomAction = firstCustomAction,
            secondCustomActionIcon = secondCustomActionIcon,
            secondCustomAction = secondCustomAction,
            modifier = Modifier.weight(1f),
            onValueChange = onValueChange
        )
        IconShadowButton(
            onClick = {
                folderPicker { picked ->
                    onValueChange(picked)
                    onFolderPicked?.invoke(picked)
                }
            },
            imageVector = Icons.Default.FolderOpen,
            contentDescription = "Pick $placeholder"
        )
    }
}
