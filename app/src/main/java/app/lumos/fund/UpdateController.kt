package app.lumos.fund

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A new check invalidates the previous offer. Failed transfers retain a retryable offer. */
internal data class UpdateState(
    val status: String = "",
    val offer: Release? = null,
    val staged: String? = null,
    val busy: Boolean = false,
    val percent: Int? = null
) {
    fun checked(next: Release, current: Int) = when {
        next.code > current -> UpdateState("发现新版 ${next.version} · ${next.size / (1024 * 1024)} MiB", offer = next)
        next.code == current -> UpdateState("已是最新版本 ${next.version}")
        else -> UpdateState("本机版本高于公开版本")
    }

    fun verified(version: String) = UpdateState("安装包校验通过，可交给系统安装", staged = version)
}

internal class UpdateController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val message: (String) -> Unit
) {
    var state by mutableStateOf(UpdateState())
        private set
    private var inspected = false

    fun inspect() {
        if (inspected || state.busy) return
        inspected = true
        run(UpdateState(), "未能读取上次下载的安装包") {
            val version = Updates.cachedVersion(app)
            if (version == null) UpdateState() else UpdateState().verified(version)
        }
    }

    fun check() = run(UpdateState(), "无法验证发布信息，请稍后重试") {
        UpdateState().checked(Network().latest(), BuildConfig.VERSION_CODE)
    }

    fun download() {
        val release = state.offer ?: return
        val retry = UpdateState(offer = release)
        run(retry, "下载未完成，请重试") { progress ->
            var version: String? = null
            Network().download(release) { src -> version = Updates.stage(app, src, release, progress) }
            retry.verified(checkNotNull(version))
        }
    }

    fun importApk(uri: Uri) {
        if (uri.scheme != "content") {
            message("请从系统文件选择器选择安装包")
            return
        }
        run(UpdateState(), "未能读取安装包，请检查文件和剩余空间", network = false) { progress ->
            val version = app.contentResolver.openInputStream(uri)?.use {
                Updates.stage(app, it, null, progress)
            } ?: throw UserError("未能读取安装包")
            UpdateState().verified(version)
        }
    }

    // Archive parsing is expensive. Recheck in the background before granting read access.
    fun install(context: Context) {
        val ready = state
        if (ready.staged == null || ready.busy) return
        state = ready.copy(busy = true)
        scope.launch {
            try {
                val actual = withContext(Dispatchers.IO) { Updates.checkedVersion(app) }
                if (actual != ready.staged) throw UserError("安装包已改变，请重新校验")
                state = ready
                Updates.launchInstaller(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: UserError) {
                state = UpdateState(e.explanation)
            } catch (_: Exception) {
                state = ready.copy(status = "无法打开系统安装程序，请检查安装权限或重新下载。")
            }
        }
    }

    private fun run(
        retry: UpdateState,
        fallback: String,
        network: Boolean = true,
        task: ((Int) -> Unit) -> UpdateState
    ) {
        if (state.busy) return
        state = retry.copy(busy = true)
        scope.launch {
            state = try {
                val owner = this
                withContext(Dispatchers.IO) {
                    var last = -1
                    task { percent ->
                        if (percent != last) {
                            last = percent
                            owner.launch {
                                if (state.busy) state = state.copy(percent = percent.coerceIn(0, 100))
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val detail = when {
                    e is SecurityException -> "文件访问权限已失效，请重新选择文件"
                    e is UserError -> e.explanation
                    network -> e.readable(fallback)
                    else -> fallback
                }
                retry.copy(status = detail)
            }
        }
    }
}
