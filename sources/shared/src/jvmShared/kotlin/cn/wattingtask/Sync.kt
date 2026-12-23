package cn.wattingtask

import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.client.plugins.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.encodeToString
import java.io.Closeable
import java.io.IOException
import java.security.*
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// Shared release switch. Local-only builds keep existing credentials and sync cursors.
val cloudSyncEnabled = false

class SyncFailure(message: String) : IOException(message)
private val random = SecureRandom()
private val encoder = Base64.getUrlEncoder().withoutPadding()
fun newCode() = encoder.encodeToString(ByteArray(32).also(random::nextBytes))
private fun keyBytes(code: String) = runCatching { Base64.getUrlDecoder().decode(code) }
    .getOrNull()?.takeIf { it.size == 32 } ?: throw SyncFailure("恢复码应为 32 字节密钥对应的 43 个字符")
fun SyncLogin.check() {
    require(user.isNotBlank() && password.isNotBlank() && ':' !in user) { "请填写坚果云账号和应用密码" }
    keyBytes(recovery)
}
fun SyncLogin.fingerprint(): String {
    check()
    return encoder.encodeToString(MessageDigest.getInstance("SHA-256").digest(user.lowercase().toByteArray() + keyBytes(recovery)))
}

class CipherBox(code: String) {
    private val key = SecretKeySpec(keyBytes(code), "AES")
    fun seal(path: String, plain: ByteArray): ByteArray {
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
        cipher.updateAAD(path.toByteArray())
        return nonce + cipher.doFinal(plain)
    }
    fun open(path: String, bytes: ByteArray): ByteArray = try {
        require(bytes.size >= 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(path.toByteArray())
        cipher.doFinal(bytes, 12, bytes.size - 12)
    } catch (_: Exception) { throw SyncFailure("恢复码不匹配或云端文件损坏，已停止同步") }
}

internal fun headFiles(xml: String): Set<String> {
    require(xml.contains("multistatus", true)) { "无法识别 WebDAV 返回的目录" }
    // Only accept a UUID basename from an href. Never follow a URL from a response.
    return Regex("""<(?:[\w.-]+:)?href\b[^>]*>[^<]*/([a-f0-9-]{36})\.head</""", RegexOption.IGNORE_CASE)
        .findAll(xml).map { it.groupValues[1] }.toSet()
}

class Nutstore internal constructor(private val login: SyncLogin, testPort: Int?) : SyncProvider, Closeable {
    constructor(login: SyncLogin) : this(login, null)
    private val root = (testPort?.let { "http://127.0.0.1:$it" } ?: "https://dav.jianguoyun.com") + "/dav/WattingTask/"
    private val crypto = CipherBox(login.recovery)
    private val http = HttpClient(OkHttp) {
        followRedirects = false
        install(HttpTimeout) { requestTimeoutMillis = 18000; connectTimeoutMillis = 8000 }
    }
    private val folders = mutableSetOf<String>()
    private suspend fun call(verb: String, path: String, bytes: ByteArray? = null): ByteArray {
        val response = http.request(root + path) {
            method = HttpMethod(verb)
            basicAuth(login.user, login.password)
            if (verb == "PROPFIND") {
                header("Depth", "1")
                contentType(ContentType.Application.Xml)
                setBody("""<d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/></d:prop></d:propfind>""")
            }
            if (bytes != null) { contentType(ContentType.Application.OctetStream); setBody(bytes) }
        }
        when (response.status.value) {
            in 200..299 -> return response.bodyAsBytes()
            404 -> if (verb == "PROPFIND" && path.isEmpty() && "" !in folders) {
                folder("")
                return call(verb, path)
            }
            405 -> if (verb == "MKCOL") return byteArrayOf()
            401,403 -> throw SyncFailure("坚果云拒绝访问，请核对账号及应用密码")
            429,503 -> throw SyncFailure("访问受限，稍后自动重试")
            507 -> throw SyncFailure("网盘额度不足，请检查坚果云用量")
        }
        throw SyncFailure("同步失败（HTTP ${response.status.value}），本地数据已保留")
    }
    private suspend fun folder(path: String) {
        if (folders.add(path)) call("MKCOL", path)
    }
    private suspend inline fun <reified T> get(path: String): T =
        wire.decodeFromString(crypto.open(path, call("GET", path)).decodeToString())
    private suspend inline fun <reified T> put(path: String, value: T) {
        call("PUT", path, crypto.seal(path, wire.encodeToString(value).toByteArray()))
    }
    override suspend fun heads(): List<Head> {
        val xml = call("PROPFIND", "").decodeToString()
        return headFiles(xml).map { id ->
            get<Head>("$id.head").also { require(it.device == id && it.blocks >= 0 && it.through >= 0) }
        }
    }
    private fun path(device: String, index: Long) = "$device/${(index-1)/500}/$index.bin"
    override suspend fun block(device: String, index: Long): Block = get(path(device,index))
    override suspend fun send(device: String, index: Long, data: Block) {
        folder("$device/")
        folder("$device/${(index-1)/500}/")
        put(path(device,index), data)
    }
    override suspend fun publish(head: Head) = put("${head.device}.head", head)
    override fun close() = http.close()
}

// Each installation is the sole writer of its own stream. Publish the encrypted
// pointer last, so a partial upload is never visible to readers.
suspend fun synchronize(store: Store, remote: SyncProvider, fingerprint: String) {
    val first = store.current
    if (first.accountHash.isNotEmpty() && first.accountHash != fingerprint)
        throw SyncFailure("账号或恢复码已更改，请先断开原来的同步")
    val heads = remote.heads()
    val self = first.device
    val mine = heads.singleOrNull { it.device == self } ?: Head(self)
    if (mine.through < first.published || mine.through > first.sequence)
        throw SyncFailure("设备同步记录不一致，已暂停写入，请先备份")
    val seen = first.downloaded.toMutableMap()
    var ack = first.acknowledged
    for (other in heads.filterNot { it.device == self }) {
        var cursor = seen[other.device] ?: 0
        if (cursor > other.blocks) throw SyncFailure("云端记录发生回退，请检查备份")
        while (cursor < other.blocks) {
            val block = remote.block(other.device, ++cursor)
            require(block.changes.all { it.author == other.device && it.sequence <= other.through })
            store.update { s -> s.copy(items = mergeItems(s.items, block.changes),
                downloaded = s.downloaded + (other.device to cursor), accountHash = fingerprint) }
        }
        seen[other.device] = cursor
        if (mine.blocks > 0 && (other.seen[self] ?: 0) >= mine.blocks) ack = mine.through
    }
    val snapshot = store.current
    val changes = snapshot.items.values.filter { it.author == self && it.sequence > mine.through }.sortedBy { it.sequence }
    var blocks = mine.blocks
    for (batch in changes.chunked(100)) remote.send(self, ++blocks, Block(batch))
    val next = Head(self, blocks, snapshot.sequence, seen)
    if (next != mine || mine !in heads) remote.publish(next)
    store.update { it.copy(published = next.through, acknowledged = ack, downloaded = seen,
        accountHash = fingerprint, lastSync = now()) }
}

interface Vault {
    fun read(): SyncLogin?
    fun save(login: SyncLogin?)
}

class SyncEngine(private val store: Store, private val vault: Vault) {
    private val lock = Mutex()
    val notice = MutableStateFlow("")
    private var retryAt = 0L
    private var failures = 0
    fun login() = vault.read()
    suspend fun configure(value: SyncLogin?) = lock.withLock {
        val hash = value?.fingerprint().orEmpty()
        val old = store.current
        if (value != null && old.accountHash.isNotEmpty() && old.accountHash != hash)
            throw SyncFailure("请先断开原账号，再更换账号或恢复码")
        vault.save(value)
        if (value == null) {
            // Disconnect keeps the local copy. New stream on reconnect avoids stale cursors.
            val id = uuid()
            store.update { s ->
                val entries = s.items.values.mapIndexed { i, item ->
                    item.copy(author = id, sequence = i + 1L, parents = item.lineage())
                }
                State(id, entries.size.toLong(), entries.associateBy { it.id }, s.alerts, lists = s.lists, listAlerts = s.listAlerts)
            }
        } else store.update { it.copy(accountHash = hash) }
        failures = 0
        retryAt = 0
        notice.value = ""
    }
    suspend fun run(force: Boolean = false): Boolean = lock.withLock {
        if (!cloudSyncEnabled) return@withLock true
        if (!force && now() < retryAt) return@withLock false
        try {
            val login = vault.read() ?: return@withLock true
            notice.value = "正在同步…"
            Nutstore(login).use { synchronize(store, it, login.fingerprint()) }
            failures = 0
            retryAt = 0
            notice.value = ""
            true
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            notice.value = if (e is SyncFailure) e.message.orEmpty() else "同步暂不可用，待办已保存在本机"
            retryAt = now() + (1L shl failures.coerceAtMost(5)) * MINUTE
            failures++
            false
        }
    }
}
