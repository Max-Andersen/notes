package back

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import back.db.CategoryEntity
import back.db.NoteEntity
import back.db.UserEntity
import back.dto.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.datetime.toJavaInstant
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import org.mindrot.jbcrypt.BCrypt
import java.time.format.DateTimeFormatter
import java.util.*

fun Application.configureRouting() {

    val secret = "my-super-secret-for-jwt"
    val issuer = "http://0.0.0.0:8085"
    val audience = "notes-users"

    routing {
        post("/register") {
            val userCredentials = call.receive<UserCredentials>()

            val userExists = transaction {
                UserEntity.select { UserEntity.username eq userCredentials.username }.count() > 0
            }
            if (userExists) {
                return@post call.respond(HttpStatusCode.Conflict, "Username already exists")
            }

            // Хэшируем пароль
            val hashedPassword = BCrypt.hashpw(userCredentials.password, BCrypt.gensalt())

            // Сохраняем нового пользователя в базу
            transaction {
                UserEntity.insert {
                    it[username] = userCredentials.username
                    it[password] = hashedPassword
                }
            }

            call.respond(HttpStatusCode.Created, mapOf("message" to "User registered successfully"))
        }

        post("/login") {
            val userCredentials = call.receive<UserCredentials>()

            val user = transaction {
                UserEntity.select { UserEntity.username eq userCredentials.username }.singleOrNull()
            }

            if (user == null || !BCrypt.checkpw(userCredentials.password, user[UserEntity.password])) {
                return@post call.respond(HttpStatusCode.Unauthorized, "Invalid username or password")
            }

            val token = JWT.create()
                .withAudience(audience)
                .withIssuer(issuer)
                .withClaim("userId", user[UserEntity.id].toString())
                .withClaim("username", user[UserEntity.username]) // Добавим username в токен
                .withExpiresAt(Date(System.currentTimeMillis() + 3_600_000 * 24)) // 24 часа
                .sign(Algorithm.HMAC256(secret))

            call.respond(LoginResponse(token))
        }

        authenticate("auth-jwt") {
            get("/categories") {
                val categories = transaction {
                    CategoryEntity.selectAll().map { CategoryDto(it[CategoryEntity.id], it[CategoryEntity.name]) }
                }
                call.respond(categories)
            }

            post("/notes") {
                val principal = call.principal<UserIdPrincipal>()!!
                val currentUserId = principal.name.toInt()
                val request = call.receive<NoteCreateRequest>()

                val newNote = transaction {
                    val newId = NoteEntity.insert {
                        it[text] = request.text
                        it[userId] = currentUserId
                        it[categoryId] = request.categoryId
                    } get NoteEntity.id
                    NoteEntity.select { NoteEntity.id eq newId }.single()
                }
                call.respond(HttpStatusCode.Created, newNote.toNoteResponseDto())
            }

            get("/notes") {
                val principal = call.principal<UserIdPrincipal>()!!
                val currentUserId = principal.name.toInt()

                val notesList = transaction {
                    NoteEntity.select { NoteEntity.userId eq currentUserId }
                        .sortedBy { NoteEntity.createdAt }
                        .map { it.toNoteResponseDto() }
                }
                call.respond(notesList)
            }

            put("/notes/{id}") {
                val principal = call.principal<UserIdPrincipal>()!!
                val currentUserId = principal.name.toInt()
                val noteId = call.parameters["id"]?.toIntOrNull() ?: return@put call.respond(HttpStatusCode.BadRequest)

                val request = call.receive<NoteUpdateRequest>()
                val updatedCount = transaction {
                    NoteEntity.update({ (NoteEntity.id eq noteId) and (NoteEntity.userId eq currentUserId) }) { note ->
                        request.text?.let { note[text] = it }
                        request.categoryId?.let { note[categoryId] = it }
                        request.isFavorite?.let { note[isFavorite] = it }
                    }
                }

                if (updatedCount > 0) call.respond(HttpStatusCode.OK)
                else call.respond(HttpStatusCode.NotFound, "Note not found or you don't have access")
            }

            delete("/notes/{id}") {
                val principal = call.principal<UserIdPrincipal>()!!
                val currentUserId = principal.name.toInt()
                val noteId = call.parameters["id"]?.toIntOrNull() ?: return@delete call.respond(HttpStatusCode.BadRequest)

                val deletedCount = transaction {
                    NoteEntity.deleteWhere { (id eq noteId) and (userId eq currentUserId) }
                }

                if (deletedCount > 0) call.respond(HttpStatusCode.OK)
                else call.respond(HttpStatusCode.NotFound, "Note not found or you don't have access")
            }
        }
    }
}

fun ResultRow.toNoteResponseDto() = NoteResponseDto(
    id = this[NoteEntity.id],
    text = this[NoteEntity.text],
    createdAt = DateTimeFormatter.ISO_INSTANT.format(this[NoteEntity.createdAt].toJavaInstant()),
    isFavorite = this[NoteEntity.isFavorite],
    categoryId = this[NoteEntity.categoryId],
    userId = this[NoteEntity.userId]
)