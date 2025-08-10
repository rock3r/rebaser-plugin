package dev.sebastiano.rebaser

import com.intellij.dvcs.DvcsUtil
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.util.NlsActions
import com.jetbrains.rd.util.first
import dev.sebastiano.rebaser.settings.RebaserSettings
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager

class RebaseOnBranchAction : DumbAwareAction("Rebase Current Branch") {

    private val logger = thisLogger()

    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        logger.debug("Updating action...")
        val project = e.project
        if (project == null) {
            logger.debug("Action unavailable because project was null")
            e.presentation.isEnabledAndVisible = false
            return
        }

        val repositories = GitRepositoryManager.getInstance(project).repositories
        if (repositories.isEmpty()) {
            logger.debug("Action unavailable because there are no repositories")
            e.presentation.isEnabledAndVisible = false
            return
        }

        val settings = RebaserSettings.getInstance(project)
        val enabledSettings = settings.repoSettings.filter { it.enabled }
        if (enabledSettings.isEmpty()) {
            logger.debug("Action unavailable because there are no enabled configured repositories")
            e.presentation.isEnabledAndVisible = false
            return
        }

        val repoActions =
            repositories
                .map {
                    val repoSettings =
                        settings.getSettingsOrNull(it) ?: return@map it to Operation.None
                    it to determineOperation(it, repoSettings)
                }
                .toMap()
                .filterValues { it != Operation.None }

        if (repoActions.isEmpty()) {
            logger.debug("Action unavailable because no repositories can be actioned")
            e.presentation.isEnabledAndVisible = false
            return
        }

        logger.debug("$repoActions repositories can be actioned, action is available")
        with(e.presentation) {
            isEnabledAndVisible = true

            if (repoActions.size == 1) {
                val (repo, op) = repoActions.first()
                val repoSettings = settings.getSettingsOrNull(repo)
                if (repoSettings == null) {
                    logger.error("Action unavailable because expected repo settings were not found")
                    isEnabledAndVisible = false
                    return
                }

                text = textForSingle(op, repoSettings)
                description = descriptionForSingle(op, repoSettings)
            } else {
                text = textForMultiple(repoActions)
                description = descriptionForMultiple(repoActions, settings)
            }

            //            putClientProperty(ActionUtil.TOOLTIP_TEXT, description)
        }
    }

    @NlsActions.ActionText
    private fun textForSingle(operation: Operation, settings: RebaserSettings.RepoSettings) =
        when (operation) {
            Operation.Rebase -> "Rebase Current Branch Onto ${settings.remote}/${settings.branch}"
            Operation.Pull -> "Pull From ${settings.remote}/${settings.branch} with Rebase"
            Operation.None -> "[Rebaser] This Action Is Unavailable, Please Report This"
        }

    @NlsActions.ActionDescription
    private fun descriptionForSingle(operation: Operation, settings: RebaserSettings.RepoSettings) =
        when (operation) {
            Operation.Rebase ->
                "Fetch changes from ${settings.remote}, then rebase the current branch " +
                    "onto ${settings.remote}/${settings.branch}."
            Operation.Pull ->
                "Pull changes from the ${settings.remote}/${settings.branch} branch, using rebase."
            Operation.None -> "[Rebaser] This action is unavailable, please report this"
        }

    @NlsActions.ActionText
    private fun textForMultiple(repoActions: Map<GitRepository, Operation>): String {
        val isMixedOps = repoActions.values.toSet().size > 1

        return if (isMixedOps) {
            "Pull/Rebase from Remote Branches"
        } else {
            buildString {
                val op = repoActions.values.first()
                append(op.name)
                if (op == Operation.Rebase) {
                    append(" Onto Remote Branches")
                } else {
                    append(" From Remote Branches")
                }
            }
        }
    }

    @NlsActions.ActionDescription
    private fun descriptionForMultiple(
        repoActions: Map<GitRepository, Operation>,
        settings: RebaserSettings,
    ): String {
        val opDescriptions =
            repoActions.map { (repo, op) ->
                val repoSettings = settings.getSettingsOrNull(repo)
                val desc =
                    if (repoSettings == null) {
                        logger.error("Unable to find settings for $repo")
                        return@map "Error, not actionable"
                    } else {
                        descriptionForSingle(op, repoSettings)
                    }

                "<i>[${DvcsUtil.getShortRepositoryName(repo)}]</i> $desc"
            }

        return opDescriptions.joinToString(separator = "\n", "<html>") { "* $it" }
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val repositories = GitRepositoryManager.getInstance(project).repositories
        logger.info("Rebasing (up to) ${repositories.size} repositories...")

        var actionedCount = 0
        @Suppress("LoopWithTooManyJumpStatements")
        for (repository in repositories) {
            val repoSettings =
                RebaserSettings.getInstance(project).getSettingsOrNull(repository) ?: continue

            if (!repoSettings.isValid) {
                logger.debug(
                    "Skipping ${repository.presentableUrl} repo because it has no valid settings"
                )
                continue
            }

            if (!repoSettings.enabled) {
                logger.debug("Skipping ${repository.presentableUrl} repo because it is not enabled")
                continue
            }

            val operation = determineOperation(repository, repoSettings)
            if (operation == Operation.None) {
                logger.debug(
                    "Skipping ${repository.presentableUrl} repo because it is not actionable"
                )
                continue
            }

            val remote = repository.remotes.find { it.name == repoSettings.remote }
            if (remote == null) {
                logger.error(
                    "Skipping ${repository.presentableUrl} repo because " +
                        "the remote ${repoSettings.remote} does not exist"
                )
                continue
            }

            when (operation) {
                Operation.Rebase -> {
                    logger.debug("Fetching and rebasing ${repository.presentableUrl}")
                    RebaserService.getInstance(project)
                        .fetchAndRebase(repository, remote, repoSettings.requireBranch)
                }
                Operation.Pull -> {
                    logger.debug("Pulling ${repository.presentableUrl}")
                    val fullBranchName = "${remote.name}/${repoSettings.requireBranch}"
                    val remoteBranch = repository.branches.findRemoteBranch(fullBranchName)

                    if (remoteBranch == null) {
                        logger.error(
                            "Skipping ${repository.presentableUrl} repo because " +
                                "we got in an impossible state (missing remote branch late in flow)"
                        )
                        continue
                    }

                    RebaserService.getInstance(project).pull(repository, remote, remoteBranch)
                }
                Operation.None -> {
                    logger.error(
                        "Skipping ${repository.presentableUrl} repo because " +
                            "we got in an impossible state (no action available late in flow)"
                    )
                    continue
                }
            }
            actionedCount++
        }

        logger.info("Rebased/pulled $actionedCount repositories")
    }

    private fun determineOperation(
        repository: GitRepository,
        repoSettings: RebaserSettings.RepoSettings,
    ): Operation {
        if (!repository.isOnBranch || repository.isRebaseInProgress) {
            logger.trace(
                "  Repository ${repository.presentableUrl}: is not on branch or is already rebasing -> Operation.None"
            )
            return Operation.None
        }

        val currentBranch =
            checkNotNull(repository.currentBranch) { "The branch should never be null here" }

        val sameBranchName = currentBranch.name == repoSettings.branch
        val trackInfo = repository.getBranchTrackInfo(currentBranch.name)
        val sameRemote = trackInfo != null && trackInfo.remote.name == repoSettings.requireRemote

        val operation =
            if (sameBranchName && sameRemote) {
                Operation.Pull
            } else {
                Operation.Rebase
            }
        logger.trace(
            "  Repository ${repository.presentableUrl}: " +
                "sameBranchName=$sameBranchName sameRemote=$sameRemote -> $operation"
        )

        return operation
    }

    private enum class Operation {
        Rebase,
        Pull,
        None,
    }
}
