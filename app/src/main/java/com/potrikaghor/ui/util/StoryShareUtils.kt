package com.potrikaghor.ui.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shares a news story headline and URL using Android's standard share chooser.
 */
fun shareNewsStory(context: Context, title: String, url: String) {
    val cleanUrl = url.trim()
    val cleanTitle = title.trim()
    if (cleanUrl.isEmpty() && cleanTitle.isEmpty()) return

    val shareBody = buildString {
        if (cleanTitle.isNotEmpty()) append(cleanTitle)
        if (cleanUrl.isNotEmpty()) {
            if (isNotEmpty()) append("\n")
            append(cleanUrl)
        }
        append("\n— পত্রিকাঘর অ্যাপ থেকে")
    }

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        if (cleanTitle.isNotEmpty()) {
            putExtra(Intent.EXTRA_SUBJECT, cleanTitle)
        }
        putExtra(Intent.EXTRA_TEXT, shareBody)
    }

    try {
        context.startActivity(Intent.createChooser(shareIntent, "সংবাদ শেয়ার করুন"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "শেয়ার করার অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Copies a news story link to the clipboard and shows a short confirmation Toast.
 */
fun copyNewsLink(context: Context, title: String, url: String) {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) {
        Toast.makeText(context, "কপি করার মতো লিংক পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(title.ifBlank { "সংবাদের লিংক" }, cleanUrl))
        Toast.makeText(context, "লিংক কপি হয়েছে", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "লিংক কপি করা যায়নি", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Lightweight, zero-blur Copy Link + Share icon button pair suitable for high-frequency
 * LazyColumn cards (Home, Coverage, Bookmarks) with 48dp accessible touch targets.
 */
@Composable
fun StoryQuickActions(
    title: String,
    url: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 17.dp,
    touchSize: Dp = 36.dp,
    copyTag: String? = null,
    shareTag: String? = null
) {
    val context = LocalContext.current
    val copyInteraction = remember { MutableInteractionSource() }
    val shareInteraction = remember { MutableInteractionSource() }
    val iconTint = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(touchSize)
                .then(if (copyTag != null) Modifier.testTag(copyTag) else Modifier)
                .clip(CircleShape)
                .clickable(
                    interactionSource = copyInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button
                ) {
                    copyNewsLink(context = context, title = title, url = url)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "লিংক কপি করুন",
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }

        Box(
            modifier = Modifier
                .size(touchSize)
                .then(if (shareTag != null) Modifier.testTag(shareTag) else Modifier)
                .clip(CircleShape)
                .clickable(
                    interactionSource = shareInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button
                ) {
                    shareNewsStory(context = context, title = title, url = url)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = "সংবাদ শেয়ার করুন",
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
