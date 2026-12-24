package com.aicode.feature.agent.domain.prompt

/**
 * 插件对提示词片段的贡献端口：已启用插件提供的 persona 片段，按编号参与
 * [PromptFragmentCatalog] 的覆盖解析（优先级 项目 > 全局 > 插件 > 本地 > 内置）。
 * 插件停用后不再贡献，system prompt 立即回落到下一层，无需写删磁盘文件。
 */
interface PromptFragmentContributionSource {
    data class Fragment(val number: Int, val title: String, val content: String)
    fun activeFragments(): List<Fragment>
}
