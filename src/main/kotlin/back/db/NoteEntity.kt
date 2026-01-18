package back.db

import kotlinx.datetime.Clock
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.kotlin.datetime.timestamp

object NoteEntity : Table("notes") {
    val id = integer("id").autoIncrement()
    val text = varchar("text", 1024)
    val createdAt = timestamp("created_at").default(Clock.System.now())
    val isFavorite = bool("is_favorite").default(false)

    val userId = integer("user_id").references(UserEntity.id)
    val categoryId = integer("category_id").references(CategoryEntity.id)

    override val primaryKey = PrimaryKey(id)
}
