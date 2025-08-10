package dev.sebastiano.rebaser.settings

import git4idea.GitRemoteBranch
import git4idea.repo.GitRemote

internal class RepoChangeData
private constructor(
    val model: RepositoryViewModel.Configurable,
    val selectedRemote: GitRemote,
    val selectedBranch: GitRemoteBranch,
    val enabled: Boolean,
) {
    companion object {
        fun changedRemote(model: RepositoryViewModel.Configurable, selectedRemote: GitRemote) =
            RepoChangeData(
                model = model,
                selectedRemote = selectedRemote,
                selectedBranch = model.selectedBranch,
                enabled = true,
            )

        fun changedBranch(
            model: RepositoryViewModel.Configurable,
            selectedBranch: GitRemoteBranch,
        ) =
            RepoChangeData(
                model = model,
                selectedRemote = model.selectedRemote,
                selectedBranch = selectedBranch,
                enabled = true,
            )

        fun changedEnabled(model: RepositoryViewModel.Configurable, enabled: Boolean) =
            RepoChangeData(
                model = model,
                selectedRemote = model.selectedRemote,
                selectedBranch = model.selectedBranch,
                enabled = enabled,
            )
    }
}
