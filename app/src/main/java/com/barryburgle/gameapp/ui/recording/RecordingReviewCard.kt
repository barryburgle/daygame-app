package com.barryburgle.gameapp.ui.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.ui.output.dialog.formatDateDisplay
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText
import com.barryburgle.gameapp.ui.utilities.text.title.MediumTitleText

@Composable
fun RecordingReviewCard(
    enrichedRecordingReview: EnrichedRecordingReview,
    onClick: () -> Unit,
    onLeadClick: ((Lead) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val review = enrichedRecordingReview.review
    val eventLabel = review.eventType.trim().lowercase().ifEmpty { "recording" }
        .replaceFirstChar { it.uppercase() }
    val dateText = enrichedRecordingReview.recordedAt?.format(FormatService.DATE_TIME_FORMATTER)
        ?: review.recordingDate?.takeIf { it.isNotBlank() }?.let { formatDateDisplay(it) }
        ?: "No date"
    val linkedLead = enrichedRecordingReview.linkedLead
    val body = review.body?.trim().orEmpty()
    val cardShape = RoundedCornerShape(16.dp)
    val textColor = MaterialTheme.colorScheme.onPrimary

    Card(
        modifier = modifier
            .padding(10.dp)
            .shadow(elevation = 8.dp, shape = cardShape)
            .clickable(onClick = onClick),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    MediumTitleText(text = "$eventLabel review")
                    Spacer(modifier = Modifier.height(3.dp))
                    LittleBodyText(text = dateText)
                }
                Spacer(modifier = Modifier.width(8.dp))
                val pillShape = RoundedCornerShape(15.dp)
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(
                            color = MaterialTheme.colorScheme.onPrimary.copy(0.1f),
                            shape = pillShape
                        )
                        .then(
                            if (linkedLead != null && onLeadClick != null) {
                                Modifier.clickable { onLeadClick(linkedLead) }
                            } else Modifier
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    LittleBodyText(
                        text = linkedLead?.getLeadTitle() ?: "No linked lead",
                        color = if (linkedLead != null) textColor else textColor.copy(alpha = 0.6f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (body.isBlank()) {
                LittleBodyText(
                    text = "No review yet",
                    italic = true,
                    color = textColor.copy(alpha = 0.7f)
                )
            } else {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
