package com.yingge.frame

import android.app.Application
import com.yingge.frame.agent.AgentSession
import com.yingge.frame.agent.DeviceEnvironment
import com.yingge.frame.agent.VoiceInputManager
import com.yingge.frame.data.AssetRepository
import com.yingge.frame.data.ProjectRepository
import com.yingge.frame.data.ProjectStore
import com.yingge.frame.data.SettingsStore
import com.yingge.frame.data.SkillStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FrameApp : Application() {

    lateinit var settings: SettingsStore
        private set
    lateinit var store: ProjectStore
        private set
    lateinit var skills: SkillStore
        private set
    lateinit var assets: AssetRepository
        private set
    lateinit var repo: ProjectRepository
        private set
    lateinit var voice: VoiceInputManager
        private set
    lateinit var agent: AgentSession
        private set

    val appScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        store = ProjectStore(this)
        skills = SkillStore(this)
        assets = AssetRepository(store, appScope)
        repo = ProjectRepository(this, store, settings, appScope, assets)
        voice = VoiceInputManager(this, settings)
        agent = AgentSession(repo, settings, skills, DeviceEnvironment(this), appScope)
    }
}
