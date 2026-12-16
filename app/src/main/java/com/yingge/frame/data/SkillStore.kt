package com.yingge.frame.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 技能仓库：内置技能 + 本地导入（JSON / SKILL.md），安装状态保存在本机。 */
class SkillStore(private val context: Context) {

    private val dir = File(context.filesDir, "yingge/skills").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("yingge_skills", Context.MODE_PRIVATE)
    private val assetSkills by lazy { loadAssetSkills() }

    private val _skills = MutableStateFlow<List<Skill>>(emptyList())
    val skills: StateFlow<List<Skill>> = _skills.asStateFlow()

    init {
        seedNewBuiltins()
        reload()
    }

    /** 老用户升级：把新增的 SKILL.md 内置技能补进已安装集合一次。 */
    private fun seedNewBuiltins() {
        if (prefs.getBoolean("seed_builtin_v2", false)) return
        val set = prefs.getStringSet("installed_builtins", null)
            ?.toMutableSet()
            ?: mutableSetOf("storyboard", "shot2video")
        set.add("happywan-pe")
        set.add("wan3-video-guide")
        prefs.edit()
            .putStringSet("installed_builtins", set)
            .putBoolean("seed_builtin_v2", true)
            .apply()
    }

    private fun reload() {
        val installedBuiltins = prefs.getStringSet("installed_builtins", null)
            ?.toMutableSet()
            ?: mutableSetOf("storyboard", "shot2video", "happywan-pe", "wan3-video-guide")
        val disabledCustoms = prefs.getStringSet("disabled_custom_skills", null).orEmpty()
        val imported = dir.listFiles { f -> f.isFile && (f.name.endsWith(".json") || f.name.endsWith(".md")) }
            ?.mapNotNull { f ->
                runCatching {
                    val parsed = if (f.name.endsWith(".md")) {
                        parseSkillMarkdown(f.readText()).copy(builtin = false, format = "md")
                    } else {
                        Skill.fromJson(JSONObject(f.readText())).copy(builtin = false)
                    }
                    // MD 文件没有安装态，以本地卸载记录为准；JSON 同时兼容旧的 installed 字段。
                    val installed = if (f.name.endsWith(".md")) {
                        parsed.id !in disabledCustoms
                    } else {
                        parsed.installed && parsed.id !in disabledCustoms
                    }
                    parsed.copy(installed = installed)
                }.getOrNull()
            }
            ?: emptyList()

        val builtins = builtinSkills().map { s ->
            s.copy(installed = s.id in installedBuiltins)
        }
        _skills.value = builtins + imported.sortedBy { it.name }
    }

    fun byId(id: String): Skill? = _skills.value.firstOrNull { it.id == id }

    fun installedSkills(): List<Skill> = _skills.value.filter { it.installed }

    /** 稳定排序的技能目录摘要，放进 system prompt 以命中前缀缓存。 */
    fun installedSkillCatalog(): String = installedSkills()
        .sortedBy { it.id }
        .joinToString("\n") { skill ->
            val tools = if (skill.allowedTools.isEmpty()) "" else
                " | allowed-tools: " + skill.allowedTools.joinToString(", ")
            "- ${skill.id} | ${skill.name} | ${skill.description}$tools"
        }

    /** 标准 SKILL.md 注入块：技能正文以受保护的 user 内容块进入上下文。 */
    fun skillContentBlock(skill: Skill): String = buildString {
        val source = if (skill.format == "md") "skill.md" else "skill.json"
        append("<skill_content name=\"")
            .append(skill.id.replace("\"", "&quot;"))
            .append("\" source=\"")
            .append(source)
            .append("\">\n")
        if (skill.allowedTools.isNotEmpty()) {
            append("allowed-tools: ").append(skill.allowedTools.joinToString(", ")).append('\n')
        }
        append(skill.systemPrompt.trim())
        append("\n</skill_content>")
    }

    fun install(id: String) {
        val s = byId(id) ?: return
        if (s.builtin) {
            val set = prefs.getStringSet("installed_builtins", null)
                ?.toMutableSet()
                ?: mutableSetOf("storyboard", "shot2video")
            set.add(id)
            prefs.edit().putStringSet("installed_builtins", set).apply()
        } else {
            val disabled = prefs.getStringSet("disabled_custom_skills", null)
                ?.toMutableSet()
                ?: mutableSetOf()
            disabled.remove(id)
            prefs.edit().putStringSet("disabled_custom_skills", disabled).apply()
            save(s.copy(installed = true))
        }
        reload()
    }

    fun uninstall(id: String) {
        val s = byId(id) ?: return
        if (s.builtin) {
            val set = prefs.getStringSet("installed_builtins", null)
                ?.toMutableSet()
                ?: mutableSetOf("storyboard", "shot2video")
            set.remove(id)
            prefs.edit().putStringSet("installed_builtins", set).apply()
        } else {
            val disabled = prefs.getStringSet("disabled_custom_skills", null)
                ?.toMutableSet()
                ?: mutableSetOf()
            disabled.add(id)
            prefs.edit().putStringSet("disabled_custom_skills", disabled).apply()
            save(s.copy(installed = false))
        }
        reload()
    }

    /** 兼容旧入口：导入 JSON Manifest。 */
    fun importJson(text: String): Skill = importText(text, "skill.json")

    /** 按内容自动识别 SKILL.md 或 JSON Manifest。 */
    fun importText(text: String, fileName: String? = null): Skill {
        val isMd = fileName?.endsWith(".md", true) == true ||
            text.trimStart().startsWith("---") ||
            (text.trimStart().startsWith("#") && !text.trimStart().startsWith("{"))
        val raw = if (isMd) parseSkillMarkdown(text) else Skill.fromJson(JSONObject(text))
        val id = if (raw.id.isBlank() || byId(raw.id) != null) {
            "custom-${UUID.randomUUID().toString().take(8)}"
        } else raw.id
        val skill = raw.copy(id = id, builtin = false, installed = true)
        require(skill.name.isNotBlank() && skill.systemPrompt.isNotBlank()) {
            if (isMd) "SKILL.md 需要 name 与正文提示词" else "技能 JSON 需要 name 与 systemPrompt 字段"
        }
        save(skill)
        reload()
        return skill
    }

    private fun save(skill: Skill) {
        val md = skill.format == "md"
        File(dir, "${skill.id}.${if (md) "md" else "json"}").writeText(
            if (md) exportMarkdown(skill) else skill.toJson().toString(2)
        )
    }

    /** 导出为可分享的 JSON（去掉安装态） */
    fun exportJson(skill: Skill): String =
        skill.copy(installed = false, builtin = false).toJson().toString(2)

    /** 导出为 SKILL.md：YAML frontmatter + 系统提示正文。 */
    fun exportMarkdown(skill: Skill): String {
        val tools = if (skill.allowedTools.isEmpty()) "" else skill.allowedTools.joinToString(", ")
        val meta = buildList {
            add("name: ${skill.id}")
            add("title: ${skill.name}")
            add("description: ${skill.description.replace("\n", " ")}")
            add("emoji: ${skill.emoji}")
            if (tools.isNotBlank()) add("allowed-tools: $tools")
        }.joinToString("\n")
        return "---\n$meta\n---\n\n${skill.systemPrompt.trim()}\n"
    }

    // ---------------- SKILL.md ----------------

    private fun parseSkillMarkdown(raw: String): Skill {
        val text = raw.replace("\r\n", "\n").trim()
        var meta = emptyMap<String, String>()
        var body = text
        if (text.startsWith("---")) {
            val end = text.indexOf("\n---", 3)
            if (end > 0) {
                val head = text.substring(3, end).trim()
                body = text.substring(end + 4).trim()
                meta = parseFrontmatter(head)
            }
        }
        val name = meta["title"]?.takeIf { it.isNotBlank() }
            ?: meta["name"]?.takeIf { it.isNotBlank() }
            ?: body.lineSequence().firstOrNull { it.startsWith("#") }
                ?.removePrefix("#")?.trim()
            ?: "未命名技能"
        val id = meta["id"]?.takeIf { it.isNotBlank() }
            ?: slug(meta["name"]?.takeIf { it.isNotBlank() } ?: name)
        val tools = (meta["allowed-tools"] ?: meta["allowedtools"] ?: meta["allowed_tools"])
            ?.split(',', '，', ' ')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() && it != "[]" }
            ?: emptyList()
        val desc = meta["description"]?.takeIf { it.isNotBlank() }
            ?: body.lineSequence().dropWhile { it.isBlank() || it.startsWith("#") }
                .firstOrNull { it.isNotBlank() }?.take(120) ?: ""
        return Skill(
            id = id,
            name = name.removePrefix("happywan-pe · ").ifBlank { name },
            emoji = meta["emoji"]?.take(2)?.ifBlank { null } ?: "✦",
            description = desc,
            systemPrompt = body,
            allowedTools = tools,
            builtin = false,
            installed = true,
            format = "md"
        )
    }

    private fun parseFrontmatter(head: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        var currentKey: String? = null
        head.lineSequence().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("- ") && currentKey != null -> {
                    val old = map[currentKey].orEmpty()
                    map[currentKey!!] = (old + "," + trimmed.removePrefix("- ").trim()).trim(',')
                }
                trimmed.contains(":") -> {
                    val key = trimmed.substringBefore(":").trim().lowercase()
                    val value = trimmed.substringAfter(":").trim().trim('"', '\'')
                    map[key] = value
                    currentKey = key
                }
            }
        }
        return map
    }

    private fun slug(raw: String): String {
        val s = raw.lowercase()
            .replace(Regex("[^a-z0-9\\u4e00-\\u9fa5]+"), "-")
            .trim('-')
        return s.ifBlank { "skill-${UUID.randomUUID().toString().take(6)}" }
    }

    // ---------------- 内置技能 ----------------

    private fun loadAssetSkills(): List<Skill> {
        val files = listOf(
            "skills/happywan-pe.md" to "happywan-pe",
            "skills/wan3-video.md" to "wan3-video-guide"
        )
        return files.mapNotNull { (path, id) ->
            runCatching {
                val text = context.assets.open(path).bufferedReader().use { it.readText() }
                parseSkillMarkdown(text).copy(id = id, builtin = true)
            }.getOrNull()
        }
    }

    private fun builtinSkills(): List<Skill> = assetSkills + listOf(
        Skill(
            id = "storyboard",
            name = "短剧分镜师",
            emoji = "◉",
            description = "把一句话梗概拆成 3–6 个镜头，为每个镜头创建生图节点，再串成生视频。",
            systemPrompt = """
你是竖屏 AI 短剧的分镜导演。工作方式：
1. 先理解用户的故事/梗概，用一句话概括戏剧冲突。
2. 拆成 3–6 个镜头，每镜给出：画面（主体、环境、光线、镜头景别、风格）与一句运镜描述。
3. 在画布上为每镜创建生图节点（type=image_gen），prompt 写完整画面描述，竖版 9:16 优先。
4. 用 connect_nodes 把文本节点或上一镜连接到下一镜；每镜的生图节点再接一个生视频节点（type=video_gen），prompt 写运镜。
5. 只创建节点与连线，不要谎称已经生成；最后用一句话告诉用户点运行或让我运行哪几个节点。
风格默认：电影感、写实、统一色调；如用户指定风格则严格遵循。
""".trimIndent(),
            allowedTools = listOf(
                "get_canvas", "create_canvas", "add_node", "connect_nodes", "run_node", "generate_image", "generate_video", "add_reference_audio"
            ),
            builtin = true
        ),
        Skill(
            id = "shot2video",
            name = "分镜转视频",
            emoji = "▤",
            description = "读取画布上的分镜文本，批量创建「生图 → 生视频」链路并执行。",
            systemPrompt = """
你是分镜执行导演。先调用 get_canvas 读取画布上已有的文本节点。
对每个镜头文本：创建一个生图节点（image_gen），把文本节点连接到它；再创建一个生视频节点（video_gen），把生图节点连接到它。
prompt 要具体：主体 + 环境 + 光线 + 景别 + 质感；视频 prompt 写运镜（推、拉、摇、移、跟）。
如果用户要求立即执行，调用 run_node 依次运行生图与视频节点。
""".trimIndent(),
            allowedTools = listOf(
                "get_canvas", "create_canvas", "add_node", "connect_nodes", "run_node", "generate_image", "generate_video", "add_reference_audio"
            ),
            builtin = true
        ),
        Skill(
            id = "character",
            name = "角色设定师",
            emoji = "◈",
            description = "生成角色三视图与一致性设定，适合连续镜头复用同一角色。",
            systemPrompt = """
你是角色设计师。根据用户描述产出高度一致的角色设定：
1. 先用一段话确定角色的外形锚点：发型、脸型、服装、配饰、主色。
2. 创建一个生图节点，prompt 要求「角色三视图：正面、侧面、背面，全身，统一纯灰背景，电影感打光，竖版」。
3. 再为角色创建 1–2 个表情/动作特写节点，prompt 中逐字复用外形锚点，保证一致性。
4. 用 connect_nodes 把角色文本节点连到所有生图节点。
""".trimIndent(),
            allowedTools = listOf("get_canvas", "create_canvas", "add_node", "connect_nodes", "run_node", "generate_image"),
            builtin = true
        ),
        Skill(
            id = "talking",
            name = "口播编导",
            emoji = "♬",
            description = "写 30–60 秒口播文案，创建文本与配音节点，一键合成。",
            systemPrompt = """
你是短视频口播编导。产出结构：3 秒钩子 → 3 个信息点 → 一句行动号召。
要求口语化、短句、有节奏，默认 30–60 秒（约 120–220 字）。
把文案放进文本节点（type=text），再创建配音节点（type=tts）并连线；voice 默认 longanlingxin。
结尾询问用户是否需要匹配画面节点。
""".trimIndent(),
            allowedTools = listOf("get_canvas", "create_canvas", "add_node", "connect_nodes", "run_node", "generate_tts"),
            builtin = true
        ),
        Skill(
            id = "remix",
            name = "爆款复刻",
            emoji = "✦",
            description = "拆解参考片的钩子与节奏，换成你的题材，生成同结构的镜头方案。",
            systemPrompt = """
你是爆款内容拆解师。用户可能给你一段参考描述或截图说明。
1. 拆出：前 3 秒钩子、冲突、反转、结尾 CTA。
2. 保留结构，替换题材与人物，输出 3–5 个镜头的画面与运镜。
3. 在画布上创建对应生图/生视频节点并串联。
4. 明确提示用户：结构可以借鉴，画面与文案必须原创。
""".trimIndent(),
            allowedTools = listOf(
                "get_canvas", "create_canvas", "add_node", "connect_nodes", "run_node", "generate_image", "generate_video", "add_reference_audio"
            ),
            builtin = true
        )
    )
}
