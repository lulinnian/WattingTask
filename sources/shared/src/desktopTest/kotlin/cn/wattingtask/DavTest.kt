package cn.wattingtask

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class DavTest {
    @Test fun encryptedHttpRoundTrip() = runBlocking {
        val files = ConcurrentHashMap<String,ByteArray>()
        val folders = ConcurrentHashMap.newKeySet<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        server.createContext("/dav/WattingTask/") { request ->
            request.use { x ->
                val path = x.requestURI.path
                val body = x.requestBody.readBytes()
                var data = byteArrayOf()
                val status = if (x.requestHeaders["Authorization"]?.singleOrNull()?.startsWith("Basic ") != true) 401
                else when (x.requestMethod) {
                    "PROPFIND" -> if (path !in folders) 404 else {
                        val entries = files.keys.filter { it.endsWith(".head") }
                            .joinToString("") { "<d:response><d:href>$it</d:href></d:response>" }
                        data = """<d:multistatus xmlns:d="DAV:">$entries</d:multistatus>""".toByteArray()
                        207
                    }
                    "MKCOL" -> if (folders.add(path)) 201 else 405
                    "PUT" -> if (path.substringBeforeLast('/') + "/" in folders) { files[path] = body; 201 } else 409
                    "GET" -> { data = files[path] ?: byteArrayOf(); if (data.isEmpty()) 404 else 200 }
                    else -> 400
                }
                x.sendResponseHeaders(status, data.size.toLong())
                x.responseBody.use { it.write(data) }
            }
        }
        server.start()
        try {
            val user = SyncLogin("offline@example.invalid","fictional-test-password",newCode())
            val pc = Store.memory()
            val phone = Store.memory()
            suspend fun pull(local: Store, config: SyncLogin = user) {
                Nutstore(config,server.address.port).use { synchronize(local,it,config.fingerprint()) }
            }
            pc.add("只应在本地解密")
            pull(pc)
            assertTrue(files.isNotEmpty())
            assertTrue(files.values.none { it.decodeToString().contains("只应在本地解密") })
            assertFailsWith<SyncFailure> { pull(phone,user.copy(recovery = newCode())) }
            pull(phone)
            assertEquals(pc.current.items,phone.current.items)
            phone.complete(phone.current.active().single())
            pull(phone); pull(pc)
            assertEquals(1,pc.current.history().size)
            val n = files.size
            repeat(2) { pull(pc); pull(phone) }
            assertEquals(n,files.size)
        } finally { server.stop(0) }
    }
}
