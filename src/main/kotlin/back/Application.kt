package back

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import back.db.CategoryEntity
import back.db.NoteEntity
import back.db.UserEntity
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.response.*
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

fun main() {
    Database.connect("jdbc:h2:file:./notes.db", driver = "org.h2.Driver")

    transaction {
        SchemaUtils.create(UserEntity, CategoryEntity, NoteEntity)


        if (CategoryEntity.selectAll().empty()) {
            CategoryEntity.insert { it[name] = "Работа" }
            CategoryEntity.insert { it[name] = "Личное" }
        }
    }

    embeddedServer(Netty, port = 8085, module = Application::module).start(wait = true)
}

fun Application.module() {
    install(ContentNegotiation) {
        json()
    }
    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowMethod(HttpMethod.Delete)
        allowMethod(HttpMethod.Put)
    }

    val secret = "my-super-secret-for-jwt"
    val issuer = "http://0.0.0.0:8085"
    val audience = "notes-users"

    install(Authentication) {
        jwt("auth-jwt") {
            verifier(JWT
                .require(Algorithm.HMAC256(secret))
                .withAudience(audience)
                .withIssuer(issuer)
                .build())
            validate { credential ->
                // Извлекаем userId из токена и создаем "Principal" - объект,
                // представляющий аутентифицированного пользователя
                if (credential.payload.getClaim("userId").asString() != "") {
                    UserIdPrincipal(credential.payload.getClaim("userId").asString())
                } else {
                    null
                }
            }
            // Что делать, если токен невалидный
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, "Token is not valid or has expired")
            }
        }
    }

    configureRouting()
}