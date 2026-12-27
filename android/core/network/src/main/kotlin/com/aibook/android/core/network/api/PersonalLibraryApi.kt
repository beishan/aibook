package com.aibook.android.core.network.api

import com.aibook.android.core.network.api.dto.BookDTO
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

@Serializable
data class LibraryPage<T>(
    val content: List<T>,
    val totalElements: Long,
    val number: Int,
    val size: Int
) {
    val hasMore: Boolean get() = (number.toLong() + 1) * size < totalElements
}

@Serializable
data class PersonalLibrary(
    val id: Long,
    val name: String,
    val description: String? = null,
    val bookCount: Long = 0,
    val lists: List<PersonalLibrary> = emptyList(),
    val config: PersonalLibraryConfig? = null
)

@Serializable
data class PersonalLibraryConfig(val cover: String? = null, val coverImage: String? = null)

@Serializable
data class PersonalLibraryHome(
    val continuing: List<BookDTO> = emptyList(),
    val featured: List<BookDTO> = emptyList(),
    val recent: List<BookDTO> = emptyList(),
    val lists: List<PersonalLibrary> = emptyList()
)

@Serializable
data class AddToLibraries(val libraryIds: List<Long>, val bookIds: List<Long>)

@Serializable
data class LibraryAddition(val status: String, val reason: String = "")

@Serializable
data class BookCategory(val id: Long, val name: String)

@Serializable
data class BookTag(val id: Long, val name: String)

@Serializable
data class ShelfPinChange(val keys: List<String>, val pinned: Boolean)

@Serializable
data class CloudViewPreference(
    val androidCloudViewMode: String? = null,
    val androidPageTurnMode: String? = null,
    val androidInkSettings: Map<String, Int>? = null,
    val androidMistDensity: Int? = null,
    val androidMistSpeed: Int? = null,
    val androidMistLayers: Int? = null,
    val androidMistDrift: Int? = null,
    val androidRippleCount: Int? = null,
    val androidRippleSpeed: Int? = null
)

interface PersonalLibraryApi {
    @GET("api/user/preferences/android-reader/{key}")
    suspend fun readerOptions(@Path("key") key: String): Map<String, String>

    @PUT("api/user/preferences/android-reader/{key}")
    suspend fun saveReaderOptions(
        @Path("key") key: String,
        @Body options: Map<String, String>
    ): Map<String, String>

    @GET("api/user/preferences")
    suspend fun cloudView(): CloudViewPreference

    @PUT("api/user/preferences")
    suspend fun saveCloudView(@Body preference: CloudViewPreference): CloudViewPreference

    @GET("api/user/preferences/android-shelf-pins")
    suspend fun shelfPins(): List<String>

    @PUT("api/user/preferences/android-shelf-pins")
    suspend fun changeShelfPins(@Body change: ShelfPinChange): List<String>


    @GET("api/categories")
    suspend fun categories(): List<BookCategory>

    @GET("api/tags")
    suspend fun tags(): List<BookTag>

    @GET("api/libraries")
    suspend fun libraries(
        @Query("keyword") keyword: String,
        @Query("page") page: Int
    ): LibraryPage<PersonalLibrary>

    @GET("api/libraries/{id}")
    suspend fun library(@Path("id") id: Long): PersonalLibrary

    @Streaming
    @GET("api/libraries/{id}/cover")
    suspend fun cover(@Path("id") id: Long): ResponseBody

    @GET("api/libraries/{id}/home")
    suspend fun home(@Path("id") id: Long): PersonalLibraryHome

    @GET("api/libraries/{id}/books")
    suspend fun books(
        @Path("id") id: Long,
        @Query("page") page: Int,
        @Query("keyword") keyword: String,
        @Query("favorites") favorites: Boolean,
        @Query("listId") listId: Long?
    ): LibraryPage<BookDTO>

    @POST("api/libraries/books")
    suspend fun add(@Body body: AddToLibraries): List<LibraryAddition>
}
