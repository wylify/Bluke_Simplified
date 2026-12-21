package dev.arnv.bluke.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The strip above the keyboard that shows the last characters sent to the host, newest at
 * the right. [masked] shows a dot for each character instead; the eye button toggles it.
 *
 * Accessibility services get only the number of characters, never the text, since any
 * installed service could read it.
 */
@Composable
internal fun TypingPreviewStrip(
    preview: TypingPreviewState,
    masked: Boolean,
    onToggleMasked: () -> Unit,
    size: TypingPreviewSize,
    showSpaceDots: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSessionToolbarColors.current
    val shown = when {
        preview.shortcut != null -> preview.shortcut
        masked -> maskTypingPreview(preview.text)
        else -> preview.text
    }
    val description = when {
        preview.shortcut != null -> "Typing preview: shortcut sent"
        preview.text.isEmpty() -> "Typing preview, empty"
        else -> "Typing preview, ${preview.text.length} characters"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .background(colors.bar)
            .padding(start = 12.dp, end = 4.dp)
            .testTag("typing_preview"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = description },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                // Spaces can be drawn as a middle dot so a double space or a trailing one shows.
                text = if (preview.shortcut == null && showSpaceDots) shown.replace(' ', '·') else shown,
                color = if (preview.shortcut != null) colors.mutedContent else colors.content,
                fontFamily = FontFamily.Monospace,
                fontSize = size.fontSp.sp,
                maxLines = 1,
                softWrap = false,
                // The newest characters stay in view; older ones are cut off at the left.
                overflow = TextOverflow.StartEllipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.testTag("typing_preview_text"),
            )
        }
        ToolbarIconButton(
            onClick = onToggleMasked,
            onClickLabel = if (masked) "Show typed text" else "Hide typed text",
            modifier = Modifier
                .size(width = 44.dp, height = (size.heightDp - 4).coerceAtMost(40).dp)
                .testTag("typing_preview_mask_toggle"),
        ) {
            if (masked) {
                ToolbarIcon(Icons.Default.VisibilityOff, "Typed text hidden")
            } else {
                ToolbarIcon(Icons.Default.Visibility, "Typed text shown")
            }
        }
    }
}
