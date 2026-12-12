package com.barryburgle.gameapp.ui.tool.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.barryburgle.gameapp.ui.utilities.dialog.TrackDialogOverlay
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.LargeTitleText

data class LegacyRecordingsCacheProgress(
    val processed: Int,
    val total: Int,
    val cached: Int
)

@Composable
fun LegacyRecordingsCacheDialog(progress: LegacyRecordingsCacheProgress) {
    TrackDialogOverlay()
    val fraction = if (progress.total > 0) {
        (progress.processed.toFloat() / progress.total).coerceIn(0f, 1f)
    } else {
        0f
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .shadow(elevation = 10.dp, shape = RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                LargeTitleText("Scanning legacy recordings folder")
                Spacer(modifier = Modifier.height(12.dp))
                val percent = (fraction * 100).toInt()
                LittleBodyText("Processed $percent% of recordings")
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                LittleBodyText("${progress.cached} recordings scanned")
            }
        }
    }
}
