package com.aibook.android.core.network.api

import com.aibook.android.core.network.api.dto.BookDTO
import com.aibook.android.core.network.api.dto.BookPage
import com.aibook.android.core.network.api.dto.ProcessedContentResponse
import com.aibook.android.core.network.api.dto.StructuredChapterDTO
import com.aibook.android.core.network.api.dto.StructuredManifestDTO
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import com.aibook.android.core.network.api.dto.BookVersionDTO
import retrofit2.http.Path
import retrofit2.http.Query
import okhttp3.ResponseBody
import retrofit2.http.Streaming

interface BookApi {
    @GET("api/books/{id}/versions")
    suspend fun getVersions(@Path("id") id: Long): List<BookVersionDTO>

    @PUT("api/books/{id}/versions/{versionId}/selection")
    suspend fun selectVersion(
        @Path("id") id: Long,
        @Path("versionId") versionId: Long
    ): BookVersionDTO

    @GET("api/books")
    suspend fun getBooks(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("sortBy") sortBy: String = "createdAt",
        @Query("sortDir") sortDir: String = "desc",
        @Query("format") format: String? = null,
        @Query("status") status: String? = null,
        @Query("keyword") keyword: String? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("includeChildren") includeChildren: Boolean = false,
        @Query("tagId") tagId: Long? = null
    ): BookPage

    @GET("api/books/search")
    suspend fun searchBooks(
        @Query("keyword") keyword: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): BookPage

    @GET("api/books/favorites")
    suspend fun getFavoriteBooks(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): BookPage

    @GET("api/books/{id}")
    suspend fun getBookById(@Path("id") id: Long): BookDTO

    @POST("api/books/{id}/open")
    suspend fun recordBookOpen(
        @Path("id") id: Long,
        @Query("versionId") versionId: Long? = null
    )

    @Streaming
    @GET("api/books/{id}/content")
    suspend fun getBookContent(
        @Path("id") id: Long,
        @Query("versionId") versionId: Long? = null
    ): ResponseBody

    @GET("api/books/{id}/content-processed")
    suspend fun getProcessedContent(
        @Path("id") id: Long,
        @Query("versionId") versionId: Long? = null
    ): ProcessedContentResponse

    @retrofit2.http.POST("api/books/{id}/structured/search")
    suspend fun searchStructured(
        @Path("id") id: Long,
        @Query("versionId") versionId: Long,
        @retrofit2.http.Body request: Map<String, String>
    ): com.aibook.android.core.network.api.dto.StructuredSearchResult

    @GET("api/books/{id}/structured/manifest")
    suspend fun getStructuredManifest(
        @Path("id") id: Long,
        @Query("versionId") versionId: Long? = null
    ): StructuredManifestDTO

    @GET("api/books/{id}/structured/chapters/{chapterId}")
    suspend fun getStructuredChapter(
        @Path("id") id: Long,
        @Path("chapterId") chapterId: Long,
        @Query("versionId") versionId: Long? = null
    ): StructuredChapterDTO
}
