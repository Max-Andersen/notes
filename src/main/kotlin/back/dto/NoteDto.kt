package back.dto

import kotlinx.serialization.Serializable

@Serializable
data class NoteResponseDto(
    val id: Int,
    val text: String,
    val createdAt: String,
    val isFavorite: Boolean,
    val categoryId: Int,
    val userId: Int
)

@Serializable
data class NoteCreateRequest(
    val text: String,
    val categoryId: Int
)

@Serializable
data class NoteUpdateRequest(
    val text: String? = null,
    val categoryId: Int? = null,
    val isFavorite: Boolean? = null
)

@Serializable
data class CategoryDto(
    val id: Int,
    val name: String
)
