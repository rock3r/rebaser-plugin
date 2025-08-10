package dev.sebastiano.rebaser.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.jetbrains.jewel.foundation.ExperimentalJewelApi
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.Orientation
import org.jetbrains.jewel.ui.component.CheckboxRow
import org.jetbrains.jewel.ui.component.Divider
import org.jetbrains.jewel.ui.component.GroupHeader
import org.jetbrains.jewel.ui.component.ListComboBox
import org.jetbrains.jewel.ui.component.SimpleListItem
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.VerticallyScrollableContainer
import org.jetbrains.jewel.ui.component.styling.GroupHeaderStyle
import org.jetbrains.jewel.ui.component.styling.LocalGroupHeaderStyle

@Composable
internal fun RebaserSettingsRoot(
    models: List<RepositoryViewModel>,
    onRepoSettingsChange: (RepoChangeData) -> Unit,
) {
    Column(
        Modifier.fillMaxSize()
            .background(JewelTheme.globalColors.panelBackground)
            // Matches the borders applied in ConfigurableCardPanel.createConfigurableComponent
            .padding(start = 16.dp, top = 5.dp, end = 16.dp, bottom = 10.dp)
    ) {
        Text("Configure Rebaser for the project repositories:")

        Spacer(Modifier.height(16.dp))

        if (models.isNotEmpty()) {
            VerticallyScrollableContainer(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    models.forEach {
                        RepositorySettings(it, onRepoSettingsChange, Modifier.fillMaxWidth())
                    }
                }
            }
        } else {
            InfoText("No repositories found in the current project.")
        }
    }
}

@Composable
internal fun RepositorySettings(
    viewModel: RepositoryViewModel,
    onRepoSettingsChange: (RepoChangeData) -> Unit,
    modifier: Modifier,
) {
    when (viewModel) {
        is RepositoryViewModel.Configurable -> {
            ConfigurableRepository(viewModel, onRepoSettingsChange, modifier)
        }

        is RepositoryViewModel.NonConfigurable -> {
            NonConfigurableRepository(viewModel, modifier)
        }
    }
}

@OptIn(ExperimentalJewelApi::class)
@Composable
private fun ConfigurableRepository(
    viewModel: RepositoryViewModel.Configurable,
    onChange: (RepoChangeData) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        CheckboxGroupHeader(
            text = viewModel.displayName,
            checked = viewModel.enabled,
            onCheckedChange = { onChange(RepoChangeData.changedEnabled(viewModel, it)) },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))

        val textColor =
            if (viewModel.enabled) {
                Color.Unspecified
            } else {
                JewelTheme.globalColors.text.disabled
            }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Remote:", modifier = Modifier.width(100.dp), color = textColor)

            Spacer(Modifier.width(8.dp))

            ListComboBox(
                items = viewModel.remotes,
                selectedIndex = viewModel.selectedRemoteIndex,
                onSelectedItemChange = { index ->
                    onChange(RepoChangeData.changedRemote(viewModel, viewModel.remotes[index]))
                },
                itemKeys = { _, remote -> remote },
                enabled = viewModel.enabled,
            ) { item, isSelected, isActive ->
                SimpleListItem(item.name, selected = isSelected, active = isActive)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Branch:", modifier = Modifier.width(100.dp), color = textColor)

            Spacer(Modifier.width(8.dp))

            ListComboBox(
                items = viewModel.selectableBranches,
                selectedIndex = viewModel.selectedBranchIndex,
                onSelectedItemChange = { index ->
                    onChange(
                        RepoChangeData.changedBranch(viewModel, viewModel.selectableBranches[index])
                    )
                },
                itemKeys = { _, remote -> remote },
                enabled = viewModel.enabled,
            ) { item, isSelected, isActive ->
                SimpleListItem(
                    item.nameForRemoteOperations,
                    selected = isSelected,
                    active = isActive,
                )
            }
        }
    }
}

@Composable
private fun CheckboxGroupHeader(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    style: GroupHeaderStyle = LocalGroupHeaderStyle.current,
    textStyle: TextStyle = JewelTheme.defaultTextStyle,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CheckboxRow(text, checked, onCheckedChange, textStyle = textStyle)

        Divider(
            orientation = Orientation.Horizontal,
            modifier = Modifier.weight(1f),
            color = style.colors.divider,
            thickness = style.metrics.dividerThickness,
            startIndent = style.metrics.indent,
        )
    }
}

@Composable
private fun NonConfigurableRepository(
    viewModel: RepositoryViewModel.NonConfigurable,
    modifier: Modifier,
) {
    Column(modifier) {
        GroupHeader(viewModel.displayName, Modifier.fillMaxWidth())

        Spacer(Modifier.height(4.dp))

        InfoText(
            "This repository cannot be configured. This could happen if there are no branches, commits, or remotes in the repository."
        )
    }
}

@Composable
private fun InfoText(text: String, modifier: Modifier = Modifier) {
    Text(text, color = JewelTheme.globalColors.text.info, modifier = modifier)
}
