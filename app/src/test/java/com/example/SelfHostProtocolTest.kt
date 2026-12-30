package com.example

import com.example.selfhost.BridgeInfo
import com.example.selfhost.SelfHostClipPayload
import com.example.selfhost.SelfHostConfig
import com.example.selfhost.SelfHostSecurity
import com.example.selfhost.SelfHostSocketClient
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SelfHostProtocolTest {

    @Test
    fun `maskPhoneDigits hides middle digits like bot mjs`() {
        assertEquals("connected 62…890 ok", SelfHostSecurity.maskPhoneDigits("connected 6281234567890 ok"))
        assertEquals("short 1234567 kept", SelfHostSecurity.maskPhoneDigits("short 1234567 kept"))
    }

    @Test
    fun `activation code matches strict 9-char alphanumeric pattern`() {
        repeat(20) {
            val code = SelfHostSecurity.generateActivationCode()
            assertTrue("Expected valid code, got $code", SelfHostSecurity.isValidActivationCode(code))
        }
        assertFalse(SelfHostSecurity.isValidActivationCode("short"))
        assertFalse(SelfHostSecurity.isValidActivationCode("lowercase"))
        assertFalse(SelfHostSecurity.isValidActivationCode("ABC-123-X"))
    }

    @Test
    fun `tokenMatches compares exact tokens safely`() {
        val token = "a".repeat(64)
        assertTrue(SelfHostSecurity.tokenMatches(token, "a".repeat(64)))
        assertFalse(SelfHostSecurity.tokenMatches(token, "a".repeat(63) + "b"))
        assertFalse(SelfHostSecurity.tokenMatches(token, "short"))
        assertFalse(SelfHostSecurity.tokenMatches(token, null))
    }

    @Test
    fun `validateClips enforces canonical path confinement and bounds`() {
        val tempRoot = File(System.getProperty("java.io.tmpdir"), "sd_clips_test_${System.nanoTime()}").apply {
            mkdirs()
        }
        val insideFile = File(tempRoot, "clip.mp4").apply { writeBytes(ByteArray(128)) }
        val outsideFile = File(tempRoot.parentFile, "outside_${System.nanoTime()}.mp4").apply {
            writeBytes(ByteArray(128))
        }

        try {
            val valid = SelfHostSecurity.validateClips(
                listOf(SelfHostClipPayload(insideFile.absolutePath, 1080, 1920, 29, "QUJD")),
                tempRoot
            )
            assertTrue(valid.isSuccess)

            val escaped = SelfHostSecurity.validateClips(
                listOf(SelfHostClipPayload(outsideFile.absolutePath, 1080, 1920, 29)),
                tempRoot
            )
            assertTrue(escaped.isFailure)

            val traversal = SelfHostSecurity.validateClips(
                listOf(SelfHostClipPayload("${tempRoot.absolutePath}/../${outsideFile.name}", 1080, 1920, 29)),
                tempRoot
            )
            assertTrue(traversal.isFailure)

            val badDim = SelfHostSecurity.validateClips(
                listOf(SelfHostClipPayload(insideFile.absolutePath, 0, 1920, 10)),
                tempRoot
            )
            assertTrue(badDim.isFailure)
        } finally {
            insideFile.delete()
            outsideFile.delete()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `pairing rate limit matches bot mjs window and 429 block`() {
        val now = 1_000_000_000L
        // First attempt 10s ago -> must wait 30s gap
        val gapRetry = SelfHostSecurity.computePairingRetryAt(listOf(now - 10_000L), 0L, now)
        assertEquals(now + 20_000L, gapRetry)

        // Two attempts inside 10 min window -> must wait until oldest expires
        val windowRetry = SelfHostSecurity.computePairingRetryAt(
            listOf(now - 120_000L, now - 60_000L), 0L, now
        )
        assertEquals(now - 120_000L + SelfHostConfig.PAIRING_WINDOW_MS, windowRetry)

        // Explicit 429 block overrides window
        val blockUntil = now + SelfHostConfig.PAIRING_BLOCK_AFTER_429_MS
        assertEquals(blockUntil, SelfHostSecurity.computePairingRetryAt(emptyList(), blockUntil, now))
    }

    @Test
    fun `socket client completes token hello auth and sendToSelf over loopback`() = runBlocking {
        val token = "0123456789abcdef".repeat(4)
        val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val port = serverSocket.localPort

        val serverThread = thread(start = true) {
            serverSocket.use { srv ->
                srv.accept().use { client ->
                    val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))

                    // Expect hello
                    val hello = JSONObject(reader.readLine())
                    assertEquals("hello", hello.getString("cmd"))
                    assertEquals(token, hello.getString("token"))
                    val helloResp = JSONObject()
                        .put("id", hello.getLong("id"))
                        .put("ok", true)
                        .put(
                            "result",
                            JSONObject()
                                .put("linked", true)
                                .put("me", "6281234567890")
                                .put("connection", "open")
                        )
                    writer.write(helloResp.toString() + "\n")
                    writer.flush()

                    // Expect sendToSelf
                    val sendCmd = JSONObject(reader.readLine())
                    assertEquals("sendToSelf", sendCmd.getString("cmd"))
                    assertEquals(1, sendCmd.getJSONArray("clips").length())
                    val sendResp = JSONObject()
                        .put("id", sendCmd.getLong("id"))
                        .put("ok", true)
                        .put("result", JSONObject().put("sent", 1).put("to", "6281234567890"))
                    writer.write(sendResp.toString() + "\n")
                    writer.flush()
                }
            }
        }

        val client = SelfHostSocketClient()
        try {
            val status = client.connect(BridgeInfo("127.0.0.1", port, token)).getOrThrow()
            assertTrue(status.linked)
            assertEquals("6281234567890", status.me)

            val (sentCount, recipient) = client.sendToSelf(
                listOf(SelfHostClipPayload("/cache/processed/test.mp4", 1080, 1920, 29))
            ).getOrThrow()
            assertEquals(1, sentCount)
            assertEquals("6281234567890", recipient)
        } finally {
            client.disconnect()
            serverThread.join(2000)
        }
    }
}
