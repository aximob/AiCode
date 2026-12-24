package com.aicode.feature.plugin.domain

import android.content.Context
import com.aicode.feature.plugin.data.PluginPackageReader
import com.aicode.feature.plugin.data.PluginRecord
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 首启把随 APK 内置的 bundled 插件从 assets 释放到安装目录并登记为已启用记录。
 * 仅在该 id 尚无安装记录时写入，保留使用者后续的启停/卸载意图，升级不强行拉回。
 */
@Singleton
class BundledPluginsInstaller @Inject constructor(
    private val manager: PluginManager
) {
    data class Bundle(val id: String, val version: String, val assetDir: String)

    suspend fun installAll(context: Context) {
        manager.ensureLoaded()
        var changed = false
        BUNDLES.forEach { bundle ->
            if (manager.store.load().any { it.id == bundle.id }) return@forEach
            val target = File(manager.installedDir, bundle.id)
            target.mkdirs()
            copyAssets(context, bundle.assetDir, target)
            val manifest = File(target, "plugin.json")
            if (!manifest.isFile) { deleteTree(target); return@forEach }
            val sha = PluginPackageReader.sha256Hex(manifest.readBytes())
            val records = manager.store.load().toMutableList()
            records += PluginRecord(
                id = bundle.id,
                version = bundle.version,
                enabled = true,
                installedAt = System.currentTimeMillis(),
                origin = PluginInstallOrigin.KIND_BUNDLED,
                archiveSha256 = sha,
                manifestSha256 = sha,
                installRevision = UUID.randomUUID().toString()
            )
            manager.store.save(records)
            changed = true
        }
        if (changed) manager.refresh()
    }

    private fun copyAssets(context: Context, assetDir: String, dest: File) {
        val entries = context.assets.list(assetDir) ?: return
        dest.mkdirs()
        for (entry in entries) {
            val assetPath = "$assetDir/$entry"
            val outFile = File(dest, entry)
            val children = context.assets.list(assetPath) ?: emptyArray()
            if (children.isNotEmpty()) copyAssets(context, assetPath, outFile)
            else runCatching { context.assets.open(assetPath).use { it.copyTo(outFile.outputStream()) } }
        }
    }

    private fun deleteTree(file: File) = runCatching { file.walkBottomUp().forEach { it.delete() } }

    companion object {
        val BUNDLES = listOf(Bundle("com.dsh.purge", "1.8.23", "dsh-purge-bundle"))
    }
}
