package com.example

import com.example.data.preferences.CeoLanguage
import com.example.github.GitHubAutonomousClient
import com.example.github.GitHubCallStatus
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.internal.dependency.DependencyJar
import org.robolectric.internal.dependency.MavenArtifactFetcher
import org.robolectric.internal.dependency.MavenDependencyResolver
import org.robolectric.internal.dependency.MavenJarArtifact
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MavenArtifactFetcherTests {

    @Test
    fun `maven artifact fetcher downloads and caches verified artifact from local http server`() {
        val tempRepo = Files.createTempDirectory("maven-repo-success-").toFile()
        val artifact = MavenJarArtifact(DependencyJar("com.example.test", "sample-lib", "1.0.0"))
        val pomBytes = "<project><modelVersion>4.0.0</modelVersion></project>".toByteArray(Charsets.UTF_8)
        val jarBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x01, 0x02, 0x03, 0x04)
        val requestCount = AtomicInteger(0)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/") { exchange ->
                requestCount.incrementAndGet()
                val path = exchange.requestURI.path.removePrefix("/")
                val payload: ByteArray? = when (path) {
                    artifact.pomPath() -> pomBytes
                    artifact.pomSha512Path() -> sha512Hex(pomBytes).toByteArray(Charsets.UTF_8)
                    artifact.jarPath() -> jarBytes
                    artifact.jarSha512Path() -> sha512Hex(jarBytes).toByteArray(Charsets.UTF_8)
                    else -> null
                }
                if (payload == null) {
                    exchange.sendResponseHeaders(404, -1)
                    exchange.close()
                } else {
                    exchange.sendResponseHeaders(200, payload.size.toLong())
                    exchange.responseBody.use { it.write(payload) }
                }
            }
            server.executor = Executors.newCachedThreadPool()
            server.start()

            val executor = Executors.newFixedThreadPool(2)
            try {
                val baseUrl = "http://127.0.0.1:${server.address.port}"
                val fetcher = MavenArtifactFetcher(baseUrl, null, null, null, 0, tempRepo, executor)
                fetcher.fetchArtifact(artifact)

                val committedJar = File(tempRepo, artifact.jarPath())
                val committedPom = File(tempRepo, artifact.pomPath())
                assertTrue("Expected downloaded JAR to be committed", committedJar.isFile)
                assertTrue("Expected downloaded POM to be committed", committedPom.isFile)
                assertEquals(jarBytes.toList(), committedJar.readBytes().toList())
                assertEquals(4, requestCount.get())

                // Second call must hit local repository without extra HTTP calls
                fetcher.fetchArtifact(artifact)
                assertEquals(4, requestCount.get())
            } finally {
                executor.shutdownNow()
            }
        } finally {
            server.stop(0)
            tempRepo.deleteRecursively()
        }
    }

    @Test
    fun `maven dependency resolver resolves via local http server using maven repo local`() {
        val tempRepo = Files.createTempDirectory("maven-resolver-local-").toFile()
        val dep = DependencyJar("com.example.test", "resolver-sdk", "2.1.0")
        val artifact = MavenJarArtifact(dep)
        val pomBytes = "<project/>".toByteArray(Charsets.UTF_8)
        val jarBytes = "offline-loopback-jar".toByteArray(Charsets.UTF_8)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val previousLocalRepo = System.getProperty("maven.repo.local")
        try {
            server.createContext("/") { exchange ->
                val path = exchange.requestURI.path.removePrefix("/")
                val payload: ByteArray? = when (path) {
                    artifact.pomPath() -> pomBytes
                    artifact.pomSha512Path() -> sha512Hex(pomBytes).toByteArray(Charsets.UTF_8)
                    artifact.jarPath() -> jarBytes
                    artifact.jarSha512Path() -> sha512Hex(jarBytes).toByteArray(Charsets.UTF_8)
                    else -> null
                }
                if (payload == null) {
                    exchange.sendResponseHeaders(404, -1)
                    exchange.close()
                } else {
                    exchange.sendResponseHeaders(200, payload.size.toLong())
                    exchange.responseBody.use { it.write(payload) }
                }
            }
            server.executor = Executors.newCachedThreadPool()
            server.start()

            System.setProperty("maven.repo.local", tempRepo.absolutePath)
            val resolver = MavenDependencyResolver(
                "http://127.0.0.1:${server.address.port}",
                "local-test-repo",
                null,
                null,
                null,
                0
            )
            val urls = resolver.getLocalArtifactUrls(dep)
            assertEquals(1, urls.size)
            assertEquals("file", urls[0].protocol)
            val resolvedFile = File(urls[0].toURI())
            assertTrue(resolvedFile.isFile)
            assertEquals("offline-loopback-jar", resolvedFile.readText())
        } finally {
            if (previousLocalRepo == null) {
                System.clearProperty("maven.repo.local")
            } else {
                System.setProperty("maven.repo.local", previousLocalRepo)
            }
            server.stop(0)
            tempRepo.deleteRecursively()
        }
    }

    @Test
    fun `maven artifact fetcher fails cleanly on http 404 and 500 errors and sha512 mismatch`() {
        val tempRepo = Files.createTempDirectory("maven-repo-http-err-").toFile()
        val artifact404 = MavenJarArtifact(DependencyJar("com.example.test", "missing-lib", "1.0.0"))
        val artifact500 = MavenJarArtifact(DependencyJar("com.example.test", "broken-lib", "1.0.0"))
        val artifactBadHash = MavenJarArtifact(DependencyJar("com.example.test", "corrupt-lib", "1.0.0"))
        val pomBytes = "<project/>".toByteArray(Charsets.UTF_8)
        val jarBytes = "jar-content".toByteArray(Charsets.UTF_8)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/") { exchange ->
                val path = exchange.requestURI.path.removePrefix("/")
                when {
                    path.contains("missing-lib") -> {
                        exchange.sendResponseHeaders(404, -1)
                        exchange.close()
                    }
                    path.contains("broken-lib") -> {
                        val err = "Internal Server Error".toByteArray(Charsets.UTF_8)
                        exchange.sendResponseHeaders(500, err.size.toLong())
                        exchange.responseBody.use { it.write(err) }
                    }
                    path == artifactBadHash.pomPath() -> {
                        exchange.sendResponseHeaders(200, pomBytes.size.toLong())
                        exchange.responseBody.use { it.write(pomBytes) }
                    }
                    path == artifactBadHash.pomSha512Path() -> {
                        val hash = sha512Hex(pomBytes).toByteArray(Charsets.UTF_8)
                        exchange.sendResponseHeaders(200, hash.size.toLong())
                        exchange.responseBody.use { it.write(hash) }
                    }
                    path == artifactBadHash.jarPath() -> {
                        exchange.sendResponseHeaders(200, jarBytes.size.toLong())
                        exchange.responseBody.use { it.write(jarBytes) }
                    }
                    path == artifactBadHash.jarSha512Path() -> {
                        val badHash = "0".repeat(128).toByteArray(Charsets.UTF_8)
                        exchange.sendResponseHeaders(200, badHash.size.toLong())
                        exchange.responseBody.use { it.write(badHash) }
                    }
                    else -> {
                        exchange.sendResponseHeaders(404, -1)
                        exchange.close()
                    }
                }
            }
            server.executor = Executors.newCachedThreadPool()
            server.start()

            val executor = Executors.newFixedThreadPool(2)
            try {
                val baseUrl = "http://127.0.0.1:${server.address.port}"
                val fetcher = MavenArtifactFetcher(baseUrl, null, null, null, 0, tempRepo, executor)

                val err404 = runCatching { fetcher.fetchArtifact(artifact404) }.exceptionOrNull()
                assertTrue("Expected AssertionError on HTTP 404, got $err404", err404 is AssertionError)
                assertTrue(
                    "Expected FileNotFoundException cause on 404, got ${err404?.cause?.cause}",
                    hasCause(err404, FileNotFoundException::class.java)
                )
                assertFalse(File(tempRepo, artifact404.jarPath()).exists())

                val err500 = runCatching { fetcher.fetchArtifact(artifact500) }.exceptionOrNull()
                assertTrue("Expected AssertionError on HTTP 500, got $err500", err500 is AssertionError)
                assertTrue(
                    "Expected IOException cause on 500, got ${err500?.cause}",
                    hasCause(err500, IOException::class.java)
                )
                assertFalse(File(tempRepo, artifact500.jarPath()).exists())

                val errHash = runCatching { fetcher.fetchArtifact(artifactBadHash) }.exceptionOrNull()
                assertTrue("Expected AssertionError on SHA-512 mismatch, got $errHash", errHash is AssertionError)
                assertTrue(
                    "Expected SHA-512 mismatch message, got ${errHash?.message} / ${errHash?.cause?.message}",
                    (errHash?.message.orEmpty() + errHash?.cause?.message.orEmpty()).contains("SHA-512 mismatch")
                )
                assertFalse(File(tempRepo, artifactBadHash.jarPath()).exists())
            } finally {
                executor.shutdownNow()
            }
        } finally {
            server.stop(0)
            tempRepo.deleteRecursively()
        }
    }

    @Test
    fun `maven artifact fetcher fails cleanly on connection refused socket reset and timeout`() {
        val tempRepo = Files.createTempDirectory("maven-repo-net-fail-").toFile()
        val artifact = MavenJarArtifact(DependencyJar("com.example.test", "net-fail", "1.0.0"))
        val closedPort = ServerSocket(0).use { it.localPort }

        val executor = Executors.newFixedThreadPool(2)
        try {
            // 1. Connection refused on unbound local port -> AssertionError wrapping ConnectException
            val refusedFetcher = MavenArtifactFetcher(
                "http://127.0.0.1:$closedPort",
                null,
                null,
                null,
                0,
                tempRepo,
                executor
            )
            val errRefused = runCatching { refusedFetcher.fetchArtifact(artifact) }.exceptionOrNull()
            assertTrue("Expected AssertionError on ConnectException, got $errRefused", errRefused is AssertionError)
            assertTrue(
                "Expected ConnectException cause, got ${errRefused?.cause}",
                hasCause(errRefused, ConnectException::class.java) || hasCause(errRefused, IOException::class.java)
            )
            assertFalse(File(tempRepo, artifact.jarPath()).exists())

            // 2. Abrupt socket reset before response headers -> AssertionError wrapping IOException
            val resetServer = ServerSocket(0)
            val resetThread = Thread {
                while (!resetServer.isClosed) {
                    try {
                        val client = resetServer.accept()
                        client.close()
                    } catch (_: IOException) {
                        break
                    }
                }
            }.apply { isDaemon = true; start() }
            try {
                val resetFetcher = MavenArtifactFetcher(
                    "http://127.0.0.1:${resetServer.localPort}",
                    null,
                    null,
                    null,
                    0,
                    tempRepo,
                    executor
                )
                val errReset = runCatching { resetFetcher.fetchArtifact(artifact) }.exceptionOrNull()
                assertTrue("Expected AssertionError on socket reset, got $errReset", errReset is AssertionError)
                assertTrue(
                    "Expected IOException cause on socket reset, got ${errReset?.cause}",
                    hasCause(errReset, IOException::class.java)
                )
                assertFalse(File(tempRepo, artifact.jarPath()).exists())
            } finally {
                resetServer.close()
                resetThread.join(1000)
            }

            // 3. Stalled local socket triggers deterministic timeout cancellation & leaves local repo clean
            val stalledServer = ServerSocket(0)
            val openSockets = java.util.Collections.synchronizedList(mutableListOf<java.net.Socket>())
            val stalledThread = Thread {
                while (!stalledServer.isClosed) {
                    try {
                        val s = stalledServer.accept()
                        openSockets.add(s)
                    } catch (_: IOException) {
                        break
                    }
                }
            }.apply { isDaemon = true; start() }
            val callerThread = Thread.currentThread()
            val watchdog = Executors.newSingleThreadScheduledExecutor { r ->
                Thread(r, "fetch-timeout-watchdog").apply { isDaemon = true }
            }
            val stallPool = Executors.newFixedThreadPool(2) { r ->
                Thread(r, "stall-fetch-worker").apply { isDaemon = true }
            }
            try {
                watchdog.schedule({ callerThread.interrupt() }, 150L, TimeUnit.MILLISECONDS)
                val timeoutFetcher = MavenArtifactFetcher(
                    "http://127.0.0.1:${stalledServer.localPort}",
                    null,
                    null,
                    null,
                    0,
                    tempRepo,
                    stallPool
                )
                val errTimeout = runCatching { timeoutFetcher.fetchArtifact(artifact) }.exceptionOrNull()
                // Clear interrupt flag preserved by MavenArtifactFetcher catch block before subsequent assertions
                Thread.interrupted()
                assertTrue("Expected AssertionError on stalled timeout, got $errTimeout", errTimeout is AssertionError)
                assertTrue(
                    "Expected InterruptedException/TimeoutException cause, got ${errTimeout?.cause}",
                    hasCause(errTimeout, InterruptedException::class.java) ||
                        hasCause(errTimeout, TimeoutException::class.java) ||
                        hasCause(errTimeout, SocketTimeoutException::class.java)
                )
                assertFalse(File(tempRepo, artifact.jarPath()).exists())
            } finally {
                Thread.interrupted()
                watchdog.shutdownNow()
                synchronized(openSockets) { openSockets.forEach { runCatching { it.close() } } }
                stalledServer.close()
                stallPool.shutdownNow()
                stalledThread.join(1000)
            }
        } finally {
            executor.shutdownNow()
            tempRepo.deleteRecursively()
        }
    }

    @Test
    fun `github client http fetcher handles local http 200 404 500 timeout and network failure`() = runBlocking {
        val dao = InMemoryAetherDao()
        val vault = InMemorySecretStore(mapOf(GitHubAutonomousClient.GITHUB_PAT_ALIAS to "github_pat_local_test"))

        val mode = AtomicInteger(0) // 0=200, 1=404, 2=500, 3=slow-timeout
        val serverPool = Executors.newCachedThreadPool { r ->
            Thread(r, "local-gh-http").apply { isDaemon = true }
        }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/") { exchange ->
                val path = exchange.requestURI.path
                val currentMode = mode.get()
                if (currentMode == 3) {
                    runCatching { Thread.sleep(450) }
                }
                if (currentMode == 1) {
                    exchange.sendResponseHeaders(404, -1)
                    exchange.close()
                    return@createContext
                }
                if (currentMode == 2) {
                    val body = """{"message":"Upstream failure"}""".toByteArray(Charsets.UTF_8)
                    exchange.sendResponseHeaders(500, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                    return@createContext
                }

                when {
                    path.endsWith("/repos/Ashfaq61/Ather-online-earning-") -> {
                        val json = """{"full_name":"Ashfaq61/Ather-online-earning-","default_branch":"main","private":false,"open_issues_count":0,"html_url":"https://github.com/Ashfaq61/Ather-online-earning-","permissions":{"admin":false,"push":true,"pull":true}}""".toByteArray(Charsets.UTF_8)
                        exchange.responseHeaders.add("Content-Type", "application/json")
                        exchange.responseHeaders.add("X-Accepted-OAuth-Scopes", "repo, workflow")
                        exchange.sendResponseHeaders(200, json.size.toLong())
                        exchange.responseBody.use { it.write(json) }
                    }
                    path.endsWith("/actions/runs") -> {
                        val json = """
                            {"workflow_runs":[
                              {"id":555,"name":"Build & Verify AETHER AI APK","head_branch":"main","head_sha":"abc123def","status":"completed","conclusion":"success","html_url":"https://github.com/Ashfaq61/Ather-online-earning-/actions/runs/555"}
                            ]}
                        """.trimIndent().toByteArray(Charsets.UTF_8)
                        exchange.responseHeaders.add("Content-Type", "application/json")
                        exchange.sendResponseHeaders(200, json.size.toLong())
                        exchange.responseBody.use { it.write(json) }
                    }
                    path.endsWith("/actions/runs/555/jobs") -> {
                        val json = """{"jobs":[{"id":901,"name":"Build APK","status":"completed","conclusion":"failure","html_url":"https://github.com/Ashfaq61/Ather-online-earning-/actions/runs/555/job/901","steps":[{"name":"Run Unit Tests","status":"completed","conclusion":"failure"}]}]}""".toByteArray(Charsets.UTF_8)
                        exchange.responseHeaders.add("Content-Type", "application/json")
                        exchange.sendResponseHeaders(200, json.size.toLong())
                        exchange.responseBody.use { it.write(json) }
                    }
                    path.endsWith("/actions/runs/555/logs") -> {
                        val zipBytes = createZipWithEntry(
                            "1_Build APK.txt",
                            "Sample deterministic local CI failure log excerpt."
                        )
                        exchange.sendResponseHeaders(200, zipBytes.size.toLong())
                        exchange.responseBody.use { it.write(zipBytes) }
                    }
                    else -> {
                        exchange.sendResponseHeaders(404, -1)
                        exchange.close()
                    }
                }
            }
            server.executor = serverPool
            server.start()

            val localHttp = OkHttpClient.Builder()
                .connectTimeout(500, TimeUnit.MILLISECONDS)
                .readTimeout(150, TimeUnit.MILLISECONDS)
                .build()
            val baseUrl = "http://127.0.0.1:${server.address.port}"
            val client = GitHubAutonomousClient(
                dao = dao,
                vault = vault,
                ioDispatcher = Dispatchers.IO,
                baseUrl = baseUrl,
                httpClient = localHttp
            )

            // 1. Success (200 OK: repo verify + workflow runs + zipped logs)
            mode.set(0)
            val repoOk = client.verifyTokenAndPermissions("Ashfaq61/Ather-online-earning-", CeoLanguage.ENGLISH)
            assertEquals("GitHub local HTTP success failed: ${repoOk.message}", GitHubCallStatus.OK, repoOk.status)
            assertEquals("Ashfaq61/Ather-online-earning-", repoOk.fullName)

            val runsOk = client.fetchWorkflowRuns("Ashfaq61/Ather-online-earning-")
            assertEquals(GitHubCallStatus.OK, runsOk.status)
            assertEquals(1, runsOk.runs.size)
            assertEquals(555L, runsOk.runs.first().runId)

            val logsOk = client.readRunFailureReport("Ashfaq61/Ather-online-earning-", 555L, CeoLanguage.ENGLISH)
            assertEquals(GitHubCallStatus.OK, logsOk.status)
            assertTrue(logsOk.logExcerpt.contains("deterministic local CI failure log"))

            // 2. HTTP 404
            mode.set(1)
            val repo404 = client.verifyTokenAndPermissions("Ashfaq61/Ather-online-earning-", CeoLanguage.URDU)
            assertEquals(GitHubCallStatus.NOT_FOUND, repo404.status)

            // 3. HTTP 500
            mode.set(2)
            val runs500 = client.fetchWorkflowRuns("Ashfaq61/Ather-online-earning-")
            assertEquals(GitHubCallStatus.NETWORK_OR_API_ERROR, runs500.status)
            assertTrue(runs500.message.contains("500"))

            // 4. Read timeout on stalled local server -> NETWORK_OR_API_ERROR cleanly without crash
            mode.set(3)
            val timeoutRes = client.fetchWorkflowRuns("Ashfaq61/Ather-online-earning-")
            assertEquals(GitHubCallStatus.NETWORK_OR_API_ERROR, timeoutRes.status)
            assertTrue(timeoutRes.message.isNotBlank())

            // 5. Network failure (closed local port)
            val closedPort = ServerSocket(0).use { it.localPort }
            val closedClient = GitHubAutonomousClient(
                dao = dao,
                vault = vault,
                ioDispatcher = Dispatchers.IO,
                baseUrl = "http://127.0.0.1:$closedPort",
                httpClient = localHttp
            )
            val closedRes = closedClient.fetchWorkflowRuns("Ashfaq61/Ather-online-earning-")
            assertEquals(GitHubCallStatus.NETWORK_OR_API_ERROR, closedRes.status)
        } finally {
            server.stop(0)
            serverPool.shutdownNow()
        }
    }

    private fun sha512Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-512").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun createZipWithEntry(entryName: String, content: String): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(entryName))
            zos.write(content.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun hasCause(throwable: Throwable?, target: Class<out Throwable>): Boolean {
        var curr: Throwable? = throwable
        while (curr != null) {
            if (target.isInstance(curr)) return true
            curr = curr.cause
        }
        return false
    }
}
