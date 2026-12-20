package com.kazahana.app.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.GTranslate
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.rememberCoroutineScope
import com.kazahana.app.data.util.MediaSaver
import com.kazahana.app.data.util.PostImageRenderer
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.kazahana.app.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kazahana.app.data.model.EmbedViewRecord
import com.kazahana.app.data.model.FeedViewPost
import com.kazahana.app.data.model.PostRecord
import com.kazahana.app.ui.common.AvatarImage
import com.kazahana.app.ui.common.BotBadge
import com.kazahana.app.ui.common.isBotAccount
import com.kazahana.app.ui.common.VerificationBadge
import com.kazahana.app.data.bsaf.BsafService
import com.kazahana.app.data.model.BsafDuplicateInfo
import com.kazahana.app.data.model.BsafParsedTags
import com.kazahana.app.ui.common.ModerationDecision
import com.kazahana.app.ui.common.relativeTime
import com.kazahana.app.data.AppJson
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.decodeFromJsonElement
private val RepostGreen = androidx.compose.ui.graphics.Color(0xFF00BA7C)
private val bsafService = BsafService()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostCard(
    feedPost: FeedViewPost,
    onClick: (postUri: String) -> Unit = {},
    onAuthorClick: (did: String) -> Unit = {},
    onReply: (postUri: String, postCid: String) -> Unit = { _, _ -> },
    onLike: (postUri: String, postCid: String, currentLikeUri: String?) -> Unit = { _, _, _ -> },
    onRepost: (postUri: String, postCid: String, currentRepostUri: String?) -> Unit = { _, _, _ -> },
    onBookmark: (postUri: String, postCid: String, currentBookmarkUri: String?) -> Unit = { _, _, _ -> },
    onHidePost: ((postUri: String) -> Unit)? = null,
    onMuteThread: ((postUri: String, mute: Boolean) -> Unit)? = null,
    onReportPost: ((postUri: String, postCid: String) -> Unit)? = null,
    onReportUser: ((authorDid: String) -> Unit)? = null,
    onMuteUser: ((authorDid: String, authorHandle: String) -> Unit)? = null,
    onBlockUser: ((authorDid: String, authorHandle: String) -> Unit)? = null,
    onQuote: ((postUri: String, postCid: String, authorHandle: String, authorDisplayName: String, postText: String) -> Unit)? = null,
    onViewQuotes: ((postUri: String) -> Unit)? = null,
    onHashtagClick: ((String) -> Unit)? = null,
    onMentionClick: ((String) -> Unit)? = null,
    onSaveMedia: ((images: List<String>, videoUrl: String?, videoThumbnail: String?) -> Unit)? = null,
    isOwnPost: Boolean = false,
    moderationDecision: ModerationDecision = ModerationDecision(),
    bsafTags: BsafParsedTags? = null,
    bsafDuplicate: BsafDuplicateInfo? = null,
    modifier: Modifier = Modifier,
) {
    val post = feedPost.post
    val record = remember(post.record) {
        try {
            AppJson.decodeFromJsonElement<PostRecord>(post.record)
        } catch (_: Exception) {
            null
        }
    }

    val imageContext = LocalContext.current
    val imageScope = rememberCoroutineScope()
    val imageIsDark = isSystemInDarkTheme()
    // Media that moderation hides or blurs is left out of the rendered card.
    val imageIncludesMedia = !moderationDecision.shouldHide && !moderationDecision.shouldWarn
    val quotedForImage = remember(post.embed?.quotedRecord) {
        post.embed?.quotedRecord?.let {
            try {
                AppJson.decodeFromJsonElement<EmbedViewRecord>(it)
            } catch (_: Exception) {
                null
            }
        }
    }

    /** Renders the card, then hands it to [onReady]; shows the failure toast otherwise. */
    fun renderPostImage(onReady: suspend (android.graphics.Bitmap) -> Boolean) {
        imageScope.launch {
            val bitmap = PostImageRenderer.render(
                post = post,
                record = record,
                quoted = quotedForImage,
                includeMedia = imageIncludesMedia,
                dark = imageIsDark,
            )
            val ok = bitmap != null && onReady(bitmap)
            if (!ok) {
                Toast.makeText(
                    imageContext,
                    imageContext.getString(R.string.post_image_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val severityColor = remember(bsafTags) {
        bsafTags?.let { bsafService.severityBorderColor(it.value) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (severityColor != null) {
                    Modifier.drawBehind {
                        drawRect(
                            color = severityColor,
                            topLeft = Offset.Zero,
                            size = Size(8.dp.toPx(), size.height),
                        )
                    }
                } else Modifier
            ),
    ) {
        // Repost indicator
        if (feedPost.reason?.type?.contains("reasonRepost") == true) {
            Text(
                text = "⟳ ${feedPost.reason.by?.displayName ?: feedPost.reason.by?.handle ?: ""} reposted",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 58.dp, top = 8.dp),
            )
        }

        // Clickable content area — text is always visible, moderation applies to media only
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick(post.uri) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            AvatarImage(url = post.author.avatar, onClick = { onAuthorClick(post.author.did) })

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                // Author line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = post.author.displayName ?: post.author.handle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    VerificationBadge(
                        verification = post.author.verification,
                        size = 14.dp,
                        modifier = Modifier.padding(start = 3.dp),
                    )
                    if (isBotAccount(post.author.did, post.author.labels)) {
                        Spacer(modifier = Modifier.width(3.dp))
                        BotBadge(size = 14.sp)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "@${post.author.handle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = relativeTime(post.indexedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    )
                    // OP thread position (e.g. 2/3) for contiguous same-author threads
                    val opThread = feedPost.opThreadNumbering
                    if (opThread != null) {
                        val opThreadDescription = stringResource(
                            R.string.post_op_thread, opThread.index, opThread.count,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.semantics {
                                contentDescription = opThreadDescription
                            },
                        ) {
                            Icon(
                                Icons.Outlined.FormatListNumbered,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            )
                            Text(
                                text = "${opThread.index}/${opThread.count}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            )
                        }
                    }
                }

                // Reply indicator
                if (feedPost.reply != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        )
                        val parentHandle = feedPost.reply.parentPost?.author?.handle
                        Text(
                            text = if (parentHandle != null) {
                                stringResource(R.string.post_reply_to, parentHandle)
                            } else {
                                stringResource(R.string.post_reply)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        )
                    }
                }

                // Langs & via row
                if (record != null && (record.langs.isNotEmpty() || record.via != null)) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (record.langs.isNotEmpty()) {
                            Text(
                                text = record.langs.joinToString(", "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        RoundedCornerShape(4.dp),
                                    )
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        if (record.via != null) {
                            Text(
                                text = "via ${record.via}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            )
                        }
                    }
                }

                // Post text (always visible)
                if (record != null && record.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    com.kazahana.app.ui.common.RichTextContent(
                        text = record.text,
                        facets = record.facets.ifEmpty { null },
                        style = MaterialTheme.typography.bodyLarge,
                        onHashtagClick = onHashtagClick,
                        onMentionClick = onMentionClick,
                        onNonLinkClick = { onClick(post.uri) },
                    )
                }

                // Image grid — moderation applied here
                // Handle top-level + recordWithMedia images, both embed.images and embed.gallery
                val images = post.embed?.displayImages ?: post.embed?.media?.displayImages
                if (!images.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!moderationDecision.shouldHide) {
                        ImageGrid(
                            images = images,
                            moderationDecision = moderationDecision,
                        )
                    }
                    // shouldHide → images completely hidden
                }

                // Video player — moderation applied here too.
                // displayVideo also covers recordWithMedia (quote post + video).
                val video = post.embed?.displayVideo
                if (video != null && !moderationDecision.shouldHide) {
                    Spacer(modifier = Modifier.height(8.dp))
                    VideoEmbed(video = video, moderationDecision = moderationDecision)
                }

                // Link card (no moderation needed)
                val external = post.embed?.external ?: post.embed?.media?.external
                if (external != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinkCard(external = external)
                }

                // Quote post (embedded record) — handles both app.bsky.embed.record#view
                // and app.bsky.embed.recordWithMedia#view via PostEmbedView.quotedRecord
                val quotedRecordJson = post.embed?.quotedRecord
                if (quotedRecordJson != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    QuoteCard(
                        recordJson = quotedRecordJson,
                        onClick = onClick,
                    )
                }

                // BSAF tag badges (iOS: monospaced 11pt, secondary, with Divider)
                if (bsafTags != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        buildList {
                            add("bsaf:${bsafTags.version}")
                            if (bsafTags.type.isNotEmpty()) add("type:${bsafTags.type}")
                            if (bsafTags.value.isNotEmpty()) add("value:${bsafTags.value}")
                            if (bsafTags.time.isNotEmpty()) add("time:${bsafTags.time}")
                            if (bsafTags.target.isNotEmpty()) add("target:${bsafTags.target}")
                            if (bsafTags.source.isNotEmpty()) add("source:${bsafTags.source}")
                        }.forEach { tag ->
                            Text(
                                text = tag,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        RoundedCornerShape(4.dp),
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                // BSAF duplicate indicator (iOS: 11pt, doc.on.doc icon + text)
                if (bsafDuplicate != null && bsafDuplicate.duplicateHandles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        )
                        Text(
                            text = stringResource(
                                R.string.bsaf_duplicate_indicator,
                                bsafDuplicate.duplicateHandles.size,
                            ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }

        // Action bar
        ActionBar(
            replyCount = post.replyCount ?: 0,
            repostCount = post.repostCount ?: 0,
            likeCount = post.likeCount ?: 0,
            quoteCount = post.quoteCount ?: 0,
            isLiked = post.viewer?.like != null,
            isReposted = post.viewer?.repost != null,
            isBookmarked = post.viewer?.bookmark != null,
            quoteDisabled = post.viewer?.embeddingDisabled == true,
            postText = record?.text ?: "",
            postUri = post.uri,
            postCid = post.cid,
            authorDid = post.author.did,
            authorHandle = post.author.handle,
            authorDisplayName = post.author.displayName ?: "",
            isOwnPost = isOwnPost,
            threadMuted = post.viewer?.threadMuted == true,
            onReply = { onReply(post.uri, post.cid) },
            onLike = { onLike(post.uri, post.cid, post.viewer?.like) },
            onRepost = { onRepost(post.uri, post.cid, post.viewer?.repost) },
            onBookmark = { onBookmark(post.uri, post.cid, post.viewer?.bookmark) },
            onQuote = if (onQuote != null) {
                {
                    onQuote(
                        post.uri, post.cid,
                        post.author.handle,
                        post.author.displayName ?: "",
                        record?.text ?: "",
                    )
                }
            } else null,
            onViewQuotes = if (onViewQuotes != null) {
                { onViewQuotes(post.uri) }
            } else null,
            onHidePost = onHidePost,
            onMuteThread = onMuteThread,
            onReportPost = onReportPost,
            onReportUser = onReportUser,
            onMuteUser = onMuteUser,
            onBlockUser = onBlockUser,
            hasMedia = !post.embed?.displayImages.isNullOrEmpty() || post.embed?.displayVideo != null ||
                !post.embed?.media?.displayImages.isNullOrEmpty(),
            onSaveMedia = if (onSaveMedia != null) {
                {
                    val imageUrls = (post.embed?.displayImages ?: post.embed?.media?.displayImages)
                        ?.map { it.fullsize } ?: emptyList()
                    val savedVideo = post.embed?.displayVideo
                    onSaveMedia(imageUrls, savedVideo?.playlist, savedVideo?.thumbnail)
                }
            } else null,
            onSaveAsImage = {
                renderPostImage { bitmap ->
                    val saved = MediaSaver.saveBitmap(imageContext, bitmap)
                    if (saved) {
                        Toast.makeText(
                            imageContext,
                            imageContext.getString(R.string.post_image_saved),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    saved
                }
            },
            onCopyAsImage = {
                renderPostImage { bitmap ->
                    val uri = PostImageRenderer.cacheAsSharableFile(imageContext, bitmap)
                    if (uri != null) {
                        val clipboard = imageContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newUri(imageContext.contentResolver, "kazahana", uri),
                        )
                        Toast.makeText(
                            imageContext,
                            imageContext.getString(R.string.post_image_copied),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    uri != null
                }
            },
            modifier = Modifier.padding(start = 66.dp, end = 16.dp, bottom = 8.dp),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    }
}

/**
 * Video embed with its ALT text below the player. Shared by the post body and the
 * quote card so every surface renders `app.bsky.embed.video#view.alt` the same way.
 */
@Composable
private fun VideoEmbed(
    video: com.kazahana.app.data.model.VideoEmbedView,
    moderationDecision: ModerationDecision = ModerationDecision(),
) {
    val player = @Composable {
        com.kazahana.app.ui.common.VideoPlayer(
            hlsUrl = video.playlist,
            thumbnailUrl = video.thumbnail,
            aspectRatio = video.aspectRatio,
            alt = video.alt,
        )
    }
    if (moderationDecision.shouldWarn) {
        com.kazahana.app.ui.common.ModerationWarnOverlay(decision = moderationDecision) {
            player()
        }
    } else {
        player()
    }
    val alt = video.alt
    if (!alt.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = truncateAlt(alt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuoteCard(
    recordJson: kotlinx.serialization.json.JsonElement,
    onClick: (postUri: String) -> Unit,
) {
    val viewRecord = remember(recordJson) {
        try {
            AppJson.decodeFromJsonElement<EmbedViewRecord>(recordJson)
        } catch (_: Exception) {
            null
        }
    }
    val quotedRecord = remember(viewRecord?.value) {
        viewRecord?.value?.let {
            try {
                AppJson.decodeFromJsonElement<PostRecord>(it)
            } catch (_: Exception) {
                null
            }
        }
    }

    if (viewRecord == null || viewRecord.author == null) return

    val quotedImages = viewRecord.embeds.firstNotNullOfOrNull { it.displayImages }
    val quotedVideo = viewRecord.embeds.firstNotNullOfOrNull { it.displayVideo }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                shape = RoundedCornerShape(12.dp),
            )
            .clickable { onClick(viewRecord.uri) }
            .padding(10.dp),
    ) {
        // Author line
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (viewRecord.author.avatar != null) {
                AvatarImage(url = viewRecord.author.avatar, size = 16.dp)
            }
            Text(
                text = viewRecord.author.displayName ?: viewRecord.author.handle,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = "@${viewRecord.author.handle}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Quoted text
        if (quotedRecord != null && quotedRecord.text.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = quotedRecord.text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Quoted images (compact thumbnails)
        if (!quotedImages.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            ImageGrid(images = quotedImages)
        }

        // Quoted video — previously dropped, so a quote of a video-only post
        // rendered as text alone.
        if (quotedVideo != null) {
            Spacer(modifier = Modifier.height(6.dp))
            VideoEmbed(video = quotedVideo)
        }
    }
}

@Composable
private fun ActionBar(
    replyCount: Int,
    repostCount: Int,
    likeCount: Int,
    quoteCount: Int = 0,
    isLiked: Boolean,
    isReposted: Boolean,
    isBookmarked: Boolean,
    quoteDisabled: Boolean = false,
    postText: String = "",
    postUri: String = "",
    postCid: String = "",
    authorDid: String = "",
    authorHandle: String = "",
    authorDisplayName: String = "",
    isOwnPost: Boolean = false,
    threadMuted: Boolean = false,
    onReply: () -> Unit,
    onLike: () -> Unit,
    onRepost: () -> Unit,
    onBookmark: () -> Unit,
    onQuote: (() -> Unit)? = null,
    onViewQuotes: (() -> Unit)? = null,
    onHidePost: ((postUri: String) -> Unit)? = null,
    onMuteThread: ((postUri: String, mute: Boolean) -> Unit)? = null,
    onReportPost: ((postUri: String, postCid: String) -> Unit)? = null,
    onReportUser: ((authorDid: String) -> Unit)? = null,
    onMuteUser: ((authorDid: String, authorHandle: String) -> Unit)? = null,
    onBlockUser: ((authorDid: String, authorHandle: String) -> Unit)? = null,
    hasMedia: Boolean = false,
    onSaveMedia: (() -> Unit)? = null,
    onSaveAsImage: (() -> Unit)? = null,
    onCopyAsImage: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var showQuoteMenu by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        ActionItem(
            icon = Icons.Outlined.ChatBubbleOutline,
            activeIcon = Icons.Outlined.ChatBubbleOutline,
            count = replyCount,
            isActive = false,
            onClick = onReply,
        )
        ActionItem(
            icon = Icons.Outlined.Repeat,
            activeIcon = Icons.Filled.Repeat,
            count = repostCount,
            isActive = isReposted,
            activeColor = RepostGreen,
            onClick = onRepost,
        )
        ActionItem(
            icon = Icons.Outlined.FavoriteBorder,
            activeIcon = Icons.Filled.Favorite,
            count = likeCount,
            isActive = isLiked,
            activeColor = MaterialTheme.colorScheme.error,
            onClick = onLike,
        )
        // Quote button with dropdown
        Box {
            ActionItem(
                icon = Icons.Filled.FormatQuote,
                activeIcon = Icons.Filled.FormatQuote,
                count = quoteCount,
                isActive = false,
                onClick = { showQuoteMenu = true },
            )
            DropdownMenu(
                expanded = showQuoteMenu,
                onDismissRequest = { showQuoteMenu = false },
            ) {
                if (!quoteDisabled && onQuote != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_quote_post)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showQuoteMenu = false
                            onQuote()
                        },
                    )
                }
                if (onViewQuotes != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_view_quotes)) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.FormatQuote,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showQuoteMenu = false
                            onViewQuotes()
                        },
                    )
                }
            }
        }
        ActionItem(
            icon = Icons.Outlined.BookmarkBorder,
            activeIcon = Icons.Filled.Bookmark,
            count = 0,
            isActive = isBookmarked,
            activeColor = MaterialTheme.colorScheme.primary,
            onClick = onBookmark,
        )

        Spacer(modifier = Modifier.weight(1f))

        // More menu
        Box {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(18.dp)
                    .clickable { showMenu = true },
            )
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                // Copy link
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.post_copy_link)) },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onClick = {
                        showMenu = false
                        val rkey = postUri.substringAfterLast("/")
                        val url = "https://bsky.app/profile/$authorHandle/post/$rkey"
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.clipboard_post_link), url))
                        Toast.makeText(context, context.getString(R.string.post_link_copied), Toast.LENGTH_SHORT).show()
                    },
                )
                // Translate
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.post_translate)) },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.GTranslate,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onClick = {
                        showMenu = false
                        if (postText.isNotEmpty()) {
                            val encoded = Uri.encode(postText)
                            val lang = java.util.Locale.getDefault().language
                            val url = "https://translate.google.com/?sl=auto&tl=$lang&text=$encoded&op=translate"
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                )
                // Save media
                if (hasMedia && onSaveMedia != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_save_media)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.SaveAlt,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showMenu = false
                            onSaveMedia()
                        },
                    )
                }
                // Save / copy the post itself as a PNG card
                if (onSaveAsImage != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_save_as_image)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Image,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showMenu = false
                            onSaveAsImage()
                        },
                    )
                }
                if (onCopyAsImage != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_copy_as_image)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showMenu = false
                            onCopyAsImage()
                        },
                    )
                }
                HorizontalDivider()
                // Hide post (only for other users' posts)
                if (onHidePost != null && !isOwnPost) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_hide)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showMenu = false
                            onHidePost(postUri)
                        },
                    )
                }
                // Report post
                if (onReportPost != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_report_post)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Flag,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            showMenu = false
                            onReportPost(postUri, postCid)
                        },
                    )
                }
                // Mute thread notifications
                if (onMuteThread != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (threadMuted) R.string.post_unmute_thread
                                    else R.string.post_mute_thread
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (threadMuted) Icons.Outlined.Notifications
                                else Icons.Outlined.NotificationsOff,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showMenu = false
                            onMuteThread(postUri, !threadMuted)
                        },
                    )
                }
                // Separator before user actions
                if (!isOwnPost && (onMuteUser != null || onBlockUser != null || onReportUser != null)) {
                    HorizontalDivider()
                }
                // Mute user (only for other users' posts)
                if (onMuteUser != null && !isOwnPost) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_mute_user)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.VolumeOff,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showMenu = false
                            onMuteUser(authorDid, authorHandle)
                        },
                    )
                }
                // Block user (only for other users' posts)
                if (onBlockUser != null && !isOwnPost) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_block_user)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Block,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            showMenu = false
                            onBlockUser(authorDid, authorHandle)
                        },
                    )
                }
                // Report user (only for other users' posts)
                if (onReportUser != null && !isOwnPost) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.post_report_user)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Flag,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            showMenu = false
                            onReportUser(authorDid)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    isActive: Boolean,
    activeColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    val tint = if (isActive) activeColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clickable { onClick() }
            .padding(4.dp),
    ) {
        Icon(
            imageVector = if (isActive) activeIcon else icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = tint,
            )
        }
    }
}
