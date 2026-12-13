package com.example.data.network

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object NetworkModule {
    const val USER_AGENT = "med34/3.1 (FOSS Universal Media, TV, Books & Audio Suite; Android)"

    @Volatile private var cacheDir: File? = null
    private val sharedPool = ConnectionPool(12, 5, TimeUnit.MINUTES)

    fun init(context: Context) {
        if (cacheDir == null) {
            cacheDir = File(context.applicationContext.cacheDir, "med34_http_cache")
        }
    }

    private fun baseClientBuilder(): OkHttpClient.Builder =
        OkHttpClient.Builder()
            .connectionPool(sharedPool)
            .dns(AdBlockDnsEngine.dns)
            .addInterceptor(AdBlockDnsEngine.adBlockInterceptor)
            .apply { cacheDir?.let { cache(Cache(it, 32L * 1024 * 1024)) } }
            .followRedirects(true)
            .followSslRedirects(true)

    // JSON API client — preserves caller Accept header if explicitly specified
    val okHttpClient: OkHttpClient by lazy {
        baseClientBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder().header("User-Agent", USER_AGENT)
                if (original.header("Accept") == null) {
                    builder.header("Accept", "application/json, */*;q=0.8")
                }
                chain.proceed(builder.build())
            }
            .build()
    }

    // Raw media / RSS / M3U / EPUB / text / WebDAV download client — NEVER forces Accept: application/json!
    val downloadClient: OkHttpClient by lazy {
        baseClientBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder().header("User-Agent", USER_AGENT)
                if (original.header("Accept") == null) {
                    builder.header("Accept", "*/*")
                }
                chain.proceed(builder.build())
            }
            .build()
    }

    private val moshi: Moshi by lazy { Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build() }
    private val moshiFactory by lazy { MoshiConverterFactory.create(moshi) }

    private inline fun <reified T> api(baseUrl: String): T =
        Retrofit.Builder().baseUrl(baseUrl).client(okHttpClient).addConverterFactory(moshiFactory).build().create(T::class.java)

    val internetArchiveApi: InternetArchiveApi by lazy { api("https://archive.org/") }
    val musicBrainzApi: MusicBrainzApi by lazy { api("https://musicbrainz.org/ws/2/") }
    val radioBrowserApi: RadioBrowserApi by lazy { api("https://de1.api.radio-browser.info/json/") }
    val lrcLibApi: LrcLibApi by lazy { api("https://lrclib.net/api/") }
    val peerTubeApi: PeerTubeApi by lazy { api("https://sepiasearch.org/") }
    val itunesPodcastApi: ItunesPodcastApi by lazy { api("https://itunes.apple.com/") }
    val celesTrakApi: CelesTrakApi by lazy { api("https://celestrak.org/") }
}
