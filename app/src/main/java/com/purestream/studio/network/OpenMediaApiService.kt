package com.purestream.studio.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface WikimediaVideoApiService {

    @GET("w/api.php")
    suspend fun searchVideos(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "search",
        @Query("gsrnamespace") namespace: Int = 6,
        @Query("gsrsearch") searchQuery: String,
        @Query("gsrlimit") limit: Int = 15,
        @Query("gsroffset") offset: Int = 0,
        @Query("prop") prop: String = "videoinfo|imageinfo",
        @Query("viprop") viProp: String = "derivatives|url|size|duration",
        @Query("iiprop") iiProp: String = "url",
        @Query("iiurlwidth") iiUrlWidth: Int = 640,
        @Query("format") format: String = "json",
        @Query("origin") origin: String = "*"
    ): WikimediaSearchResponse
}

interface InternetArchiveApiService {

    @GET("advancedsearch.php")
    suspend fun searchVideos(
        @Query("q") query: String,
        @Query("fl[]") fields: List<String> = listOf("identifier", "title", "creator", "description"),
        @Query("sort[]") sort: String = "downloads desc",
        @Query("rows") rows: Int = 25,
        @Query("page") page: Int = 1,
        @Query("output") output: String = "json"
    ): ArchiveSearchResponse

    @GET("metadata/{identifier}/files")
    suspend fun getItemFiles(
        @Path("identifier") identifier: String
    ): ArchiveFilesResponse
}

object RetrofitClient {

    private const val WIKIMEDIA_BASE_URL = "https://commons.wikimedia.org/"
    private const val ARCHIVE_BASE_URL = "https://archive.org/"

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "RSPstream/1.0 (Android; Media3 Hi-Res DSP Player)")
                .build()
            chain.proceed(request)
        }
        .addInterceptor(loggingInterceptor)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    val wikimediaVideoApiService: WikimediaVideoApiService by lazy {
        Retrofit.Builder()
            .baseUrl(WIKIMEDIA_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WikimediaVideoApiService::class.java)
    }

    val internetArchiveApiService: InternetArchiveApiService by lazy {
        Retrofit.Builder()
            .baseUrl(ARCHIVE_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(InternetArchiveApiService::class.java)
    }
}
