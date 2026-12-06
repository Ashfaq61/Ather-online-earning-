package com.example.ui.components

import android.text.method.LinkMovementMethod
import android.view.View
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ceo.CeoLanguageFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TextPrimary
import io.noties.markwon.Markwon

/**
 * Renders AI responses and Urdu/English messages using Markwon Markdown rendering
 * with automatic RTL alignment and bundled Urdu font support when Urdu script is present.
 */
@Composable
fun MarkdownUrduText(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = TextPrimary,
    linkColor: Color = ElectricCyan,
    textSizeSp: Float = 14f
) {
    val context = LocalContext.current
    val markwon = remember(context) { Markwon.create(context) }
    val urduTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.noto_naskh_arabic) }.getOrNull()
    }
    val isUrdu = remember(text) { CeoLanguageFormatter.containsUrduScript(text) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextView(ctx).apply {
                movementMethod = LinkMovementMethod.getInstance()
                setLineSpacing(0f, 1.3f)
            }
        },
        update = { tv ->
            tv.setTextColor(textColor.toArgb())
            tv.setLinkTextColor(linkColor.toArgb())
            tv.textSize = textSizeSp
            if (isUrdu) {
                tv.textDirection = View.TEXT_DIRECTION_RTL
                tv.layoutDirection = View.LAYOUT_DIRECTION_RTL
                tv.typeface = urduTypeface
            } else {
                tv.textDirection = View.TEXT_DIRECTION_LTR
                tv.layoutDirection = View.LAYOUT_DIRECTION_LTR
                tv.typeface = android.graphics.Typeface.SANS_SERIF
            }
            markwon.setMarkdown(tv, text)
        }
    )
}
