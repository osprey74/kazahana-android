package com.kazahana.app.parity

import com.kazahana.app.data.local.ModerationPref
import com.kazahana.app.data.model.ContentLabel
import com.kazahana.app.data.model.ProfileLinkView
import com.kazahana.app.ui.common.ModerationSettings
import com.kazahana.app.ui.profile.blueskyProfileUrl
import com.kazahana.app.ui.profile.buildProfileLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Display rules for `app.bsky.actor.link`, mirroring social-app's own checks. */
class ProfileLinksTest {

    private val settings = ModerationSettings()

    private fun link(
        url: String,
        title: String? = null,
        labels: List<ContentLabel> = emptyList(),
    ) = ProfileLinkView(uri = "at://did/app.bsky.actor.link/$url", url = url, title = title, labels = labels)

    @Test
    fun `keeps https links and falls back to the host as the label`() {
        val links = buildProfileLinks(listOf(link("https://example.com/path")), settings)
        assertEquals(1, links.size)
        assertEquals("example.com", links[0].label)
    }

    @Test
    fun `drops www from the host fallback and uses the title when present`() {
        val links = buildProfileLinks(
            listOf(link("https://www.example.com/", title = "  My site  ")),
            settings,
        )
        assertEquals("My site", links[0].label)
    }

    @Test
    fun `rejects http, shorteners and duplicates`() {
        val links = buildProfileLinks(
            listOf(
                link("http://example.com"),
                link("https://bit.ly/abc"),
                link("https://go.bit.ly/abc"),
                link("https://example.org"),
                link("https://example.org"),
            ),
            settings,
        )
        assertEquals(listOf("https://example.org"), links.map { it.url })
    }

    @Test
    fun `hides links a label would blur`() {
        val labelled = link(
            "https://example.com",
            labels = listOf(ContentLabel(labelValue = "porn")),
        )
        val hidden = buildProfileLinks(listOf(labelled), ModerationSettings(adultContentEnabled = false))
        assertTrue(hidden.isEmpty())

        val shown = buildProfileLinks(
            listOf(labelled),
            ModerationSettings(adultContentEnabled = true, pornPref = ModerationPref.SHOW),
        )
        assertEquals(1, shown.size)
    }

    @Test
    fun `caps the list at ten links`() {
        val many = (1..15).map { link("https://example$it.com") }
        assertEquals(10, buildProfileLinks(many, settings).size)
    }

    @Test
    fun `truncates a long title to thirty graphemes`() {
        val title = "あ".repeat(40)
        val links = buildProfileLinks(listOf(link("https://example.com", title = title)), settings)
        assertEquals(30, links[0].label.length)
    }

    @Test
    fun `web profile url uses the did for invalid handles`() {
        assertEquals("https://bsky.app/profile/alice.bsky.social", blueskyProfileUrl("alice.bsky.social", "did:plc:x"))
        assertEquals("https://bsky.app/profile/did:plc:x", blueskyProfileUrl("handle.invalid", "did:plc:x"))
    }
}
