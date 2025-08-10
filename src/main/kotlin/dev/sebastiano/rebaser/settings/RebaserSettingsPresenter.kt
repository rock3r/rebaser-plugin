package dev.sebastiano.rebaser.settings

import com.intellij.openapi.Disposable
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import dev.sebastiano.rebaser.settings.RepositoryModel.Configurable
import dev.sebastiano.rebaser.settings.RepositoryModel.NonConfigurable
import git4idea.repo.GitRepositoryManager
import java.nio.file.Paths
import kotlin.io.path.isSameFileAs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal class RebaserSettingsPresenter(private val project: Project) : Disposable {
    private val logger = thisLogger()
    private val scope = CoroutineScope(SupervisorJob())

    private val isModified = MutableStateFlow(false)
    private val initialSettings: ImmutableList<RepositoryViewModel>

    private val _repoSettings: MutableStateFlow<ImmutableList<RepositoryViewModel>>
    val repoSettings: StateFlow<ImmutableList<RepositoryViewModel>>

    init {
        logger.info("Initializing RebaserSettingsPresenter...")
        val knownRepos =
            GitRepositoryManager.getInstance(project).repositories.map { RepositoryModel.from(it) }
        logger.debug("Known repos:\n${knownRepos.joinToString("/n") { "* $it" }}")

        val nonConfigurableRepos = knownRepos.filterIsInstance<NonConfigurable>()
        val configurableRepos = knownRepos.filterIsInstance<Configurable>()

        val configuredRepos =
            RebaserSettings.getInstance(project).repoSettings.mapNotNull { settings ->
                val rootPath = Paths.get(settings.requirePath)
                val knownRepo =
                    configurableRepos.find { knownRepo -> knownRepo.root.isSameFileAs(rootPath) }
                        ?: return@mapNotNull null

                Configurable.from(knownRepo, settings)
            }
        logger.debug("Configured repos:\n${configuredRepos.joinToString("/n") { "* $it" }}")

        // The known repos are all NotConfigured, but some actually already exist in the configured
        // list, so we dedupe by the root path
        val unconfiguredKnownRepos =
            configurableRepos.filterNot { configurable ->
                configuredRepos.any { it.root.isSameFileAs(configurable.root) }
            }
        logger.debug(
            "Unconfigured known repos:\n${unconfiguredKnownRepos.joinToString("/n") { "* $it" }}"
        )

        initialSettings =
            (configuredRepos + unconfiguredKnownRepos + nonConfigurableRepos)
                .sortedBy { it.name }
                .map { RepositoryViewModel.from(it) }
                .toImmutableList()
        _repoSettings = MutableStateFlow(initialSettings)
        repoSettings = _repoSettings.asStateFlow()

        logger.info("RebaserSettingsPresenter initialized")
    }

    fun updateRepoSettings(data: RepoChangeData) {
        val oldViewModel = data.model
        logger.info("The user has changed the configuration for ${oldViewModel.displayName}")

        _repoSettings.update { current ->
            val newList = current.toMutableList()
            val newViewModel =
                oldViewModel.copy(
                    selectedRemote = data.selectedRemote,
                    selectedBranch = data.selectedBranch,
                    selectableBranches =
                        oldViewModel.branches.filter { it.remote == data.selectedRemote },
                    enabled = data.enabled,
                )

            val indexToReplace = newList.indexOfFirst { it.repository == oldViewModel.repository }
            if (indexToReplace >= 0) {
                logger.debug("Replacing ${newList[indexToReplace]}")
                newList[indexToReplace] = newViewModel
            } else {
                logger.debug("Added the new repo configuration")
                newList += newViewModel
            }
            newList.toImmutableList()
        }
        isModified.value = true
    }

    fun isModified() = isModified.value

    fun apply() {
        logger.info("Applying changes...")

        RebaserSettings.getInstance(project).repoSettings =
            _repoSettings.value
                .filterIsInstance<RepositoryViewModel.Configurable>()
                .map {
                    RebaserSettings.RepoSettings(
                        repo = it.repository,
                        remote = it.selectedRemote,
                        branch = it.selectedBranch,
                        enabled = it.enabled,
                    )
                }
                .toImmutableList()

        isModified.value = false
    }

    fun reset() {
        logger.info("Resetting changes...")
        _repoSettings.value = initialSettings
        isModified.value = false
    }

    override fun dispose() {
        logger.info("Disposing...")
        scope.cancel("Disposing...")
    }
}
