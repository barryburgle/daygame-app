package com.barryburgle.gameapp.ui.utilities.setting

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.ui.tool.utils.PercentLevelSlider
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.SmallTitleText

@Composable
fun PercentSliderSetting(
    text: String,
    description: String? = null,
    percent: Int,
    onPercentChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            SmallTitleText(text)
        }
        if (description != null) {
            LittleBodyText(description)
        }
        Spacer(modifier = Modifier.height(6.dp))
        PercentLevelSlider(
            percent = percent,
            onPercentChange = onPercentChange
        )
    }
}
