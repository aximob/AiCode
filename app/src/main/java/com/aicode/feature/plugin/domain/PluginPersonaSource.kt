package com.aicode.feature.plugin.domain

import com.aicode.feature.agent.domain.prompt.PromptFragmentContributionSource
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 已启用插件的 persona 目录（`installed/<id>/persona/<NN>-*.md`）作为提示词片段来源。
 * 仅 [InstalledPlugin.isActive]（插件已启用且状态正常）的插件贡献生效；
 * 停用插件后其 persona 自动退出 system prompt，回到内置/本地层。
 */
@Singleton
class PluginPersonaSource @Inject constructor(
    private val manager: PluginManager
) : PromptFragmentContributionSource {

    private val numbered = Regex("""^(\d{2})-(.+)\.md$""")

    override fun activeFragments(): List<PromptFragmentContributionSource.Fragment> {
        manager.ensureLoaded()
        return manager.plugins.value
            .filter { it.isActive }
            .flatMap { plugin ->
                val dir = File(File(manager.installedDir, plugin.id), PERSONA_DIR)
                val files = dir.listFiles()?.sortedBy { it.name } ?: return@flatMap emptyList()
                files.mapNotNull { f ->
                    val m = numbered.matchEntire(f.name) ?: return@mapNotNull null
                    val number = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                    val content = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
                    if (content.isBlank()) return@mapNotNull null
                    PromptFragmentContributionSource.Fragment(number, titleOf(f.name), content)
                }
            }
    }

    private fun titleOf(fileName: String): String {
        val base = fileName.removeSuffix(".md")
        return base.substringAfter('-', missingDelimiterValue = base)
    }

    private companion object { const val PERSONA_DIR = "persona" }
}
