package com.barryburgle.gameapp.ui.utilities.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.SmallTitleText

@Composable
fun CountSetting(
    text: String,
    count: Int,
    countBy: Int = 1,
    description: String? = null,
    countRange: IntRange? = null,
    onCountChange: (Int) -> Unit
) {
    val updateCount: (Int) -> Unit = { newCount ->
        onCountChange(
            if (countRange != null) {
                newCount.coerceIn(countRange.first, countRange.last)
            } else {
                newCount
            }
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.65f)
        ) {
            SmallTitleText(text)
            if (description != null) {
                LittleBodyText(description)
            }
        }
        Spacer(modifier = Modifier.width(5.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconShadowButton(
                    onClick = { updateCount(count.minus(countBy)) },
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Less"
                )
                Spacer(modifier = Modifier.width(5.dp))
                IconShadowButton(
                    onClick = { updateCount(count.plus(countBy)) },
                    imageVector = Icons.Default.Add,
                    contentDescription = "More"
                )
            }
        }
    }
}
