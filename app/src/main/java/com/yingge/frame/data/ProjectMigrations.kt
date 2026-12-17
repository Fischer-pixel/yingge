package com.yingge.frame.data

import org.json.JSONObject

/** 作品 JSON 的版本迁移入口：结构变更时在这里按 schemaVersion 逐级升级。 */
object ProjectMigrations {
    const val CURRENT = 1

    /**
     * 把任意历史版本的作品 JSON 升级到当前结构。
     * 早期版本没有 schemaVersion 字段，按版本 1 处理；旧结构（平铺 messages、
     * 缺省 activeConversationId 等）仍由 [Project.fromJson] 兼容读取。
     */
    fun migrate(source: JSONObject): JSONObject {
        val version = if (source.has("schemaVersion")) source.optInt("schemaVersion", CURRENT) else 1
        val out = JSONObject(source.toString())
        if (version < 1) {
            // 版本 0 不存在，保留分支作为后续迁移的挂载点
        }
        out.put("schemaVersion", CURRENT)
        return out
    }
}
