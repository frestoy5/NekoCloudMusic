package top.aryun.cloudmusic.core.net

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import top.aryun.cloudmusic.util.JsonUtil
import top.aryun.cloudmusic.util.NPLogger
import top.aryun.cloudmusic.util.readBytesLimited
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** 酷狗接口响应。[status] 为 HTTP 状态码，业务失败（status=0 或 error_code≠0）映射为 502。 */
class KugouResponse(
    val status: Int,
    val body: JSONObject,
    val rawBytes: ByteArray? = null,
)

/**
 * 酷狗接口传输层。
 *
 * 协议（签名、参数、端点）对齐 `top.ghhccghk.multiplatform.kugouapi`（MIT）的实现，
 * 用 OkHttp 自行实现而不引入该 SDK，避免其传递依赖与环境冲突。
 *
 * 鉴权靠签名而非 Cookie，因此这里不像 [NeteaseClient] 那样维护 CookieJar，
 * 只保存设备标识与登录凭证（`guid`/`mid`/`dfid`/`token`/`userid` 等）。
 */
class KugouClient(private val context: Context) {

    private companion object {
        const val DEFAULT_BASE = "https://gateway.kugou.com"
        const val LOGIN_BASE = "https://login-user.kugou.com"
        const val LOGIN_API_BASE = "http://login.user.kugou.com"
        const val LOGIN_RETRY_BASE = "https://loginserviceretry.kugou.com"
        const val VIP_BASE = "https://kugouvip.kugou.com"
        const val REGISTER_BASE = "https://userservice.kugou.com"
        const val MAX_RESPONSE_BYTES = 8L * 1024L * 1024L
        const val TAG = "KugouClient"
        const val LITE_T1_KEY = "5e4ef500e9597fe004bd09a46d8add98"
        const val LITE_T1_IV = "04bd09a46d8add98"
        const val LITE_T2_KEY = "fd14b35e3f81af3817a20ae7adae7020"
        const val LITE_T2_IV = "17a20ae7adae7020"
        const val T2_FIXED_HASH = "0f607264fc6318a92b9e13c65db7cd3c"
        const val LOGIN_UA = "Android16-1070-11440-130-0-LOGIN-wifi"
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    /** 设备标识与登录凭证，按源持久化（见 SessionStore.cookieMap）。 */
    private val jar = linkedMapOf<String, String>()

    @Volatile
    private var registered = false

    init {
        ensureIdentity()
    }

    // ---------- 凭证 ----------

    fun seed(cookies: Map<String, String>) {
        jar.clear()
        jar.putAll(cookies)
        ensureIdentity()
        registered = jar["dfid"].orEmpty().isNotEmpty() && jar["dfid"] != "-"
    }

    fun cookies(): Map<String, String> = LinkedHashMap(jar)

    fun isLoggedIn(): Boolean =
        !jar["token"].isNullOrBlank() && !jar["userid"].isNullOrBlank() && jar["userid"] != "0"

    /** 写入登录凭证（扫码 / 手机号登录确认后调用）。 */
    fun saveLogin(
        token: String,
        userid: String,
        t1: String = "",
        vipType: String = "",
        vipToken: String = "",
    ) {
        jar["token"] = token
        jar["userid"] = userid
        if (t1.isNotBlank()) jar["t1"] = t1
        if (vipType.isNotBlank()) jar["vip_type"] = vipType
        if (vipToken.isNotBlank()) jar["vip_token"] = vipToken
    }

    // ---------- 设备标识 ----------

    /**
     * guid 由稳定的设备指纹派生，保证重装/清数据后仍是同一台设备，
     * 避免每次冷启动都重新注册设备。mid = 十进制大整数形式的 MD5(guid)。
     */
    private fun ensureIdentity() {
        if (jar["KUGOU_API_GUID"].isNullOrBlank()) {
            val androidId = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
            val seed = "$androidId:${Build.BRAND}:${Build.DEVICE}:${Build.MODEL}:${Build.FINGERPRINT}"
            val guid = KugouCrypto.md5(seed)
            jar["KUGOU_API_GUID"] = guid
            jar["KUGOU_API_MID"] = KugouCrypto.midFromGuid(guid)
        }
        val androidSeed = jar["KUGOU_API_GUID"].orEmpty()
        if (jar["KUGOU_API_DEV"].isNullOrBlank() || jar["KUGOU_API_DEV"].orEmpty().length != 16) {
            jar["KUGOU_API_DEV"] = randomString(16).uppercase()
        }
        if (jar["KUGOU_API_MAC"].isNullOrBlank() || jar["KUGOU_API_MAC"].orEmpty().length != 32) {
            // 与 E-cells 的 install_mac 对齐：稳定 32 位 hex，而不是冒号分隔的网卡地址。
            jar["KUGOU_API_MAC"] = KugouCrypto.md5("$androidSeed:mac")
        }
        if (jar["dfid"].isNullOrBlank()) {
            jar["dfid"] = "-"
        }
    }

    private fun randomString(len: Int): String =
        buildString { repeat(len) { append(Random.nextInt(10, 36).toString(36)) } }

    /** 首次使用（dfid 为空）时注册设备，成功后 dfid 落地。 */
    suspend fun ensureRegistered() {
        if (registered) return
        registered = true
        runCatching { registerDev() }
            .onFailure { NPLogger.w(TAG, "设备注册失败：${it.message}") }
    }

    private suspend fun registerDev() {
        val guid = jar["KUGOU_API_GUID"].orEmpty()
        val userid = jar["userid"].orEmpty().ifBlank { "0" }
        val token = jar["token"].orEmpty()

        val device = loadDeviceInfo()
        val payload = linkedMapOf<String, Any?>(
            "availableRamSize" to device.availableRam,
            "availableRomSize" to device.availableRom,
            "availableSDSize" to device.availableSd,
            "basebandVer" to "",
            "batteryLevel" to device.batteryLevel,
            "batteryStatus" to device.batteryStatus,
            "brand" to Build.BRAND,
            "buildSerial" to Build.DEVICE,
            "device" to Build.DEVICE,
            "imei" to guid,
            "imsi" to "",
            "manufacturer" to Build.MANUFACTURER,
            "uuid" to guid,
            "accelerometer" to false, "accelerometerValue" to "",
            "gravity" to false, "gravityValue" to "",
            "gyroscope" to false, "gyroscopeValue" to "",
            "light" to false, "lightValue" to "",
            "magnetic" to false, "magneticValue" to "",
            "orientation" to false, "orientationValue" to "",
            "pressure" to false, "pressureValue" to "",
            "step_counter" to false, "step_counterValue" to "",
            "temperature" to false, "temperatureValue" to "",
        )

        val seed = randomString(6).lowercase()
        val md5Seed = KugouCrypto.md5(seed)
        val aesKey = md5Seed.substring(0, 16)
        val aesIv = md5Seed.substring(16, 32)
        val encrypted = KugouCrypto.aesEncryptBase64(JsonUtil.toJson(payload), aesKey, aesIv)

        val rsaPlain = JsonUtil.toJson(
            linkedMapOf("aes" to seed, "uid" to userid.toLongOrNull().orZero(), "token" to token)
        )

        val response = execute(
            path = "/risk/v2/r_register_dev",
            params = mapOf("part" to 1, "platid" to 1, "p" to KugouCrypto.rsaEncryptPkcs1(rsaPlain.toByteArray())),
            data = encrypted,
            method = "POST",
            baseUrl = REGISTER_BASE,
            rawResponse = true,
        )
        if (response.status != 200) {
            throw IOException("设备注册失败：HTTP ${response.status}")
        }
        val raw = response.rawBytes ?: throw IOException("设备注册响应为空")
        val decrypted = runCatching {
            KugouCrypto.aesDecryptBase64(Base64.encodeToString(raw, Base64.NO_WRAP), aesKey, aesIv)
        }.getOrElse { throw IOException("设备注册响应解密失败：${it.message}") }
        val dfid = JSONObject(decrypted).optJSONObject("data")?.optString("dfid").orEmpty()
        if (dfid.isBlank()) throw IOException("设备注册未返回 dfid")
        jar["dfid"] = dfid
        NPLogger.d(TAG, "设备注册成功")
    }

    private fun Long?.orZero(): Long = this ?: 0L

    private data class DeviceInfo(
        val availableRam: Long,
        val availableRom: Long,
        val availableSd: Long,
        val batteryLevel: Int,
        val batteryStatus: Int,
    )

    private fun loadDeviceInfo(): DeviceInfo {
        val memInfo = ActivityManager.MemoryInfo()
        runCatching {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.getMemoryInfo(memInfo)
        }
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        return DeviceInfo(
            availableRam = memInfo.availMem,
            availableRom = runCatching {
                StatFs(Environment.getDataDirectory().path)
                    .let { it.availableBlocksLong * it.blockSizeLong }
            }.getOrDefault(0L),
            availableSd = runCatching {
                StatFs(Environment.getExternalStorageDirectory().path)
                    .let { it.availableBlocksLong * it.blockSizeLong }
            }.getOrDefault(0L),
            batteryLevel = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100,
            batteryStatus = if (battery?.isCharging == true) 2 else 3,
        )
    }

    // ---------- 请求 ----------

    /**
     * 发起一次酷狗请求。
     *
     * @param data 请求体：`String` 为原始体（不参与 JSON 序列化），`JSONObject` 为 JSON 体；
     *             两者都会作为签名里的 dataStr（`String` 直接使用）。
     * @param web 使用 web 签名（扫码登录相关接口），默认 android 签名。
     * @param encryptKey 取链接口需要，追加 `key` 参数。
     */
    private suspend fun execute(
        path: String,
        params: Map<String, Any?>,
        data: Any? = null,
        rawData: ByteArray? = null,
        method: String = "GET",
        baseUrl: String = DEFAULT_BASE,
        headers: Map<String, String> = emptyMap(),
        web: Boolean = false,
        encryptKey: Boolean = false,
        rawResponse: Boolean = false,
        includeDefaults: Boolean = true,
        signRequest: Boolean = true,
    ): KugouResponse = withContext(Dispatchers.IO) {
        // 首次请求前先注册设备拿到 dfid：dfid 参与每个请求的签名与请求头。
        ensureRegistered()
        val dfid = jar["dfid"].orEmpty()
        val mid = jar["KUGOU_API_MID"].orEmpty()
        val token = jar["token"].orEmpty()
        val userid = jar["userid"].orEmpty().ifBlank { "0" }
        val clientTime = System.currentTimeMillis() / 1000

        val all = linkedMapOf<String, Any?>()
        if (includeDefaults) {
            all["dfid"] = dfid
            all["mid"] = mid
            all["uuid"] = "-"
            all["appid"] = KugouCrypto.APP_ID
            all["clientver"] = KugouCrypto.CLIENT_VERSION
            all["clienttime"] = clientTime
            if (token.isNotEmpty()) all["token"] = token
            all["userid"] = userid
        }
        all.putAll(params)

        // 签名里的 dataStr 就是请求体的紧凑 JSON；org.json 的转义与 kotlinx 一致，
        // 因此 JSONObject.toString() 与 SDK 端序列化结果逐字节相同。
        val dataStr = when (data) {
            null -> ""
            is String -> data
            is JSONObject -> data.toString()
            else -> error("不支持的请求体类型：${data::class.java.name}")
        }

        if (encryptKey && !all.containsKey("key")) {
            all["key"] = KugouCrypto.signKey(
                hash = all["hash"].toString(),
                mid = mid,
                userid = userid,
            )
        }
        if (signRequest && !all.containsKey("signature")) {
            all["signature"] = when {
                web -> KugouCrypto.signWeb(all)
                rawData != null -> KugouCrypto.signAndroidBinary(all, rawData)
                else -> KugouCrypto.signAndroid(all, dataStr)
            }
        }

        val urlBuilder = (baseUrl.trimEnd('/') + "/" + path.trimStart('/'))
            .toHttpUrl().newBuilder()
        all.forEach { (k, v) -> urlBuilder.addQueryParameter(k, KugouCrypto.normalize(v)) }
        val url = urlBuilder.build().toString()

        val body = when (data) {
            null -> rawData?.toRequestBody(null)
            is String -> rawData?.toRequestBody(null) ?: data.toRequestBody(null)
            else -> rawData?.toRequestBody(null)
                ?: dataStr.toRequestBody("application/json; charset=utf-8".toMediaType())
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", KugouCrypto.USER_AGENT)
            .header("dfid", dfid)
            .header("clienttime", clientTime.toString())
            .header("mid", mid)
            .header(
                "Cookie",
                "userid=$userid; token=$token; vip_type=${jar["vip_type"].orEmpty().ifBlank { "0" }}; " +
                    "vip_token=${jar["vip_token"].orEmpty()}",
            )
        headers.forEach { (k, v) -> requestBuilder.header(k, v) }

        val request = if (method == "POST") {
            requestBuilder.post(body ?: "".toRequestBody(null)).build()
        } else {
            requestBuilder.get().build()
        }

        okHttpClient.newCall(request).execute().use { response ->
            val bytes = response.body?.byteStream()?.readBytesLimited(MAX_RESPONSE_BYTES) ?: ByteArray(0)
            val httpStatus = response.code
            if (rawResponse) {
                return@use KugouResponse(httpStatus, JSONObject(), bytes)
            }
            val text = String(bytes, Charsets.UTF_8)
            val parsed = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
            val businessStatus = if (parsed.has("status")) parsed.optInt("status") else null
            val errorCode = if (parsed.has("error_code")) parsed.optInt("error_code") else null
            val status = if (businessStatus == 0 || (errorCode != null && errorCode != 0)) {
                502
            } else {
                httpStatus
            }
            if (status != 200) {
                NPLogger.d(TAG, "$path -> status=$status（HTTP $httpStatus）")
            }
            KugouResponse(status, parsed)
        }
    }

    // ---------- 业务接口 ----------

    /** 搜索歌曲。返回 `body.data.lists` 与 `body.data.total`。 */
    suspend fun search(keyword: String, page: Int, pageSize: Int): KugouResponse = execute(
        path = "/v3/search/song",
        params = mapOf(
            "albumhide" to 0,
            "iscorrection" to 1,
            "keyword" to keyword,
            "nocollect" to 0,
            "page" to page,
            "pagesize" to pageSize,
            "platform" to "AndroidFilter",
        ),
        headers = mapOf("x-router" to "complexsearch.kugou.com", "kg-tid" to "1"),
    )

    /** 取播放链接，返回 `body.url[0]`（失败时可回退 `body.backupUrl[0]`）。 */
    suspend fun songUrl(hash: String, albumAudioId: String, quality: String): KugouResponse = execute(
        path = "/v5/url",
        params = mapOf(
            "album_id" to 0,
            "area_code" to 1,
            "hash" to hash.lowercase(),
            "ssa_flag" to "is_fromtrack",
            "version" to KugouCrypto.CLIENT_VERSION,
            "page_id" to 967177915,
            "quality" to quality,
            "album_audio_id" to albumAudioId,
            "behavior" to "play",
            "pid" to 411,
            "cmd" to 26,
            "pidversion" to 3001,
            "IsFreePart" to 0,
            "ppage_id" to "356753938,823673182,967485191",
            "cdnBackup" to 1,
            "module" to "",
            "kcard" to 0,
        ),
        headers = mapOf("x-router" to "trackercdn.kugou.com"),
        encryptKey = true,
    )

    /**
     * 当前登录用户信息，返回 `body.data`。
     * `p` 用无填充 RSA 加密 `{clienttime, token}`，字段名酷狗未公开文档，交由上层容错解析。
     */
    suspend fun userDetail(): KugouResponse {
        val userid = jar["userid"].orEmpty().ifBlank { "0" }
        val token = jar["token"].orEmpty()
        val now = System.currentTimeMillis() / 1000
        val p = KugouCrypto.rsaEncryptRaw(
            JsonUtil.toJson(linkedMapOf<String, Any?>("clienttime" to now, "token" to token))
                .toByteArray(Charsets.UTF_8),
        )
        return execute(
            path = "/v3/get_my_info",
            params = mapOf("plat" to 1),
            data = JSONObject().apply {
                put("visit_time", now)
                put("userid", userid)
                put("usertype", 1)
                put("p", p)
            },
            method = "POST",
            headers = mapOf("x-router" to "usercenter.kugou.com"),
        )
    }

    /** 听歌等级 / 累计时长（概念版 v2/lite 协议）。 */
    suspend fun userGradeInfo(): KugouResponse {
        val now = System.currentTimeMillis() / 1000
        val userid = jar["userid"].orEmpty().toLongOrNull() ?: 0L
        val mid = jar["KUGOU_API_MID"].orEmpty().ifBlank { "-" }
        val uuid = jar["KUGOU_API_GUID"].orEmpty().ifBlank { "-" }
        val dfid = jar["dfid"].orEmpty().ifBlank { "-" }
        val p = KugouCrypto.rsaEncryptRaw(
            JsonUtil.toJson(
                linkedMapOf<String, Any?>("clienttime" to now, "userid" to userid),
            ).toByteArray(Charsets.UTF_8),
        ).uppercase()
        val key = KugouCrypto.md5(
            "${KugouCrypto.APP_ID}${KugouCrypto.ANDROID_SALT}${KugouCrypto.CLIENT_VERSION}$now",
        )
        val body = JSONObject().apply {
            put("mid", mid)
            put("type", 1)
            put("uuid", uuid)
            put("userid", userid)
            put("p", p)
            put("appid", KugouCrypto.APP_ID.toString())
            put("clientver", KugouCrypto.CLIENT_VERSION.toString())
            put("clienttime", now)
            put("key", key)
        }
        val thash = String.format("%07x", now and 0x0FFF_FFFFL)
        return execute(
            path = "/v2/get_grade_info",
            params = mapOf("dfid" to dfid),
            data = body.toString(),
            method = "POST",
            baseUrl = "http://userinfo.user.kugou.com",
            headers = mapOf(
                "Content-Type" to "text/plain; charset=ISO-8859-1",
                "User-Agent" to "Android15-1070-11440-201-0-get_user_grade_info-wifi",
                "KG-THash" to thash,
                "KG-Rec" to "1",
                "KG-RC" to "1",
            ),
            includeDefaults = false,
            signRequest = false,
        )
    }

    /** 当前账号的登录设备列表。 */
    suspend fun loginDevices(): KugouResponse {
        val now = System.currentTimeMillis()
        val userid = jar["userid"].orEmpty().toLongOrNull() ?: 0L
        val token = jar["token"].orEmpty()
        val tempKey = UUID.randomUUID().toString().replace("-", "").take(16)
        val pkPlain = JsonUtil.toJson(
            linkedMapOf<String, Any?>("clienttime_ms" to now, "key" to tempKey),
        )
        val paramsPlain = JsonUtil.toJson(linkedMapOf<String, Any?>("token" to token))
        return execute(
            path = "/v2/get_dev",
            params = emptyMap(),
            data = JSONObject().apply {
                put("plat", 1)
                put("userid", userid)
                put("clienttime_ms", now)
                put("pk", KugouCrypto.rsaEncryptRaw(pkPlain.toByteArray(Charsets.UTF_8)).uppercase())
                put("params", KugouCrypto.aesEncryptHexWithTempKey(paramsPlain, tempKey))
            },
            method = "POST",
            baseUrl = "https://userinfoservice.kugou.com",
        )
    }

    /** 内容黑名单列表（label: song / singer）。 */
    suspend fun blacklistList(label: String, page: Int = 1, pagesize: Int = 30): KugouResponse {
        val now = System.currentTimeMillis() / 1000
        val token = jar["token"].orEmpty()
        val userid = jar["userid"].orEmpty().toLongOrNull() ?: 0L
        val safeLabel = if (label == "singer") "singer" else "song"
        val p = KugouCrypto.rsaEncryptRaw(
            JsonUtil.toJson(
                linkedMapOf<String, Any?>("clienttime" to now, "token" to token),
            ).toByteArray(Charsets.UTF_8),
        )
        return execute(
            path = "/v2/get_list_items",
            params = emptyMap(),
            data = JSONObject().apply {
                put("userid", userid)
                put("source", if (safeLabel == "singer") 4 else 3)
                put("label", safeLabel)
                put("p", p)
                put("page", page.coerceAtLeast(1))
                put("pagesize", pagesize.coerceIn(1, 500))
            },
            method = "POST",
            baseUrl = "https://relationuser.kugou.com",
            headers = mapOf("KG-TID" to "473"),
        )
    }

    /** 听歌偏好（性别 / 年龄段 / 语言 / 风格等）。 */
    suspend fun userPreference(): KugouResponse {
        val now = System.currentTimeMillis() / 1000
        val userid = jar["userid"].orEmpty().toLongOrNull() ?: 0L
        val token = jar["token"].orEmpty()
        val mid = jar["KUGOU_API_MID"].orEmpty().ifBlank { "-" }
        val dfid = jar["dfid"].orEmpty().ifBlank { "-" }
        val uuid = jar["KUGOU_API_GUID"].orEmpty().ifBlank { "-" }
        val tempKey = UUID.randomUUID().toString().replace("-", "").take(16)
        val pPlain = JsonUtil.toJson(
            linkedMapOf<String, Any?>("key" to tempKey, "clienttime" to now.toString()),
        )
        val paramsPlain = JsonUtil.toJson(linkedMapOf<String, Any?>("token" to token))
        return execute(
            path = "/userpreferservice/v1/get_user_conf",
            params = mapOf(
                "appid" to KugouCrypto.APP_ID,
                "clientver" to KugouCrypto.CLIENT_VERSION,
                "clienttime" to now,
                "mid" to mid,
                "dfid" to dfid,
                "uuid" to uuid,
            ),
            data = JSONObject().apply {
                put("plat", 1)
                put("userid", userid)
                put("p", KugouCrypto.rsaEncryptPkcs1(pPlain.toByteArray(Charsets.UTF_8)))
                put("params", KugouCrypto.aesEncryptHexWithTempKey(paramsPlain, tempKey))
            },
            method = "POST",
            includeDefaults = false,
        )
    }

    // ---------- 酷狗概念版会员 ----------

    /** 联合会员信息（含概念版 / 畅听 VIP 的到期时间）。 */
    suspend fun userVipDetail(): KugouResponse = execute(
        path = "/v1/get_union_vip",
        params = mapOf("busi_type" to "concept"),
        baseUrl = VIP_BASE,
    )

    /** 本月的每日会员领取记录。 */
    suspend fun vipReceiveHistory(): KugouResponse = execute(
        path = "/youth/v1/activity/get_month_vip_record",
        params = mapOf("latest_limit" to 100),
    )

    /** 领取当日听歌会员（领取后通常可再升级成概念版 VIP）。 */
    suspend fun dailyVip(): KugouResponse = execute(
        path = "/youth/v1/recharge/receive_vip_listen_song",
        params = mapOf("source_id" to "90139", "receive_day" to todayDate()),
        method = "POST",
    )

    /** 把当天已领取的会员升级成概念版 VIP。 */
    suspend fun upgradeVipReward(): KugouResponse = execute(
        path = "/youth/v1/listen_song/upgrade_vip_reward",
        params = mapOf("kugouid" to jar["userid"].orEmpty(), "ad_type" to 1),
        method = "POST",
    )

    // ---------- 手机号登录 ----------

    /** 发送登录验证码。 */
    suspend fun sendMobileCode(mobile: String): KugouResponse = execute(
        path = "/v7/send_mobile_code",
        params = emptyMap(),
        data = JSONObject().apply {
            put("businessid", 5)
            put("mobile", mobile)
            put("plat", 3)
        },
        method = "POST",
        baseUrl = LOGIN_API_BASE,
        headers = mapOf("User-Agent" to LOGIN_UA),
    )

    /**
     * 手机号 + 验证码登录酷狗概念版。
     *
     * 协议与 E-cells-Music / KuGouMusicApi 的 lite 登录一致：
     * t1/t2 用内置 lite 密钥加密，`params` 用随机 AES-256 密钥加密，`pk` 用
     * RSA 裸模幂加密临时密钥；响应里的 `secu_params` 再用同一临时密钥解密。
     */
    suspend fun loginByMobile(mobile: String, code: String, userId: String = ""): KugouResponse {
        val dateMs = System.currentTimeMillis()
        val t1 = KugouCrypto.aesEncryptHex("|$dateMs", LITE_T1_KEY, LITE_T1_IV)
        val t2Raw = "${jar["KUGOU_API_GUID"].orEmpty()}|$T2_FIXED_HASH|" +
            "${jar["KUGOU_API_MAC"].orEmpty()}|${jar["KUGOU_API_DEV"].orEmpty()}|$dateMs"
        val t2 = KugouCrypto.aesEncryptHex(t2Raw, LITE_T2_KEY, LITE_T2_IV)
        val tempKey = randomString(16).lowercase()
        val paramsEnc = KugouCrypto.aesEncryptHexWithTempKey(
            JsonUtil.toJson(linkedMapOf("mobile" to mobile, "code" to code)),
            tempKey,
        )
        val pk = KugouCrypto.rsaEncryptRaw(
            JsonUtil.toJson(linkedMapOf("clienttime_ms" to dateMs, "key" to tempKey))
                .toByteArray(Charsets.UTF_8),
        ).uppercase()
        val masked = if (mobile.length > 10) {
            mobile.take(2) + "*****" + mobile[10]
        } else {
            mobile
        }
        val body = JSONObject().apply {
            put("plat", 1)
            put("support_multi", 1)
            put("t1", t1)
            put("t2", t2)
            put("clienttime_ms", dateMs)
            put("mobile", masked)
            put("key", KugouCrypto.loginKey(dateMs))
            put("pk", pk)
            put("params", paramsEnc)
            put("dfid", "-")
            put("dev", jar["KUGOU_API_DEV"].orEmpty())
            put("gitversion", "5f0b7c4")
            val loginUser = userId.ifBlank { jar["userid"].orEmpty() }
            if (loginUser.isNotBlank() && loginUser != "0") put("userid", loginUser.toLongOrNull() ?: 0)
        }
        val response = execute(
            path = "/v7/login_by_verifycode",
            params = emptyMap(),
            data = body,
            method = "POST",
            baseUrl = LOGIN_RETRY_BASE,
            headers = mapOf(
                "support-calm" to "1",
                "User-Agent" to LOGIN_UA,
            ),
        )
        val merged = runCatching {
            val data = response.body.optJSONObject("data")
            val secu = data?.optString("secu_params").orEmpty()
                .ifBlank { response.body.optString("secu_params") }
            if (secu.isBlank()) response.body
            else {
                val plain = JSONObject(KugouCrypto.aesDecryptHexWithTempKey(secu, tempKey))
                // 酷狗概念版把 token/userid 放在 data 里；也同时并入顶层，
                // 让老调用方（以及扫码/手机号共用的解析）都能读到。
                data?.let { target ->
                    plain.keys().forEach { key ->
                        if (!target.has(key)) target.put(key, plain.opt(key))
                    }
                }
                plain.also { decrypted ->
                    val it = response.body.keys()
                    while (it.hasNext()) {
                        val key = it.next()
                        if (!decrypted.has(key)) decrypted.put(key, response.body.opt(key))
                    }
                }
            }
        }.getOrNull() ?: response.body
        return KugouResponse(response.status, merged)
    }

    private fun todayDate(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    /** 当前用户的歌单列表（含「我喜欢」系统歌单），返回 `body.data.info`。 */
    suspend fun userPlaylists(page: Int, pageSize: Int): KugouResponse {
        val userid = jar["userid"].orEmpty().ifBlank { "0" }
        val token = jar["token"].orEmpty()
        return execute(
            path = "/v7/get_all_list",
            params = mapOf("plat" to 1, "userid" to userid, "token" to token),
            data = JSONObject().apply {
                put("token", token)
                put("userid", userid)
                put("total_ver", 979)
                put("type", 2)
                put("page", page)
                put("pagesize", pageSize)
            },
            method = "POST",
            headers = mapOf("x-router" to "cloudlist.service.kugou.com"),
        )
    }

    /**
     * 云盘列表（`mcloudservice /v1/get_list`）。
     *
     * 请求体是 AES-128-CBC 的二进制密文，签名也按原始字节参与；响应同样可能是
     * 二进制密文，需要先用请求时的临时 key 解回来。协议对齐 E-cells-Music 的
     * `services/user.rs::user_cloud`。
     */
    suspend fun userCloud(page: Int, pageSize: Int): KugouResponse = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) return@withContext KugouResponse(401, JSONObject())
        val userid = jar["userid"].orEmpty().ifBlank { "0" }
        val token = jar["token"].orEmpty()
        val now = System.currentTimeMillis() / 1000
        val plainBody = JSONObject().apply {
            put("page", page)
            put("pagesize", pageSize)
            put("getkmr", 1)
        }.toString()
        val (cipherBase64, tempKey) = KugouCrypto.aesEncryptPlaylist(plainBody)
        val p = KugouCrypto.rsaEncryptPkcs1(
            JSONObject().apply {
                put("aes", tempKey)
                put("uid", userid)
                put("token", token)
            }.toString().toByteArray(Charsets.UTF_8),
        ).uppercase()
        val params = linkedMapOf<String, Any?>(
            "clienttime" to now,
            "mid" to jar["KUGOU_API_MID"].orEmpty(),
            "key" to KugouCrypto.loginKey(now),
            "clientver" to KugouCrypto.CLIENT_VERSION,
            "appid" to KugouCrypto.APP_ID,
            "p" to p,
        )
        val raw = execute(
            path = "/v1/get_list",
            params = params,
            rawData = Base64.decode(cipherBase64, Base64.NO_WRAP),
            method = "POST",
            baseUrl = "https://mcloudservice.kugou.com",
            headers = mapOf("Content-Type" to "application/json"),
            includeDefaults = false,
            rawResponse = true,
            signRequest = false,
        )
        val bytes = raw.rawBytes ?: ByteArray(0)
        var json = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull()
        // 可能是二进制密文，也可能是 base64 文本；两种都试一遍再解 AES。
        if (json == null || !json.has("list")) {
            val plain = runCatching {
                KugouCrypto.aesDecryptPlaylist(String(bytes, Charsets.UTF_8).trim(), tempKey)
            }.getOrNull() ?: runCatching {
                KugouCrypto.aesDecryptPlaylist(Base64.encodeToString(bytes, Base64.NO_WRAP), tempKey)
            }.getOrNull()
            json = plain?.let { runCatching { JSONObject(it) }.getOrNull() }
        }
        if (json == null) return@withContext KugouResponse(502, JSONObject(), bytes)
        val status = if (json.has("status") && json.optInt("status") !in listOf(1, 200)) 502 else 200
        val body = json.optJSONObject("data") ?: json
        KugouResponse(status, body, bytes)
    }

    /** 云盘歌曲播放地址；返回 JSON 里的 `url`。 */
    suspend fun cloudSongUrl(
        hash: String,
        albumAudioId: String,
        name: String,
    ): KugouResponse = execute(
        path = "/bsstrackercdngz/v2/query_musicclound_url",
        params = mapOf(
            "hash" to hash.lowercase(),
            "ssa_flag" to "is_fromtrack",
            "version" to "20102",
            "ssl" to "0",
            "album_audio_id" to albumAudioId.ifBlank { "0" },
            "pid" to 20026,
            "audio_id" to albumAudioId.ifBlank { "0" },
            "kv_id" to "2",
            "key" to KugouCrypto.cloudKey(hash, 20026),
            "bucket" to "musicclound",
            "name" to name,
            "with_res_tag" to "0",
        ),
    )

    /** 公开歌单曲目（按 global_collection_id）。 */
    suspend fun playlistTracks(globalCollectionId: String, page: Int, pageSize: Int): KugouResponse = execute(
        path = "/pubsongs/v2/get_other_list_file_nofilt",
        params = mapOf(
            "area_code" to 1,
            "begin_idx" to (page - 1) * pageSize,
            "plat" to 1,
            "type" to 1,
            "mode" to 1,
            "personal_switch" to 1,
            "extend_fields" to "abtags,hot_cmt,popularization",
            "pagesize" to pageSize,
            "global_collection_id" to globalCollectionId,
        ),
    )

    /** 私有/自建歌单曲目（按 listid）。 */
    suspend fun playlistTracksSelf(listId: String, page: Int, pageSize: Int): KugouResponse = execute(
        path = "/v4/get_list_all_file",
        params = emptyMap(),
        data = JSONObject().apply {
            put("listid", listId)
            put("userid", jar["userid"].orEmpty().ifBlank { "0" })
            put("area_code", 1)
            put("show_relate_goods", 0)
            put("pagesize", pageSize)
            put("allplatform", 1)
            put("show_cover", 1)
            put("type", 0)
            put("token", jar["token"].orEmpty())
            put("page", page)
        },
        method = "POST",
        headers = mapOf("x-router" to "cloudlist.service.kugou.com"),
    )

    // ---------- 歌词（公开接口，无需签名） ----------

    /** 不带签名的 GET（krcs / lyrics 歌词服务是公开接口）。 */
    private suspend fun rawGet(url: String): KugouResponse = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", KugouCrypto.USER_AGENT)
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            val bytes = response.body?.byteStream()?.readBytesLimited(MAX_RESPONSE_BYTES) ?: ByteArray(0)
            val parsed = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull() ?: JSONObject()
            KugouResponse(response.code, parsed)
        }
    }

    /** 按歌名/歌手检索歌词候选（body.candidates[].id/accesskey）。 */
    suspend fun lyricSearch(keyword: String, hash: String, durationMs: Long): KugouResponse {
        val builder = "https://krcs.kugou.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("ver", "1")
            .addQueryParameter("man", "yes")
            .addQueryParameter("client", "mobi")
            .addQueryParameter("keyword", keyword)
        if (hash.isNotBlank()) builder.addQueryParameter("hash", hash.lowercase())
        if (durationMs > 0L) builder.addQueryParameter("duration", durationMs.toString())
        return rawGet(builder.build().toString())
    }

    /** 下载歌词（body.content 为 base64 文本，fmt=lrc 时是明文 LRC）。 */
    suspend fun lyricDownload(id: String, accessKey: String): KugouResponse {
        val url = "https://lyrics.kugou.com/download".toHttpUrl().newBuilder()
            .addQueryParameter("ver", "1")
            .addQueryParameter("client", "pc")
            .addQueryParameter("id", id)
            .addQueryParameter("accesskey", accessKey)
            .addQueryParameter("fmt", "lrc")
            .addQueryParameter("charset", "utf8")
            .build()
            .toString()
        return rawGet(url)
    }

    /**
     * 下载 KRC（加密二进制，body.content 是 base64）。
     * 明文 LRC 里没有译文，中文译文只在 KRC 的 `language` 标签里，见 [KugouKrc]。
     */
    suspend fun lyricDownloadKrc(id: String, accessKey: String): KugouResponse {
        val url = "https://lyrics.kugou.com/download".toHttpUrl().newBuilder()
            .addQueryParameter("ver", "1")
            .addQueryParameter("client", "mobi")
            .addQueryParameter("id", id)
            .addQueryParameter("accesskey", accessKey)
            .addQueryParameter("fmt", "krc")
            .addQueryParameter("charset", "utf8")
            .build()
            .toString()
        return rawGet(url)
    }

    // ---------- 扫码登录 ----------

    /** 申请二维码 key。 */
    suspend fun createQrKey(): KugouResponse = execute(
        path = "/v2/qrcode",
        params = mapOf(
            "appid" to 1001,
            "clientver" to 11040,
            "type" to 1,
            "plat" to 4,
            "qrcode_txt" to "https://h5.kugou.com/apps/loginQRCode/html/index.html?appid=${KugouCrypto.APP_ID}&",
            "srcappid" to KugouCrypto.SRC_APP_ID,
        ),
        baseUrl = LOGIN_BASE,
        web = true,
    )

    /** 轮询二维码状态。data.token / data.userid 出现即登录成功。 */
    suspend fun checkQrCode(key: String): KugouResponse = execute(
        path = "/v2/get_userinfo_qrcode",
        params = mapOf(
            "plat" to 4,
            "appid" to KugouCrypto.APP_ID,
            "srcappid" to KugouCrypto.SRC_APP_ID,
            "qrcode" to key,
        ),
        baseUrl = LOGIN_BASE,
        web = true,
    )
}
