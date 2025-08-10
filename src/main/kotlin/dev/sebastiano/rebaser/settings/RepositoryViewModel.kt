package dev.sebastiano.rebaser.settings

import com.intellij.dvcs.DvcsUtil
import git4idea.GitRemoteBranch
import git4idea.repo.GitRemote
import git4idea.repo.GitRepository

internal sealed interface RepositoryViewModel {
    val repository: GitRepository
    val displayName: String

    data class Configurable(
        override val repository: GitRepository,
        override val displayName: String,
        val remotes: List<GitRemote>,
        val branches: List<GitRemoteBranch>,
        val selectableBranches: List<GitRemoteBranch>,
        val selectedRemote: GitRemote,
        val selectedBranch: GitRemoteBranch,
        val enabled: Boolean,
    ) : RepositoryViewModel {
        val selectedRemoteIndex =
            remotes.indexOf(selectedRemote).also {
                check(it >= 0) { "Remote $selectedRemote not found" }
            }

        val selectedBranchIndex =
            selectableBranches.indexOf(selectedBranch).takeIf { it >= 0 }
                ?: selectableBranches.indexOf(
                    RepositoryModel.findBestDefaultBranch(branches, selectedRemote)
                )
    }

    data class NonConfigurable(
        override val repository: GitRepository,
        override val displayName: String,
    ) : RepositoryViewModel

    companion object {
        fun from(model: RepositoryModel): RepositoryViewModel =
            when (model) {
                is RepositoryModel.Configurable -> {
                    val selectableBranches =
                        model.branches.filter { it.remote == model.selectedRemote }

                    Configurable(
                        repository = model.repository,
                        displayName = DvcsUtil.getShortRepositoryName(model.repository),
                        remotes = model.remotes,
                        branches = model.branches,
                        selectableBranches = selectableBranches,
                        selectedRemote = model.selectedRemote,
                        selectedBranch = model.selectedBranch,
                        enabled = model.enabled,
                    )
                }
                is RepositoryModel.NonConfigurable ->
                    NonConfigurable(
                        repository = model.repository,
                        displayName = DvcsUtil.getShortRepositoryName(model.repository),
                    )
            }
    }
}
