package dev.sebastiano.rebaser

import com.intellij.dvcs.DvcsUtil
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.progress.coroutineToIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.VcsNotifier
import com.intellij.openapi.vcs.update.UpdatedFiles
import com.intellij.platform.ide.progress.withBackgroundProgress
import git4idea.GitRemoteBranch
import git4idea.branch.GitBranchPair
import git4idea.branch.GitBrancher
import git4idea.commands.Git
import git4idea.fetch.GitFetchSupport
import git4idea.repo.GitRemote
import git4idea.repo.GitRepository
import git4idea.update.GitRebaseUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Service(Service.Level.PROJECT)
internal class RebaserService(
    private val project: Project,
    private val coroutineScope: CoroutineScope,
) {
    private val logger = thisLogger()

    fun fetchAndRebase(repository: GitRepository, remote: GitRemote, branch: String) {
        coroutineScope.launch {
            withBackgroundProgress(project, "Fetching and rebasing...") {
                val fetchSupport = GitFetchSupport.fetchSupport(project)
                if (!fetchSupport.isFetchRunning) {
                    coroutineToIndicator { fetchSupport.fetch(repository, remote) }
                        .showNotificationIfFailed()
                }

                val brancher = GitBrancher.getInstance(project)
                brancher.rebase(listOf(repository), "${remote.name}/$branch")
            }
        }
    }

    fun pull(repository: GitRepository, remote: GitRemote, branch: GitRemoteBranch) {
        coroutineScope.launch {
            withBackgroundProgress(project, "Fetching and rebasing...") {
                val fetchSupport = GitFetchSupport.fetchSupport(project)
                if (!fetchSupport.isFetchRunning) {
                    fetchSupport.fetch(repository, remote).showNotificationIfFailed()
                }

                val localBranch =
                    checkNotNull(repository.currentBranch) {
                        "Repository $repository has no active local branch"
                    }

                val result = coroutineToIndicator { indicator ->
                    GitRebaseUpdater(
                            project,
                            Git.getInstance(),
                            repository,
                            GitBranchPair(localBranch, branch),
                            indicator,
                            UpdatedFiles.create(),
                        )
                        .update()
                }

                if (result.isSuccess) {
                    logger.info(
                        "Rebaser pull SUCCESS for repo ${repository.presentableUrl} from $branch"
                    )
                    VcsNotifier.getInstance(project)
                        .notifySuccess(
                            /* displayId = */ null,
                            /* title = */ "Rebaser",
                            /* message = */ "Pulled with rebase from ${branch.nameForLocalOperations}.",
                        )
                } else {
                    logger.warn(
                        "Rebaser pull FAILED for repo ${repository.presentableUrl} from $branch: $result"
                    )
                    VcsNotifier.getInstance(project)
                        .notifyError(
                            /* displayId = */ null,
                            /* title = */ "Rebaser",
                            /* message = */ "Pull failed from ${branch.nameForLocalOperations}.",
                        )
                }
            }
        }
    }

    companion object {
        fun getInstance(project: Project): RebaserService = project.service()
    }
}
