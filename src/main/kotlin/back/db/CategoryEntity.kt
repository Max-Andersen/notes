package back.db

import org.jetbrains.exposed.sql.Table

object CategoryEntity : Table("categories") {
    val id = integer("id").autoIncrement()
    val name = varchar("name", 100)

    override val primaryKey = PrimaryKey(id)
}