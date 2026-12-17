package com.yingge.frame.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectJsonTest {

    @Test
    fun roundTripKeepsNodesEdgesAndConversations() {
        val node = CanvasNode(
            type = NodeType.VIDEO_GEN,
            x = 12f,
            y = 34f,
            title = "镜头一",
            prompt = "镜头缓慢推进",
            model = "wan3.0-video",
            resolution = "1080P",
            duration = 7,
            status = NodeStatus.DONE,
            versions = listOf(
                NodeAssetVersion(mediaName = "a.mp4", model = "wan3.0-video", resolution = "1080P", duration = 7)
            )
        ).let { it.copy(activeVersionId = it.versions.first().id) }
        val conv = Conversation(
            title = "聊天",
            messages = listOf(
                ChatMessage(role = "user", content = "你好"),
                ChatMessage(role = "assistant", content = "收到")
            )
        )
        val project = Project(
            name = "测试作品",
            nodes = listOf(node),
            edges = listOf(CanvasEdge(from = node.id, to = "other")),
            conversations = listOf(conv),
            activeConversationId = conv.id,
            coverName = "a.mp4"
        )

        val json = project.toJson()
        assertEquals(ProjectMigrations.CURRENT, json.getInt("schemaVersion"))

        val back = Project.fromJson(JSONObject(json.toString()))
        assertEquals(project.name, back.name)
        assertEquals(1, back.nodes.size)
        assertEquals("镜头一", back.nodes.first().title)
        assertEquals(NodeType.VIDEO_GEN, back.nodes.first().type)
        assertEquals(7, back.nodes.first().duration)
        assertEquals("a.mp4", back.nodes.first().activeVersion?.mediaName)
        assertEquals(1, back.edges.size)
        assertEquals(conv.id, back.activeConversationId)
        assertEquals("收到", back.messages.last().content)
        assertEquals("a.mp4", back.coverName)
    }

    @Test
    fun legacyFlatMessagesBecomeConversation() {
        val legacy = JSONObject()
            .put("id", "p1")
            .put("name", "老作品")
            .put(
                "messages",
                JSONArray().put(JSONObject().put("role", "user").put("content", "旧消息"))
            )
        val project = Project.fromJson(legacy)
        assertEquals(1, project.conversations.size)
        assertEquals("旧消息", project.messages.first().content)
        assertEquals(project.messages.first().content, project.activeConversation?.title)
    }

    @Test
    fun explicitEmptyActiveConversationStaysOnNewConversation() {
        val conv = Conversation(title = "c1", messages = listOf(ChatMessage(role = "user", content = "hi")))
        val json = Project(conversations = listOf(conv), activeConversationId = null).toJson()
        val back = Project.fromJson(json)
        assertNull(back.activeConversationId)
        assertTrue(back.messages.isEmpty())
    }

    @Test
    fun legacyNodeWithMediaGetsInitialVersion() {
        val legacyNode = JSONObject().put("id", "n1").put("type", "IMAGE").put("mediaName", "a.png")
        val node = CanvasNode.fromJson(legacyNode)
        assertEquals(1, node.versions.size)
        assertEquals("a.png", node.activeVersion?.mediaName)
    }

    @Test
    fun migrateStampsSchemaVersionWithoutMutatingInput() {
        val old = JSONObject().put("id", "x")
        val migrated = ProjectMigrations.migrate(old)
        assertEquals(ProjectMigrations.CURRENT, migrated.getInt("schemaVersion"))
        assertFalse(old.has("schemaVersion"))
    }
}
