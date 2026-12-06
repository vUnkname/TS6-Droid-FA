package dev.tsdroid.ui.component

import androidx.compose.foundation.text.selection.SelectionContainer
import android.content.Intent
import android.graphics.Typeface
import android.text.Html
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.URLSpan
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import dev.tsdroid.viewmodel.DownloadState
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import android.webkit.MimeTypeMap
import androidx.compose.ui.unit.dp
import dev.tsdroid.han.R
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import coil.compose.AsyncImage
import dev.tslib.BBCode
import dev.tsdroid.viewmodel.ChatMessage
import dev.tsdroid.viewmodel.FileAttachment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Wallpaper currently painted behind the screen. Glass surfaces that live inside a container which
 * cannot forward it as a parameter read it from here, so they still refract the real backdrop
 * instead of falling back to the flat translucent placeholder. (Chat bubbles no longer need it:
 * they are field glass and accent fills laid on the chat panel's own pane.)
 * Null means "nothing to refract" (anime background off, or not decoded yet), which the glass
 * material already handles.
 *
 * Provided by the screen that hosts the glass (see `ServerScreen.ChatPanel`).
 */
val LocalGlassWallpaper = compositionLocalOf<ImageBitmap?> { null }

/**
 * Widest a bubble may get. Bubbles hug their text; only this cap keeps a long message from spanning
 * the whole panel, and it is also what a media bubble grows to.
 */
private val BubbleMaxWidth = 300.dp

// Match BBCode [img]URL[/img]
private val IMG_BBCODE = Regex("""\[img](.*?)\[/img]""", RegexOption.IGNORE_CASE)
// Match HTML <img src="URL"> or <img src='URL'>
private val IMG_HTML = Regex("""<img\s+[^>]*src=["']([^"']+)["'][^>]*/?>""", RegexOption.IGNORE_CASE)
// Match standalone image URLs (common extensions)
private val IMG_URL = Regex("""(?<!\S)(https?://\S+\.(?:png|jpe?g|gif|webp|bmp|svg))(?!\S)""", RegexOption.IGNORE_CASE)
// Match bare URLs (not wrapped in BBCode [url])
private val URL_REGEX = Regex("""https?://\S+""")

// YouTube video ID extraction patterns
private val YOUTUBE_PATTERNS = listOf(
    Regex("""(?:https?://)?(?:www\.)?youtube\.com/watch\?.*?v=([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:https?://)?youtu\.be/([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:https?://)?(?:www\.)?youtube\.com/shorts/([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:https?://)?(?:www\.)?youtube\.com/embed/([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:https?://)?(?:www\.)?youtube\.com/live/([a-zA-Z0-9_-]{11})"""),
)
// Dailymotion video ID extraction patterns
private val DAILYMOTION_PATTERNS = listOf(
    Regex("""(?:https?://)?(?:www\.)?dailymotion\.com/video/([a-zA-Z0-9]+)"""),
    Regex("""(?:https?://)?dai\.ly/([a-zA-Z0-9]+)"""),
)

private fun extractThumbnailUrl(url: String): String? {
    for (pattern in YOUTUBE_PATTERNS) {
        pattern.find(url)?.groupValues?.get(1)?.let { id ->
            return "https://img.youtube.com/vi/$id/hqdefault.jpg"
        }
    }
    for (pattern in DAILYMOTION_PATTERNS) {
        pattern.find(url)?.groupValues?.get(1)?.let { id ->
            return "https://www.dailymotion.com/thumbnail/video/$id"
        }
    }
    return null
}

/** Corner of a bubble; the corner on the sender's side at the bottom is tucked in like iMessage. */
private val BubbleCorner = 20.dp
private val BubbleTail = 6.dp

@Composable
fun MessageBubble(
    message: ChatMessage,
    showLinkThumbnails: Boolean = false,
    autoLoadImages: Boolean = true,
    onDownload: ((FileAttachment) -> StateFlow<DownloadState>)? = null,
    modifier: Modifier = Modifier,
    /** False for a follow-up from the same sender, whose name the bubble above already shows. */
    showSender: Boolean = true,
) {
    val g = Glisse.colors
    val isMe = message.isMe
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    // iOS-style bubbles: your own messages are accent-filled with white text, everyone else's are
    // field glass on the chat panel in the panel's content colour.
    val panelContent = LocalContentColor.current
    val bubbleContent = if (isMe) Color.White else panelContent
    val linkColor = if (isMe) Color.White else g.fill
    val codeBackground = bubbleContent.copy(alpha = if (isMe) 0.22f else 0.12f)
    val parsed = remember(message.text, linkColor, codeBackground, showLinkThumbnails) {
        parseMessage(message.text, linkColor, codeBackground, showLinkThumbnails)
    }
    val shape = if (isMe) {
        RoundedCornerShape(
            topStart = BubbleCorner, topEnd = BubbleCorner,
            bottomEnd = BubbleTail, bottomStart = BubbleCorner,
        )
    } else {
        RoundedCornerShape(
            topStart = BubbleCorner, topEnd = BubbleCorner,
            bottomEnd = BubbleCorner, bottomStart = BubbleTail,
        )
    }

    // A chat bubble hugs its text and sits on its sender's side; only the width cap keeps a long
    // message from spanning the panel. Wide content (attachments, images) grows to that cap.
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
    ) {
        if (!isMe && showSender) {
            Text(
                text = message.sender,
                style = MaterialTheme.typography.labelMedium,
                color = panelContent.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = BubbleMaxWidth)
                    .padding(start = 12.dp, end = 12.dp, bottom = 3.dp),
            )
        }
        Column(
            modifier = Modifier
                .widthIn(max = BubbleMaxWidth)
                .clip(shape)
                .then(
                    if (isMe) Modifier.background(g.fillSolid)
                    else Modifier.background(g.field).border(0.75.dp, g.fieldOutline, shape)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides bubbleContent) {
                if (message.fileAttachment != null) {
                    FileAttachmentCard(message.fileAttachment, onDownload, autoLoadImages, linkColor)
                } else {
                    // Text content
                    // Long-press selects the text and brings up the system Copy / Share toolbar,
                    // so a message (an address, a link, a code) can be taken out of the chat.
                    if (parsed.text.isNotBlank()) {
                        SelectionContainer {
                            Text(
                                text = parsed.text,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }

                    // Video thumbnails
                    for (thumbUrl in parsed.thumbnailUrls) {
                        AsyncImage(
                            model = thumbUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.FillWidth,
                        )
                    }

                    // Inline images are remote fetches: they obey the
                    // auto-load setting, and stay one tap away when it is off
                    // so a chat message can never silently leak the user's IP
                    // to a server the sender chose.
                    if (parsed.imageUrls.isNotEmpty()) {
                        var loadInlineImages by remember(message.text) { mutableStateOf(false) }
                        if (autoLoadImages || loadInlineImages) {
                            for (imageUrl in parsed.imageUrls) {
                                AsyncImage(
                                    model = imageUrl,
                                    contentDescription = stringResource(R.string.image),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.FillWidth,
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(bubbleContent.copy(alpha = 0.1f))
                                    .clickable { loadInlineImages = true }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Solar.Gallery,
                                    contentDescription = null,
                                    tint = linkColor,
                                    modifier = Modifier.size(IconSize.Medium),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.tap_to_load_images),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = linkColor,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = timeFormat.format(Date(message.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = bubbleContent.copy(alpha = if (isMe) 0.75f else 0.72f),
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 2.dp),
                )
            }
        }
    }
}

private data class ParsedMessage(
    val text: AnnotatedString,
    val imageUrls: List<String>,
    val thumbnailUrls: List<String> = emptyList(),
)

@Composable
private fun FileAttachmentCard(
    attachment: FileAttachment,
    onDownload: ((FileAttachment) -> StateFlow<DownloadState>)? = null,
    autoLoadImages: Boolean = true,
    /** Accent for the actionable lines: the palette accent, or white inside your own bubble. */
    accent: Color = Glisse.colors.fill,
) {
    val context = LocalContext.current
    var downloadStateFlow by remember { mutableStateOf<StateFlow<DownloadState>?>(null) }
    val downloadState = downloadStateFlow?.collectAsStateWithLifecycle()?.value ?: DownloadState.Idle
    // Only the bubble that started the download may auto-open the file;
    // other bubbles showing the same attachment share the state flow
    var initiatedHere by remember { mutableStateOf(false) }

    // Auto-load images (served from disk cache if available)
    LaunchedEffect(attachment, autoLoadImages) {
        if (autoLoadImages && attachment.isImage && onDownload != null && downloadStateFlow == null) {
            downloadStateFlow = onDownload(attachment)
        }
    }

    // Auto-open non-image files after download completes
    LaunchedEffect(downloadState) {
        if (initiatedHere && downloadState is DownloadState.Done && !attachment.isImage && downloadState.fileUri != null) {
            openFile(context, downloadState.fileUri, attachment.fileName)
        }
    }

    // If download completed with an image, show it inline
    if (downloadState is DownloadState.Done && downloadState.image != null) {
        val uri = downloadState.fileUri
        androidx.compose.foundation.Image(
            bitmap = downloadState.image,
            contentDescription = attachment.fileName,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .then(
                    if (uri != null) Modifier.clickable { openFile(context, uri, attachment.fileName) }
                    else Modifier
                ),
            contentScale = ContentScale.FillWidth,
        )
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(vertical = 4.dp)
            .then(
                when {
                    onDownload != null && downloadState is DownloadState.Idle ->
                        Modifier.clickable {
                            initiatedHere = true
                            downloadStateFlow = onDownload(attachment)
                        }
                    downloadState is DownloadState.Done && downloadState.fileUri != null -> {
                        val uri = downloadState.fileUri
                        Modifier.clickable { openFile(context, uri, attachment.fileName) }
                    }
                    else -> Modifier
                }
            ),
    ) {
        // The file's kind in a rounded tile, or the spinner while it downloads.
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LocalContentColor.current.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            when (downloadState) {
                is DownloadState.Downloading -> GlassSpinner(size = 20.dp, color = accent)
                else -> Icon(
                    imageVector = if (attachment.isImage) Solar.Gallery else Solar.File,
                    contentDescription = null,
                    modifier = Modifier.size(IconSize.Medium),
                    tint = accent,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = attachment.fileName.substringAfterLast('/'),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (attachment.channelId > 0 && attachment.fileId.isEmpty())
                    stringResource(R.string.file_attachment_server, formatFileSize(context, attachment.fileSize))
                else
                    stringResource(R.string.file_attachment_info, formatFileSize(context, attachment.fileSize)),
                style = MaterialTheme.typography.labelSmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
            when (downloadState) {
                is DownloadState.Idle -> {
                    if (onDownload != null) {
                        Text(
                            text = stringResource(R.string.tap_to_view),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }
                }
                is DownloadState.Downloading -> {
                    Text(
                        text = stringResource(R.string.downloading),
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                    )
                }
                is DownloadState.Done -> {
                    Text(
                        text = stringResource(R.string.tap_to_open),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
                is DownloadState.Error -> {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.labelSmall,
                        // Red on the accent fill would vanish; your own bubble keeps its white.
                        color = if (accent == Color.White) Color.White else Glisse.colors.destructive,
                    )
                }
            }
        }
        if (onDownload != null && downloadState is DownloadState.Idle) {
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = if (attachment.isImage) Solar.Gallery else Solar.Download,
                contentDescription = stringResource(R.string.download),
                modifier = Modifier.size(IconSize.Medium),
                tint = accent,
            )
        }
    }
}

private fun openFile(context: android.content.Context, uri: android.net.Uri, fileName: String) {
    try {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

private fun formatFileSize(context: android.content.Context, bytes: Long): String {
    if (bytes < 1024) return context.getString(R.string.file_size_bytes, bytes)
    val kb = bytes / 1024.0
    if (kb < 1024) return context.getString(R.string.file_size_kb, kb)
    val mb = kb / 1024.0
    if (mb < 1024) return context.getString(R.string.file_size_mb, mb)
    val gb = mb / 1024.0
    return context.getString(R.string.file_size_gb, gb)
}

private fun parseMessage(rawText: String, linkColor: Color, codeBackground: Color, showThumbnails: Boolean = false): ParsedMessage {
    val imageUrls = mutableListOf<String>()

    // Extract image URLs from all formats
    IMG_BBCODE.findAll(rawText).forEach { imageUrls.add(it.groupValues[1]) }
    IMG_HTML.findAll(rawText).forEach { imageUrls.add(it.groupValues[1]) }

    // Remove [img] and <img> tags from text
    var cleanText = IMG_BBCODE.replace(rawText, "")
    cleanText = IMG_HTML.replace(cleanText, "")

    // Extract standalone image URLs
    IMG_URL.findAll(cleanText).forEach { imageUrls.add(it.groupValues[1]) }
    cleanText = IMG_URL.replace(cleanText, "")

    // Convert remaining BBCode to annotated text with clickable links
    val displayText = try {
        // Replace <code>/<pre> with <tt> (supported by Html.fromHtml → TypefaceSpan monospace)
        val html = BBCode.toHtml(cleanText)
            .replace("<pre><code>", "<tt>")
            .replace("</code></pre>", "</tt>")
            .replace("<code>", "<tt>")
            .replace("</code>", "</tt>")
        val spanned = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT)
        val fullText = spanned.toString()
        val trimmedStart = fullText.length - fullText.trimStart().length
        val plainText = fullText.trim()

        val linkStyle = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)

        // Collect link ranges from URLSpans (BBCode [url] tags)
        data class LinkRange(val start: Int, val end: Int, val url: String)
        val linkRanges = mutableListOf<LinkRange>()
        for (span in spanned.getSpans(0, spanned.length, URLSpan::class.java)) {
            val start = spanned.getSpanStart(span) - trimmedStart
            val end = spanned.getSpanEnd(span) - trimmedStart
            if (start >= 0 && end <= plainText.length && start < end) {
                linkRanges.add(LinkRange(start, end, span.url))
            }
        }

        // Detect bare URLs not already covered by a URLSpan
        URL_REGEX.findAll(plainText).forEach { match ->
            val alreadyCovered = linkRanges.any { lr ->
                match.range.first >= lr.start && match.range.last < lr.end
            }
            if (!alreadyCovered) {
                linkRanges.add(LinkRange(match.range.first, match.range.last + 1, match.value))
            }
        }

        linkRanges.sortBy { it.start }

        buildAnnotatedString {
            append(plainText)

            // Bold and italic from StyleSpan
            for (span in spanned.getSpans(0, spanned.length, StyleSpan::class.java)) {
                val start = spanned.getSpanStart(span) - trimmedStart
                val end = spanned.getSpanEnd(span) - trimmedStart
                if (start >= 0 && end <= plainText.length && start < end) {
                    when (span.style) {
                        Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
                        Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                        Typeface.BOLD_ITALIC -> addStyle(
                            SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic), start, end
                        )
                    }
                }
            }

            // Strikethrough
            for (span in spanned.getSpans(0, spanned.length, StrikethroughSpan::class.java)) {
                val start = spanned.getSpanStart(span) - trimmedStart
                val end = spanned.getSpanEnd(span) - trimmedStart
                if (start >= 0 && end <= plainText.length && start < end) {
                    addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, end)
                }
            }

            // Monospace code (from <tt> → TypefaceSpan)
            for (span in spanned.getSpans(0, spanned.length, TypefaceSpan::class.java)) {
                if (span.family == "monospace") {
                    val start = spanned.getSpanStart(span) - trimmedStart
                    val end = spanned.getSpanEnd(span) - trimmedStart
                    if (start >= 0 && end <= plainText.length && start < end) {
                        addStyle(
                            SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground),
                            start, end
                        )
                    }
                }
            }

            // Links
            for (lr in linkRanges) {
                addStyle(linkStyle, lr.start, lr.end)
                addLink(LinkAnnotation.Url(lr.url), lr.start, lr.end)
            }
        }
    } catch (_: Exception) {
        AnnotatedString(BBCode.strip(cleanText))
    }

    val thumbnailUrls = if (showThumbnails) {
        URL_REGEX.findAll(rawText).mapNotNull { extractThumbnailUrl(it.value) }.distinct().toList()
    } else {
        emptyList()
    }

    return ParsedMessage(displayText, imageUrls.distinct(), thumbnailUrls)
}
