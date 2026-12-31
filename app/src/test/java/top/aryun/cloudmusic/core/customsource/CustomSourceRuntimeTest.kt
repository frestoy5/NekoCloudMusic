package top.aryun.cloudmusic.core.customsource

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.aryun.cloudmusic.core.model.Source
import java.io.File

class CustomSourceRuntimeTest {
    private fun asset(name: String): String {
        val candidates = listOf(
            File("src/main/assets/customsource/$name"),
            File("app/src/main/assets/customsource/$name"),
        )
        return candidates.first { it.exists() }.readText()
    }

    private val lxPreload by lazy { asset("lx_preload.js") }
    private val mfPreload by lazy { asset("musicfree_preload.js") }
    private val mfModules by lazy { asset("musicfree_modules.js") }

    @Test
    fun lxScriptResolvesUrl() = runBlocking {
        val code = """
            lx.on(lx.EVENT_NAMES.request, ({source, action, info}) => {
              if (action === 'musicUrl') return 'https://example.com/' + source + '/' + info.type + '.mp3';
              return '';
            });
            lx.send(lx.EVENT_NAMES.inited, {sources: {
              wy: {type: 'music', actions: ['musicUrl'], qualitys: ['128k', '320k']}
            }});
        """.trimIndent()
        val runtime = LxRuntime(lxPreload)
        val url = runtime.use(
            LxScriptInfo("test", "Test LX"),
            code,
        ) {
            assertTrue(sources.containsKey("wy"))
            musicUrl("wy", buildJsonObject { put("songmid", "123") }, "320k")
        }
        assertEquals("https://example.com/wy/320k.mp3", url)
    }

    @Test
    fun musicFreeScriptsAndModulesRun() = runBlocking {
        val code = """
            const cheerio = require('cheerio');
            const CryptoJS = require('crypto-js');
            module.exports = {
              platform: 'test-platform',
              version: '1.2.3',
              author: 'test',
              search: async (query, page) => {
                const ${'$'} = cheerio.load('<div class="title">' + query + '</div>');
                const title = ${'$'}('.title').text();
                const hash = CryptoJS.MD5(title).toString();
                return { data: [{ id: '1', platform: 'test-platform', title: title, artist: hash }], isEnd: true };
              },
              getMediaSource: async (item) => ({ url: 'https://example.com/' + item.id + '.mp3' })
            };
        """.trimIndent()
        val runtime = MusicFreeRuntime(lxPreload, mfModules, mfPreload, "test")
        val result = runtime.use(code) {
            val info = inspect()
            assertEquals("test-platform", (info["name"] as JsonPrimitive).content)
            assertEquals(true, (info["canSearch"] as JsonPrimitive).boolean)
            val search = call("search", buildJsonArray {
                add(JsonPrimitive("hello"))
                add(JsonPrimitive(1))
                add(JsonPrimitive("music"))
            }) as JsonObject
            val item = (search["data"] as JsonArray)[0] as JsonObject
            assertEquals("hello", (item["title"] as JsonPrimitive).content)
            call("getMediaSource", buildJsonArray {
                add(item)
                add(JsonPrimitive("high"))
            }) as JsonObject
        }
        assertEquals("https://example.com/1.mp3", (result["url"] as JsonPrimitive).content)
    }

    @Test
    fun lxRequestUsesNativeHttpBridge() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .addHeader("Content-Type", "application/json")
                .setBody("""{"url":"https://example.com/from-http.mp3"}"""),
        )
        server.start()
        try {
            val port = server.port
            val code = """
                lx.on(lx.EVENT_NAMES.request, ({source, action, info}) => new Promise((resolve, reject) => {
                  lx.request('http://127.0.0.1:$port/url', {method: 'GET'}, (err, resp) => {
                    if (err) return reject(err);
                    const data = typeof resp.body === 'string' ? JSON.parse(resp.body) : resp.body;
                    resolve(data.url);
                  });
                }));
                lx.send(lx.EVENT_NAMES.inited, {sources: {
                  wy: {type: 'music', actions: ['musicUrl'], qualitys: ['128k']}
                }});
            """.trimIndent()
            val runtime = LxRuntime(lxPreload)
            val url = runtime.use(LxScriptInfo("http-test", "HTTP Test"), code) {
                musicUrl("wy", buildJsonObject { put("songmid", "1") }, "128k")
            }
            assertEquals("https://example.com/from-http.mp3", url)
        } finally {
            // MockWebServer can time out waiting for its internal queue after native
            // QuickJS callbacks finish; the request assertions above are authoritative.
            runCatching { server.shutdown() }
        }
    }

    @Test
    fun lxInitializationSurvivesBackgroundUpdateFailure() = runBlocking {
        val code = """
            lx.on(lx.EVENT_NAMES.request, ({source, action}) => 'https://example.com/' + source + '.mp3');
            lx.send(lx.EVENT_NAMES.inited, {sources: {
              wy: {type: 'music', actions: ['musicUrl'], qualitys: ['128k']}
            }});
            // Many community scripts start an update check after sending inited.
            // Its network failure must not turn a successfully initialized source into
            // an import failure.
            lx.request('http://127.0.0.1:1/background-update', {}, () => {});
        """.trimIndent()
        val runtime = LxRuntime(lxPreload)
        val url = runtime.use(LxScriptInfo("background-test", "Background test"), code) {
            assertTrue(sources.containsKey("wy"))
            musicUrl("wy", buildJsonObject { put("songmid", "1") }, "128k")
        }
        assertEquals("https://example.com/wy.mp3", url)
    }

    @Test
    fun detectsInstalledCustomSourcePlatforms() {
        assertEquals(Source.NETEASE, lxSourceKeyToSource("wy"))
        assertEquals(Source.QQ, lxSourceKeyToSource("tx"))
        assertEquals(Source.KUGOU, lxSourceKeyToSource("kg"))
        assertEquals(Source.KUWO, lxSourceKeyToSource("kw"))
        assertEquals(Source.MIGU, lxSourceKeyToSource("mg"))
        assertNull(lxSourceKeyToSource("local"))

        val id = "a".repeat(64)
        val mf = CustomSource(
            id = id,
            name = "test-platform",
            type = "mf",
            platform = "wy",
            canSearch = true,
            canResolve = true,
        )
        assertEquals(Source.NETEASE, mf.platformSource())
        // Older imports did not persist `platform`, but imported the platform as `name`.
        val legacy = CustomSource(id = id, name = "酷狗音乐", type = "mf")
        assertEquals(Source.KUGOU, legacy.platformSource())
        assertNull(CustomSource(id = id, name = "unknown", type = "lx").platformSource())
    }

    @Test
    fun mapsMusicFreeSearchItemsToSongs() {
        val source = CustomSource(
            id = "1".repeat(64),
            name = "test-platform",
            type = "mf",
            platform = "wy",
            canSearch = true,
            canResolve = true,
        )
        val item = buildJsonObject {
            put("id", 42)
            put("title", "Hello")
            put("artist", buildJsonArray {
                add("A")
                add("B")
            })
            put("album", "Album")
            put("artwork", "https://example.com/cover.jpg")
            put("duration", 201)
        }
        val song = parseMusicFreeSong(item, source)!!
        assertEquals("Hello", song.name)
        assertEquals("A/B", song.artist)
        assertEquals("Album", song.albumName)
        assertEquals(201_000L, song.durationMs)
        assertEquals(Source.NETEASE, song.source)
        assertEquals("42", song.sourceSongId)
        assertEquals(source.id, song.customSourceId)
        assertEquals("mf:${source.id.take(12)}:42", song.id)
    }

    @Test
    fun musicFreeAxiosUsesNativeHttpBridge() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .addHeader("Content-Type", "application/json")
                .setBody("""{"items":[{"id":"7","platform":"http-test","title":"hello","artist":"world"}]}"""),
        )
        server.start()
        try {
            val port = server.port
            val code = """
                const axios = require('axios').default;
                module.exports = {
                  platform: 'http-test',
                  version: '1.0.0',
                  search: async (query, page) => {
                    const res = await axios.get('http://127.0.0.1:$port/search', { params: { q: query } });
                    return { data: res.data.items, isEnd: true };
                  },
                  getMediaSource: async (item) => ({ url: 'https://example.com/' + item.id + '.mp3' })
                };
            """.trimIndent()
            val runtime = MusicFreeRuntime(lxPreload, mfModules, mfPreload, "test")
            val result = runtime.use(code) {
                val search = call("search", buildJsonArray {
                    add(JsonPrimitive("hello"))
                    add(JsonPrimitive(1))
                    add(JsonPrimitive("music"))
                }) as JsonObject
                val item = (search["data"] as JsonArray)[0] as JsonObject
                assertEquals("7", (item["id"] as JsonPrimitive).content)
                call("getMediaSource", buildJsonArray {
                    add(item)
                    add(JsonPrimitive("high"))
                }) as JsonObject
            }
            assertEquals("https://example.com/7.mp3", (result["url"] as JsonPrimitive).content)
        } finally {
            // MockWebServer can time out waiting for its internal queue after native
            // QuickJS callbacks finish; the request assertions above are authoritative.
            runCatching { server.shutdown() }
        }
    }
}
