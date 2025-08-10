package dev.sebastiano.rebaser.settings

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.intellij.openapi.Disposable
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.NlsContexts
import org.jetbrains.annotations.NonNls
import org.jetbrains.jewel.bridge.JewelComposePanel
import javax.swing.JComponent

class RebaserSettingsConfigurable(project: Project) :
    SearchableConfigurable, Configurable.NoScroll, Configurable.NoMargin, Disposable {

    private val presenter = RebaserSettingsPresenter(project)

    override fun getDisplayName(): @NlsContexts.ConfigurableName String = "Rebaser"

    override fun getId(): @NonNls String = "dev.sebastiano.rebaser.settings"

    override fun createComponent(): JComponent = JewelComposePanel {
        val settings by presenter.repoSettings.collectAsState()
        RebaserSettingsRoot(settings, presenter::updateRepoSettings)
    }

    override fun isModified(): Boolean = presenter.isModified()

    override fun apply() {
        presenter.apply()
    }

    override fun reset() {
        presenter.reset()
    }

    override fun dispose() {
        Disposer.dispose(presenter)
    }
}
