package com.kazahana.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileViewDetailed(
    val did: String,
    val handle: String,
    val displayName: String? = null,
    val description: String? = null,
    val avatar: String? = null,
    val banner: String? = null,
    val followsCount: Int? = null,
    val followersCount: Int? = null,
    val postsCount: Int? = null,
    val indexedAt: String? = null,
    val viewer: ProfileViewerState? = null,
    val labels: List<ContentLabel> = emptyList(),
    val createdAt: String? = null,
    val pinnedPost: PinnedPost? = null,
    val verification: VerificationState? = null,
    /** Free-form pronouns (max 20 graphemes), app.bsky.actor.profile#pronouns. */
    val pronouns: String? = null,
    /** Profile links (app.bsky.actor.link), in display order. Display only. */
    val links: List<ProfileLinkView> = emptyList(),
)

/**
 * app.bsky.actor.defs#profileLinkView — an external link shown on a profile.
 * Written as a separate `app.bsky.actor.link` record and returned by getProfile.
 * kazahana only displays them; editing is done in the official client.
 */
@Serializable
data class ProfileLinkView(
    val uri: String,
    val cid: String? = null,
    val url: String,
    val title: String? = null,
    val icon: String? = null,
    val labels: List<ContentLabel> = emptyList(),
)

@Serializable
data class PinnedPost(
    val uri: String,
)

@Serializable
data class ProfileViewerState(
    val muted: Boolean? = null,
    val blockedBy: Boolean? = null,
    val blocking: String? = null,
    val following: String? = null,
    val followedBy: String? = null,
)

@Serializable
data class AuthorFeedResponse(
    val feed: List<FeedViewPost> = emptyList(),
    val cursor: String? = null,
)
