package app.lumos.fund

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Registered outside the lazy list so that scrolling can't detach a pending document picker. */
@Composable internal fun rememberAtlasExchange(vm: StudyModel): () -> Unit {
    val desk = vm.atlas
    val resolver = LocalContext.current.applicationContext.contentResolver
    val scope = rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<AtlasEntry>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val ready = desk.ready && !desk.readOnly && !desk.saving && !busy
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val entries = desk.backup()
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
                    val bytes = AtlasTransfer.encode(entries).toByteArray()
                    requireNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }
                vm.alert = "已导出 ${entries.size} 张卡的图解记录。请妥善保管文件。"
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { vm.alert = "导出失败，请检查位置和空间后重试。" }
            finally { busy = false }
        }
    }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                val rows = withContext(Dispatchers.IO) {
                    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
                    requireNotNull(resolver.openInputStream(uri)).use {
                        AtlasTransfer.read(it, LocalDate.now().toEpochDay())
                    }
                }
                pending = rows
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { vm.alert = "无法读取。请选择本年版的图解记录 JSON（不超过 1 MiB）。" }
            finally { busy = false }
        }
    }
    fun pick(action: () -> Unit) {
        show = false
        try { action() }
        catch (_: ActivityNotFoundException) { vm.alert = "未找到系统文件选择器。" }
        catch (_: SecurityException) { vm.alert = "无法使用该位置，请选择其他文件夹。" }
    }

    if (show) {
        val count = desk.backup().size
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Heading("图解记录备份") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("两科共 ${count} 张卡有记录。备份含自评进度、收藏和图解笔记，不含题库、做题记录或 AI 设置。")
                    Text("这是未加密的个人文件，请选自己的本机文件夹。仅导入你信任的备份，可与离线网页版互转。")
                    OutlinedButton({ pick { export.launch("知屿-图解记录-${LocalDate.now()}.json") } },
                        enabled = count > 0 && ready, modifier = Modifier.fillMaxWidth()) { Text("导出图解记录") }
                    OutlinedButton({ pick { restore.launch(arrayOf("*/*")) } },
                        enabled = ready, modifier = Modifier.fillMaxWidth()) { Text("选择备份文件") }
                }
            },
            confirmButton = { TextButton({ show = false }) { Text("关闭") } }
        )
    }
    pending?.let { entries ->
        val incoming = desk.preview(entries)
        val law = incoming.count { it.course == 1 }
        val equity = incoming.size - law
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Heading(if (incoming.isEmpty()) "没有可新增的记录" else "确认导入图解记录？") },
            text = { Text("将新增科目一 $law 张、科目三 $equity 张。已有记录的 ${entries.size - incoming.size} 张全部跳过，不覆盖已有笔记、收藏或复习日期。") },
            confirmButton = {
                if (incoming.isNotEmpty()) TextButton({
                    pending = null
                    desk.restore(entries) { count -> vm.alert = "已新增 $count 张卡的图解记录。" }
                }, enabled = ready) { Text("确认导入") }
            },
            dismissButton = { TextButton({ pending = null }) { Text(if (incoming.isEmpty()) "关闭" else "取消") } }
        )
    }
    return {
        if (ready) show = true
        else vm.alert = if (desk.readOnly) "图解记录只读，请先在学习地图重试加载。" else "正在准备记录，请稍后重试。"
    }
}
