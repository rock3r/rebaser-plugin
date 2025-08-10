package dev.sebastiano.rebaser.settings

import com.intellij.dvcs.DvcsUtil
import git4idea.GitRemoteBranch
import git4idea.repo.GitRemote
import git4idea.repo.GitRepository
import java.nio.file.Path

internal sealed interface RepositoryModel {
    val name: String
    val root: Path
    val repository: GitRepository

    data class Configurable(
        override val name: String,
        override val root: Path,
        override val repository: GitRepository,
        val remotes: List<GitRemote>,
        val branches: List<GitRemoteBranch>,
        val selectedRemote: GitRemote,
        val selectedBranch: GitRemoteBranch,
        val enabled: Boolean,
    ) : RepositoryModel {

        companion object {
            fun from(base: Configurable, settings: RebaserSettings.RepoSettings): Configurable {
                val selectedRemote = base.remotes.first { it.name == settings.remote }
                return from(
                    base = base,
                    selectedRemote = selectedRemote,
                    selectedBranch =
                        base.branches.first {
                            it.remote == selectedRemote &&
                                it.nameForRemoteOperations == settings.branch
                        },
                    enabled = settings.enabled,
                )
            }

            fun from(
                base: Configurable,
                selectedRemote: GitRemote,
                selectedBranch: GitRemoteBranch,
                enabled: Boolean,
            ) =
                Configurable(
                    name = base.name,
                    root = base.root,
                    repository = base.repository,
                    remotes = base.remotes,
                    branches = base.branches,
                    selectedRemote = selectedRemote,
                    selectedBranch = selectedBranch,
                    enabled = enabled,
                )

            fun from(base: Configurable, selectedRemoteIndex: Int, selectedBranchIndex: Int) =
                Configurable(
                    name = base.name,
                    root = base.root,
                    repository = base.repository,
                    remotes = base.remotes,
                    branches = base.branches,
                    selectedRemote = base.remotes[selectedRemoteIndex],
                    selectedBranch = base.branches[selectedBranchIndex],
                    enabled = base.enabled,
                )

            fun fromKnownRepo(repo: GitRepository): Configurable {
                val remotes = repo.remotes.sortedBy { it.name }
                val selectedRemote = remotes.find { it.name == "origin" } ?: remotes.first()

                val branches = repo.branches.remoteBranches.sortedBy { it.name }

                return Configurable(
                    name = DvcsUtil.getShortRepositoryName(repo),
                    root = repo.root.toNioPath(),
                    repository = repo,
                    remotes = remotes,
                    branches = branches,
                    selectedRemote = selectedRemote,
                    selectedBranch = findBestDefaultBranch(branches, selectedRemote),
                    enabled = false,
                )
            }
        }
    }

    data class NonConfigurable(
        override val name: String,
        override val root: Path,
        override val repository: GitRepository,
    ) : RepositoryModel

    companion object {
        fun from(repo: GitRepository) =
            when {
                repo.isFresh ->
                    NonConfigurable(
                        name = DvcsUtil.getShortRepositoryName(repo),
                        root = repo.root.toNioPath(),
                        repository = repo,
                    )
                else -> Configurable.fromKnownRepo(repo)
            }

        /**
         * Finds the best branch to use as default. If it finds any of these special branch names:
         * 1. main
         * 2. master
         * 3. trunk
         * 4. dev, develop, development
         *
         * Then it returns that branch, in order of priority as above. Otherwise, it returns the
         * first.
         */
        fun findBestDefaultBranch(
            branches: List<GitRemoteBranch>,
            remote: GitRemote,
        ): GitRemoteBranch {
            var masterIndex = -1
            var trunkIndex = -1
            var devIndex = -1

            for ((index, branch) in branches.withIndex()) {
                if (branch.remote != remote) continue

                when (branch.name.removePrefix("${remote.name}/")) {
                    "main" -> return branch
                    "master" -> masterIndex = index
                    "trunk" -> trunkIndex = index
                    "dev",
                    "develop",
                    "development" -> devIndex = index
                }
            }

            if (masterIndex >= 0) return branches[masterIndex]
            if (trunkIndex >= 0) return branches[trunkIndex]
            if (devIndex >= 0) return branches[devIndex]
            return branches.first()
        }
    }
}
