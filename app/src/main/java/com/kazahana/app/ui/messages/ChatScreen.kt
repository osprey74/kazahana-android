package com.kazahana.app.ui.messages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.hilt.navigation.compose.hiltViewModel
import com.kazahana.app.R
import com.kazahana.app.data.model.ChatMember
import com.kazahana.app.data.model.ChatMessageOrDeleted
import com.kazahana.app.data.model.ChatReaction
import com.kazahana.app.data.model.ChatReplyRef
import com.kazahana.app.ui.common.relativeTime
import kotlinx.coroutines.launch

// Matches the official client's default set (social-app v1.139.0 swapped 😢 for 😭).
private val QUICK_REACTIONS = listOf("❤️", "👍", "😂", "😮", "😭", "🎉")
private const val DELETED_MESSAGE_TYPE = "chat.bsky.convo.defs#deletedMessageView"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel = hiltViewModel(),
    myDid: String = "",
    onNavigateBack: () -> Unit = {},
    onHashtagClick: (String) -> Unit = {},
    onProfileClick: (String) -> Unit = {},
    onJoinLink: (code: String) -> Unit = {},
    onOpenGroupSettings: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Send the message and dismiss the keyboard so the screen returns to its
    // resting position instead of staying pushed up by the IME.
    val sendMessage: () -> Unit = {
        viewModel.sendMessage()
        dismissKeyboard(keyboardController, focusManager)
    }

    // Surface reply-specific send failures (e.g. the target message was deleted).
    LaunchedEffect(uiState.sendError) {
        if (uiState.sendError == "ReplyTargetNotFound") {
            Toast.makeText(
                context,
                context.getString(R.string.messages_reply_target_not_found),
                Toast.LENGTH_LONG,
            ).show()
        }
        if (uiState.sendError != null) viewModel.consumeSendError()
    }

    val group = uiState.convo?.groupInfo
    val isLocked = group?.isLocked == true
    // Merged `convo.members` + `getConvoMembers`; see ChatUiState.members.
    val members = uiState.members
    val otherMember = members.firstOrNull { it.did != myDid } ?: members.firstOrNull()
    val isGroup = uiState.convo?.isGroup == true

    var reactionTargetId by remember { mutableStateOf<String?>(null) }
    // Message to briefly flash blue after jumping to it from a reply preview.
    var flashMessageId by remember { mutableStateOf<String?>(null) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            lastVisibleItem >= totalItems - 5 && uiState.hasMore && !uiState.isLoading
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (group != null) {
                        Column(modifier = Modifier.clickable(onClick = onOpenGroupSettings)) {
                            Text(
                                text = group.name.ifBlank { stringResource(R.string.messages_group_unnamed) },
                                maxLines = 1,
                            )
                            val unreadReqs = group.unreadJoinRequestCount ?: 0
                            if (unreadReqs > 0) {
                                Text(
                                    text = stringResource(R.string.group_join_requests_count, unreadReqs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.messages_group_member_count, group.memberCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                )
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = otherMember?.displayName ?: otherMember?.handle ?: "",
                                maxLines = 1,
                            )
                            val pronouns = otherMember?.pronouns?.trim()?.takeIf { it.isNotEmpty() }
                            if (pronouns != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = pronouns,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                // Reserve space for the persistent evacuation banner overlay so the
                // input and newest messages aren't hidden behind it.
                .padding(bottom = com.kazahana.app.ui.common.LocalEvacBannerInset.current)
                .imePadding(),
        ) {
            when {
                uiState.isLoading && uiState.messages.isEmpty() -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.error != null && uiState.messages.isEmpty() -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(uiState.error ?: "", color = MaterialTheme.colorScheme.error)
                    }
                }
                uiState.messages.isEmpty() -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.messages_no_messages),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        reverseLayout = true,
                    ) {
                        itemsIndexed(
                            items = uiState.messages,
                            key = { _, item -> item.id ?: item.hashCode().toString() },
                        ) { index, message ->
                            if (message.isSystem) {
                                SystemMessageRow(message = message, members = members)
                                return@itemsIndexed
                            }
                            val replyRef = message.replyToRef
                            val replyToSenderName = replyRef?.senderDid?.let { memberLabel(it, members) }
                            // Name the speaker in groups only — a 1:1 DM has just one
                            // other person and the top bar already names them. The list
                            // is newest-first under `reverseLayout`, so the next index is
                            // the older message: label only the first bubble of a run.
                            val senderDid = message.sender?.did
                            val senderName = senderDid
                                ?.takeIf {
                                    isGroup && it != myDid &&
                                        uiState.messages.getOrNull(index + 1)?.sender?.did != it
                                }
                                ?.let { memberLabel(it, members) }
                            MessageBubble(
                                message = message,
                                isMine = message.sender?.did == myDid,
                                myDid = myDid,
                                senderName = senderName,
                                onSenderClick = {
                                    senderDid?.let { did ->
                                        onProfileClick(members.firstOrNull { it.did == did }?.handle ?: did)
                                    }
                                },
                                onJoinLink = onJoinLink,
                                showReactionPicker = reactionTargetId == message.id,
                                replyRef = replyRef,
                                replyToSenderName = replyToSenderName,
                                onReply = {
                                    message.id?.let { id ->
                                        viewModel.startReply(id, message.text, message.sender?.did)
                                    }
                                    reactionTargetId = null
                                },
                                isFlashing = flashMessageId == message.id,
                                onFlashComplete = {
                                    if (flashMessageId == message.id) flashMessageId = null
                                },
                                onReplyPreviewClick = {
                                    val targetId = replyRef?.id
                                    if (targetId != null) {
                                        val idx = uiState.messages.indexOfFirst { it.id == targetId }
                                        if (idx >= 0) {
                                            coroutineScope.launch { listState.animateScrollToItem(idx) }
                                            flashMessageId = targetId
                                        }
                                    }
                                },
                                onLongPress = {
                                    val isDeleted = message.type?.contains("deletedMessage") == true
                                    if (!isDeleted && message.id != null) {
                                        reactionTargetId = if (reactionTargetId == message.id) null else message.id
                                    }
                                },
                                onReaction = { emoji ->
                                    message.id?.let { id ->
                                        viewModel.toggleReaction(id, emoji, myDid)
                                    }
                                    reactionTargetId = null
                                },
                                onReactionBadgeTap = { emoji ->
                                    message.id?.let { id ->
                                        viewModel.toggleReaction(id, emoji, myDid)
                                    }
                                },
                                onDismissReactions = { reactionTargetId = null },
                                onDelete = {
                                    message.id?.let { id ->
                                        viewModel.deleteMessage(id)
                                    }
                                    reactionTargetId = null
                                },
                                onHashtagClick = onHashtagClick,
                                onProfileClick = onProfileClick,
                            )
                        }
                    }
                }
            }

            // Message input (or a locked notice for locked groups)
            if (isLocked) {
                Text(
                    text = stringResource(R.string.chat_group_locked_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            } else {
            // "Replying to …" indicator above the composer.
            val replyTarget = uiState.replyTo
            if (replyTarget != null) {
                val replyName = members.firstOrNull { it.did == replyTarget.senderDid }
                    ?.let { it.displayName ?: it.handle }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (replyName != null) {
                                stringResource(R.string.messages_replying_to_name, replyName)
                            } else {
                                stringResource(R.string.messages_replying_to)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (replyTarget.isDeleted) {
                                stringResource(R.string.messages_deleted)
                            } else {
                                replyTarget.text
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            fontStyle = if (replyTarget.isDeleted) FontStyle.Italic else FontStyle.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { viewModel.cancelReply() }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.messages_reply_cancel),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = uiState.messageText,
                    onValueChange = { viewModel.updateMessageText(it) },
                    placeholder = { Text(stringResource(R.string.messages_placeholder)) },
                    modifier = Modifier.weight(1f),
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = sendMessage,
                    enabled = uiState.messageText.isNotBlank() && !uiState.isSending,
                ) {
                    if (uiState.isSending) {
                        CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.common_send),
                            tint = if (uiState.messageText.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        )
                    }
                }
            }
            }
        }
    }
}

/** Hide the soft keyboard and drop text-field focus (used after sending a message). */
private fun dismissKeyboard(
    keyboardController: SoftwareKeyboardController?,
    focusManager: FocusManager,
) {
    keyboardController?.hide()
    focusManager.clearFocus()
}

@Composable
private fun SystemMessageRow(
    message: ChatMessageOrDeleted,
    members: List<ChatMember>,
) {
    val data = message.systemData ?: return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = systemMessageText(data, members),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessageOrDeleted,
    isMine: Boolean,
    myDid: String,
    /** Speaker label shown above the bubble; null in 1:1 DMs and within a sender run. */
    senderName: String? = null,
    onSenderClick: () -> Unit = {},
    onJoinLink: (String) -> Unit = {},
    showReactionPicker: Boolean = false,
    replyRef: ChatReplyRef? = null,
    replyToSenderName: String? = null,
    isFlashing: Boolean = false,
    onFlashComplete: () -> Unit = {},
    onReply: () -> Unit = {},
    onReplyPreviewClick: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onReaction: (String) -> Unit = {},
    onReactionBadgeTap: (String) -> Unit = {},
    onDismissReactions: () -> Unit = {},
    onDelete: () -> Unit = {},
    onHashtagClick: (String) -> Unit = {},
    onProfileClick: (String) -> Unit = {},
) {
    val joinLinkEmbed = message.joinLinkEmbed
    val isDeleted = message.type?.contains("deletedMessage") == true
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val reactions = message.reactions ?: emptyList()

    // Blue highlight flash when this message is jumped to from a reply preview
    // (mirrors the desktop `kazahana-message-flash` ~0.9s pulse).
    val flash = remember { Animatable(0f) }
    LaunchedEffect(isFlashing) {
        if (isFlashing) {
            flash.snapTo(0f)
            flash.animateTo(1f, animationSpec = tween(220))
            flash.animateTo(0f, animationSpec = tween(680))
            onFlashComplete()
        }
    }
    val flashColor = Color(0xFF3884FF).copy(alpha = flash.value * 0.5f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        // Reaction picker (shown above the bubble)
        AnimatedVisibility(
            visible = showReactionPicker,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Reply,
                        contentDescription = stringResource(R.string.messages_reply),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onReply() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .size(24.dp),
                    )
                    QUICK_REACTIONS.forEach { emoji ->
                        val alreadyReacted = reactions.any { it.value == emoji && it.sender.did == myDid }
                        Text(
                            text = emoji,
                            fontSize = 24.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .then(
                                    if (alreadyReacted)
                                        Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                    else Modifier
                                )
                                .clickable { onReaction(emoji) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    if (isMine) {
                        Text(
                            text = "\uD83D\uDDD1\uFE0F",
                            fontSize = 24.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onDelete() }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Speaker label for group convos, above the bubble and tappable to the profile.
        if (senderName != null) {
            Text(
                text = senderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = screenWidth * 0.75f)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onSenderClick() }
                    .padding(start = 6.dp, end = 6.dp, bottom = 2.dp),
            )
        }

        // Message bubble
        Column(
            modifier = Modifier
                .widthIn(max = screenWidth * 0.75f)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isMine) 16.dp else 4.dp,
                        bottomEnd = if (isMine) 4.dp else 16.dp,
                    )
                )
                .background(
                    if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                // Flash overlay drawn over the resting bubble color.
                .background(flashColor)
                .combinedClickable(
                    onClick = {
                        if (showReactionPicker) onDismissReactions()
                    },
                    onLongClick = onLongPress,
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Replied-to message preview (Bluesky v1.125) — tap to jump to the original.
            if (replyRef != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onReplyPreviewClick() }
                        .padding(bottom = 4.dp)
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)),
                    )
                    Column {
                        if (replyToSenderName != null) {
                            Text(
                                text = replyToSenderName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = if (replyRef.isDeleted) {
                                stringResource(R.string.messages_deleted)
                            } else {
                                replyRef.text ?: ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontStyle = if (replyRef.isDeleted) FontStyle.Italic else FontStyle.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (isDeleted) {
                Text(
                    text = stringResource(R.string.messages_deleted),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                )
            } else {
                com.kazahana.app.ui.common.RichTextContent(
                    text = message.text ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    onHashtagClick = onHashtagClick,
                    onMentionClick = onProfileClick,
                    onLongPress = onLongPress,
                    onNonLinkClick = { if (showReactionPicker) onDismissReactions() },
                    onUrlClick = { url ->
                        val code = com.kazahana.app.data.util.ChatInviteLink.extractCode(url)
                        if (code != null) {
                            onJoinLink(code)
                            true
                        } else {
                            false
                        }
                    },
                )
            }
            if (joinLinkEmbed != null) {
                Spacer(modifier = Modifier.height(6.dp))
                com.kazahana.app.ui.messages.components.JoinLinkEmbed(
                    embed = joinLinkEmbed,
                    onJoin = onJoinLink,
                )
            }
            if (message.sentAt != null) {
                Text(
                    text = relativeTime(message.sentAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                )
            }
        }

        // Reaction badges (below the bubble)
        if (reactions.isNotEmpty()) {
            ReactionBadges(
                reactions = reactions,
                myDid = myDid,
                onTap = onReactionBadgeTap,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReactionBadges(
    reactions: List<ChatReaction>,
    myDid: String,
    onTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Group reactions by emoji
    val grouped = remember(reactions) {
        reactions.groupBy { it.value }.map { (emoji, list) ->
            Triple(emoji, list.size, list.any { it.sender.did == myDid })
        }
    }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        grouped.forEach { (emoji, count, isMine) ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onTap(emoji) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(text = emoji, fontSize = 14.sp)
                    if (count > 1) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isMine) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}
