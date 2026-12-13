package com.iamskorpz.watchioiptv.data.xtream

import okhttp3.ResponseBody
import retrofit2.http.Streaming
import retrofit2.http.GET
import retrofit2.http.Query

interface XtreamApi {
    @GET("player_api.php")
    suspend fun playerInfo(
        @Query("username") username: String,
        @Query("password") password: String,
    ): XtreamPlayerInfoResponseDto

    @GET("player_api.php")
    @Streaming
    suspend fun liveCategories(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_categories",
    ): ResponseBody

    @GET("player_api.php")
    @Streaming
    suspend fun vodCategories(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_categories",
    ): ResponseBody

    @GET("player_api.php")
    @Streaming
    suspend fun seriesCategories(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_categories",
    ): ResponseBody

    @GET("player_api.php")
    @Streaming
    suspend fun liveStreams(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_streams",
    ): ResponseBody

    @GET("player_api.php")
    @Streaming
    suspend fun vodStreams(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_streams",
    ): ResponseBody

    @GET("player_api.php")
    suspend fun vodInfo(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_info",
        @Query("vod_id") vodId: String,
    ): XtreamVodInfoResponseDto

    @GET("player_api.php")
    @Streaming
    suspend fun series(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series",
    ): ResponseBody

    @GET("player_api.php")
    suspend fun seriesInfo(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_info",
        @Query("series_id") seriesId: String,
    ): XtreamSeriesInfoResponseDto
}
