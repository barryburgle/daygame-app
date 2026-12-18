package com.barryburgle.gameapp.ui.tool.utils

import androidx.compose.runtime.Composable
import com.barryburgle.gameapp.ui.utilities.FolderPickerTextbox
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.SmallTitleText

@Composable
fun FolderComposable(
    title: String,
    folderValue: String,
    placeholderValue: String,
    folderPicker: (onFolderPicked: (String) -> Unit) -> Unit,
    description: String?,
    onValueChange: (String) -> Unit
) {
    SmallTitleText(title)
    FolderPickerTextbox(
        value = folderValue,
        placeholder = placeholderValue,
        folderPicker = folderPicker,
        onValueChange = onValueChange
    )
    if (description != null) {
        LittleBodyText(description)
    }
}