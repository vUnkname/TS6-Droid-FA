package dev.tsdroid.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.tsdroid.viewmodel.ChatMessage
import dev.tsdroid.viewmodel.DownloadState
import dev.tsdroid.viewmodel.FileAttachment
import kotlinx.coroutines.flow.StateFlow

private const val INITIAL_PAGE = 15
private const val PAGE_SIZE = 20

@Composable
fun ChatView(
    messages: List<ChatMessage>,
    showLinkThumbnails: Boolean = false,
    autoLoadImages: Boolean = true,
    onDownload: ((FileAttachment) -> StateFlow<DownloadState>)? = null,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var visibleCount by remember { mutableIntStateOf(INITIAL_PAGE) }

    // reverseLayout=true: index 0 = bottom (newest), high index = top (oldest)
    // Timestamps have ms resolution, so two messages can share one — LazyColumn
    // crashes on duplicate keys. Force strict monotonic order before rendering.
    val displayMessages = remember(messages, visibleCount) {
        val tail = messages.takeLast(visibleCount.coerceAtMost(messages.size))
        var lastTs = Long.MIN_VALUE
        val deduped = tail.map { msg ->
            val ts = if (msg.timestamp <= lastTs) lastTs + 1 else msg.timestamp
            lastTs = ts
            if (ts == msg.timestamp) msg else msg.copy(timestamp = ts)
        }
        deduped.asReversed()
    }

    // Auto-scroll to bottom on new messages (only if already near bottom)
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && listState.firstVisibleItemIndex <= 3) {
            listState.animateScrollToItem(0)
        }
    }

    // Load more when scrolling near the top (high indices in reversed layout)
    val totalMessages by rememberUpdatedState(messages.size)
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to info.totalItemsCount
        }.collect { (lastVisible, totalItems) ->
            if (totalItems > 0 && lastVisible >= totalItems - 3 && visibleCount < totalMessages) {
                visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(totalMessages)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        reverseLayout = true,
    ) {
        itemsIndexed(displayMessages, key = { _, it -> it.timestamp }) { index, message ->
            // Consecutive messages from one sender form a group, as in iMessage: the name is shown
            // once, above the first bubble, and a little air separates one speaker from the next.
            // The list is reversed, so the message before this one sits at index + 1.
            val previous = displayMessages.getOrNull(index + 1)
            val startsGroup = previous == null ||
                previous.isMe != message.isMe ||
                previous.sender != message.sender
            MessageBubble(
                message = message,
                showLinkThumbnails = showLinkThumbnails,
                autoLoadImages = autoLoadImages,
                onDownload = onDownload,
                showSender = startsGroup,
                modifier = Modifier.padding(top = if (startsGroup && previous != null) 8.dp else 0.dp),
            )
        }
    }
}
