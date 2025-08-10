package dev.sebastiano.rebaser.settings

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.toNioPathOrNull
import git4idea.GitRemoteBranch
import git4idea.repo.GitRemote
import git4idea.repo.GitRepository
import java.nio.file.Paths
import kotlin.io.path.isSameFileAs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Service(Service.Level.PROJECT)
@State(name = "RebaserSettings", storages = [Storage("rebaser.xml")])
internal class RebaserSettings : SimplePersistentStateComponent<RebaserSettings.State>(State()) {

    var repoSettings: ImmutableList<RepoSettings>
        get() = state.repoSettings.toImmutableList()
        set(value) {
            state.repoSettings = value.toMutableList()
        }

    fun getSettingsOrNull(repository: GitRepository) =
        state.repoSettings.find {
            val rootPath = Paths.get(it.requirePath)
            repository.root.path.toNioPathOrNull()?.isSameFileAs(rootPath) == true
        }

    class RepoSettings() : BaseState() {
        constructor(
            repo: GitRepository,
            remote: GitRemote,
            branch: GitRemoteBranch,
            enabled: Boolean,
        ) : this() {
            path = repo.root.path
            this.remote = remote.name
            this.branch = branch.nameForRemoteOperations
            this.enabled = enabled
        }

        var path by string()
        var remote by string()
        var branch by string()
        var enabled by property(false)

        val requirePath
            get() = requireNotNull(path) { "RootPath is null" }

        val requireBranch
            get() = requireNotNull(branch) { "Branch name is null" }

        val requireRemote
            get() = requireNotNull(remote) { "Remote name is null" }

        val isValid
            get() = path != null && remote != null && branch != null
    }

    class State : BaseState() {
        var repoSettings by list<RepoSettings>()
    }

    companion object {
        fun getInstance(project: Project): RebaserSettings = project.service()
    }
}
