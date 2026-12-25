package com.wanbaohe.boardgame.engine

import android.content.Context
import android.util.Log
import com.shifenmiao.model.ai.WeiqiEngineRequest
import com.shifenmiao.model.remote.RemoteConfig
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.network.r2.R2DownloadUrlResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class BoardEngines @Inject constructor(
    @ApplicationContext context: Context,
    private val registry: AppStorageRegistry,
    private val dispatchers: DispatchersHolder,
    private val r2DownloadUrlResolver: R2DownloadUrlResolver,
) {
    private val libs = context.applicationInfo.nativeLibraryDir

    inner class Engine(
        val title: String,
        name: String,
        bytes: Long,
        hash: String,
        defaultUrl: String,
        mirror: (RemoteConfig) -> String?,
    ) {
        val executable = File(libs, "lib${title.lowercase()}.so")
        val weights = EngineWeights(
            registry, dispatchers, StorageDirectory.BOARD_WEIGHTS, name, bytes, hash, defaultUrl, mirror,
            r2DownloadUrlResolver,
        )
        val mutex = Mutex()
        fun ready() = executable.isFile && weights.isInstalled()
    }

    val stockfish by lazy {
        Engine(
            "Stockfish", "nn-5af11540bbfe.nnue", 40_119_326,
            "5af11540bbfefcb54e38c5dd000cab4b469dfa7599a1d55be5d2722c20a8929b",
            "https://images.oneboxable.com/models/nn-5af11540bbfe.nnue",
            RemoteConfig::chessEngineWeightsUrl,
        )
    }
    val rapfi by lazy {
        Engine(
            "Rapfi", "model260809.bin", 57_624,
            "8d4f518c58f9c7abe017de383a87d2d7506c62936ea5188004b7eb1780b99393",
            "https://images.oneboxable.com/models/model260809.bin",
            RemoteConfig::gomokuEngineWeightsUrl,
        )
    }
    val kataGo by lazy {
        Engine(
            "KataGo", "kata1-b20c256x2-s3761649408-d809581368.bin.gz", 87_355_797,
            "872175c02c50486c990aa5c2f9f0099ceece7bfcf024c3194dc7fa4760dca6c1",
            // 兜底走 R2 镜像（来源 katagotraining.org，国内不可直连）；线上以 weiqiEngineWeightsUrl 为准
            "https://images.oneboxable.com/models/kata1-b20c256x2-s3761649408-d809581368.bin.gz",
            RemoteConfig::weiqiEngineWeightsUrl,
        )
    }

    suspend fun chess(fen: String, time: Int): String? {
        if ('\n' in fen || '\r' in fen) return null
        val commands = "setoption name EvalFile value ${stockfish.weights.installedFile().name}\nposition fen $fen\ngo movetime $time"
        return query(stockfish, emptyList(), commands, time) { line ->
            line.takeIf { it.startsWith("bestmove ") }?.substringAfter(' ')?.substringBefore(' ')
        }
    }

    suspend fun gomoku(board: String, time: Int): String? {
        val commands = "START 15\nINFO timeout_turn $time\nINFO rule 0\n$board"
        return query(rapfi, listOf("--config", "config.toml"), commands, time, rapfiConfig) { line ->
            line.takeIf { it.firstOrNull()?.isDigit() == true && ',' in it }
        }
    }

    suspend fun go(request: WeiqiEngineRequest): String? = with(request) {
        val commands = buildString {
            appendLine("boardsize $boardSize")
            appendLine("komi $komi")
            for (stone in initialStones + moves) appendLine("play ${stone.color} ${stone.point}")
            append("123 genmove $turn")
        }
        val args = listOf("gtp", "-config", "gtp.cfg", "-model", kataGo.weights.installedFile().name,
            "-override-config", "maxVisits=$maxVisits,maxTime=${maxTimeMs / 1000.0}")
        query(kataGo, args, commands, maxTimeMs, goConfig) { line ->
            check(!line.startsWith("?"))
            line.takeIf { it.startsWith("=123 ") }?.substringAfter(' ')
        }
    }

    // 每次搜索独立进程，避免残留棋局状态。超时或取消时先销毁进程，解除阻塞读取。
    private suspend fun query(
        engine: Engine, args: List<String>, commands: String, time: Int,
        config: String? = null, parse: (String) -> String?,
    ): String? = withContext(dispatchers.ioDispatcher) {
        engine.mutex.withLock {
            if (!engine.ready()) return@withLock null
            try {
                val dir = requireNotNull(engine.weights.installedFile().parentFile)
                if (config != null) {
                    val file = File(dir, if (engine === rapfi) "config.toml" else "gtp.cfg")
                    if (!file.exists() || file.readText() != config) file.writeText(config)
                }
                val process = ProcessBuilder(listOf(engine.executable.path) + args)
                    .directory(dir).redirectErrorStream(true).start()
                supervisorScope {
                    val result = async {
                        val writer = process.outputStream.bufferedWriter()
                        writer.write(commands + "\n")
                        writer.flush()
                        process.inputStream.bufferedReader().useLines { lines ->
                            lines.firstNotNullOfOrNull { parse(it.trim()) }
                        }
                    }
                    try {
                        withTimeoutOrNull(time + 8000L) { result.await() }
                    } finally {
                        process.destroy()
                        process.outputStream.close()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BoardEngines", engine.title, e)
                null
            }
        }
    }
}

private const val rapfiConfig = """
[general]
default_thread_num = 1
coord_conversion_mode = "none"
default_tt_size_kb = 16384
[model]
binary_file = "model260809.bin"
value_readout_knots = [0.0, 0.6655556577647762, 1.3147595695713945, 2.6539860186512536, 4.91760799866031, 7.3644430081849706]
value_readout_knots_standard = [0.0, 0.5376945460648732, 1.2355266357499173, 2.82156114592412, 5.68564079623083, 7.323674507742356]
value_readout_knots_renju_black = [0.0, 0.5396545700569862, 1.1969488359289335, 2.773769303482245, 5.6805632983918555, 8.580906646954922]
value_readout_knots_renju_white = [0.0, 0.5407858527740186, 1.1381487167274864, 2.721783913646255, 5.6300009341782165, 8.7169953036721]
"""

private const val goConfig = """
rules = chinese
maxVisits = 16
maxTime = 1
numSearchThreads = 2
nnCacheSizePowerOfTwo = 14
logToStderr = false
logAllGTPCommunication = false
logSearchInfo = false
ponderingEnabled = false
"""
