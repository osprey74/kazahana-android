package com.kazahana.app.ui.profile

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.kazahana.app.data.model.ProfileLinkView
import com.kazahana.app.ui.common.LocalModerationSettings
import com.kazahana.app.ui.common.ModerationSettings
import com.kazahana.app.ui.common.checkModeration
import java.net.URI
import java.text.BreakIterator

/**
 * Profile links (`app.bsky.actor.link`), display only.
 *
 * The AppView returns them on `profileViewDetailed.links` in display order. Links are
 * added and edited in the official client; kazahana only shows them.
 *
 * The filtering rules mirror social-app `src/features/profileLinks/record.ts`
 * (MIT, Copyright Bluesky Social PBC): the AppView applies the same rules, but any
 * client can write link records, so the client checks again.
 */
private const val MAX_PROFILE_LINKS = 10
private const val MAX_TITLE_LENGTH = 30

/**
 * General-purpose URL shorteners, which hide where a link goes.
 * Copied from social-app `src/features/profileLinks/providers.ts`.
 */
private val SHORTENER_DOMAINS = setOf(
    "aceimg.in", "acel.me", "adf.ly", "bit.ly", "bitly.com", "bl.ink", "buff.ly",
    "clck.ru", "cutt.ly", "fc-lc.xyz", "goo.gl", "goto.now", "is.gd", "link2.fm",
    "ln.run", "lnk.ua", "lnkd.in", "n9.cl", "onlylinks.cc", "ow.ly", "psee.io",
    "rb.gy", "rebrand.ly", "rg.by", "s.id", "short.do", "short.gy", "shorten.as",
    "shorten.ee", "shorten.is", "shorten.so", "shorten.tv", "shorten.world",
    "shorter.me", "shortn.icu", "shorturl.at", "shorturl.lt", "shorturl.ly",
    "slicedrve.in", "slnt.to", "smarturl.lt", "smarturl.my", "sprl.me", "sw.run",
    "t.co", "t.ly", "tiny.cc", "tinyurl.com", "urlr.me", "v.gd", "vdey.in",
    "videy.at", "videy.lt", "videy.my", "x.gd", "zig.ht",
)

/** A profile link that passed the display rules. */
data class ProfileLink(
    val uri: String,
    val url: String,
    /** Title, or the destination's host when the link has none. */
    val label: String,
    val iconUrl: String?,
)

private fun isShortenerHost(host: String): Boolean =
    SHORTENER_DOMAINS.any { host == it || host.endsWith(".$it") }

/** Cuts by grapheme cluster, so an emoji is never split in half. */
private fun truncateTitle(title: String): String {
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(title)
    var count = 0
    var index = iterator.first()
    while (index != BreakIterator.DONE) {
        if (count == MAX_TITLE_LENGTH) return title.substring(0, index).trim()
        index = iterator.next()
        count++
    }
    return title
}

/**
 * A link button cannot show a warning, so a label that would blur the link hides it
 * instead (same as social-app `moderateProfileLink`).
 */
private fun isHiddenByLabels(view: ProfileLinkView, settings: ModerationSettings): Boolean {
    if (view.labels.isEmpty()) return false
    val decision = checkModeration(view.labels, settings)
    return decision.shouldHide || decision.shouldWarn
}

fun buildProfileLinks(
    views: List<ProfileLinkView>,
    settings: ModerationSettings,
): List<ProfileLink> {
    val links = mutableListOf<ProfileLink>()
    val seen = mutableSetOf<String>()
    for (view in views) {
        if (links.size >= MAX_PROFILE_LINKS) break
        val parsed = try {
            URI(view.url)
        } catch (e: Exception) {
            continue
        }
        // Only https: plain http can be tampered with on the way.
        if (!parsed.scheme.equals("https", ignoreCase = true)) continue
        val host = parsed.host?.lowercase() ?: continue
        if (isShortenerHost(host) || !seen.add(view.url)) continue
        if (isHiddenByLabels(view, settings)) continue

        val title = view.title?.trim()?.takeIf { it.isNotEmpty() }?.let { truncateTitle(it) }
        links.add(
            ProfileLink(
                uri = view.uri,
                url = view.url,
                label = title ?: host.removePrefix("www."),
                iconUrl = view.icon,
            ),
        )
    }
    return links
}

/**
 * Link pills shown under the bio. The supported-site logos of the official client are
 * not bundled; every link uses the favicon the AppView returns, with a generic link
 * icon as the fallback.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ProfileLinksRow(
    links: List<ProfileLinkView>,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalModerationSettings.current
    val visible = remember(links, settings) { buildProfileLinks(links, settings) }
    if (visible.isEmpty()) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        visible.forEach { link ->
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
                modifier = Modifier.clickable { onLinkClick(link.url) },
            ) {
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    if (link.iconUrl != null) {
                        AsyncImage(
                            model = link.iconUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                    } else {
                        Icon(
                            Icons.Outlined.Link,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                    Text(
                        text = link.label,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * The profile's page on the official web client. `handle.invalid` accounts have no
 * usable handle, so the DID is used instead.
 */
fun blueskyProfileUrl(handle: String, did: String): String {
    val id = if (handle.isBlank() || handle == "handle.invalid") did else handle.removePrefix("@")
    return "https://bsky.app/profile/$id"
}
