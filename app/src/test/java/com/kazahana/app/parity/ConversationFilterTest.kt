package com.kazahana.app.parity

import com.kazahana.app.data.AppJson
import com.kazahana.app.data.model.ChatMember
import com.kazahana.app.data.model.ConvoView
import com.kazahana.app.ui.messages.filterConversations
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Test

/** Filtering for the conversation-list search box. */
class ConversationFilterTest {

    private val myDid = "did:plc:me"

    private fun groupKind(name: String): JsonElement = AppJson.parseToJsonElement(
        """{"${'$'}type":"chat.bsky.convo.defs#groupConvo","name":"$name","memberCount":3}""",
    )

    private fun direct(id: String, handle: String, displayName: String?) = ConvoView(
        id = id,
        members = listOf(
            ChatMember(did = myDid, handle = "me.bsky.social", displayName = "Me"),
            ChatMember(did = "did:plc:$id", handle = handle, displayName = displayName),
        ),
    )

    private fun group(id: String, name: String) = ConvoView(
        id = id,
        members = listOf(ChatMember(did = myDid, handle = "me.bsky.social")),
        kind = groupKind(name),
    )

    private val conversations = listOf(
        direct("a", "alice.bsky.social", "Alice"),
        direct("b", "bob.example.com", null),
        group("g", "Garden club"),
    )

    @Test
    fun `an empty query keeps every conversation`() {
        assertEquals(conversations, filterConversations(conversations, "   ", myDid))
    }

    @Test
    fun `matches display name, handle and group name case-insensitively`() {
        assertEquals(listOf("a"), filterConversations(conversations, "ALI", myDid).map { it.id })
        assertEquals(listOf("b"), filterConversations(conversations, "example.com", myDid).map { it.id })
        assertEquals(listOf("g"), filterConversations(conversations, "garden", myDid).map { it.id })
    }

    @Test
    fun `ignores a leading at sign`() {
        assertEquals(listOf("a"), filterConversations(conversations, "@alice", myDid).map { it.id })
    }

    @Test
    fun `never matches on your own name`() {
        assertEquals(emptyList<String>(), filterConversations(conversations, "me.bsky.social", myDid).map { it.id })
    }
}
