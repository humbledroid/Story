package com.humbledroid.story.plugins

import com.humbledroid.story.model.Boards
import com.humbledroid.story.model.Entries
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.application.Application
import io.ktor.server.application.log
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction

fun Application.configureDatabase() {
    val dbUrl = System.getenv("DATABASE_URL") ?: "jdbc:postgresql://localhost:5432/story"
    val dbUser = System.getenv("DATABASE_USER") ?: "story"
    val dbPassword = System.getenv("DATABASE_PASSWORD") ?: "story"
    val maxPoolSize = 10

    val config = HikariConfig().apply {
        jdbcUrl = dbUrl
        username = dbUser
        password = dbPassword
        maximumPoolSize = maxPoolSize
        isAutoCommit = false
        transactionIsolation = "TRANSACTION_REPEATABLE_READ"
        validate()
    }

    val dataSource = HikariDataSource(config)
    Database.connect(dataSource)

    // Create tables if they don't exist
    transaction {
        SchemaUtils.createMissingTablesAndColumns(Boards, Entries)
        // Prevent UPDATE and DELETE on entries at DB level via trigger
        exec("""
            CREATE OR REPLACE RULE no_update_entries AS ON UPDATE TO entries DO INSTEAD NOTHING
        """.trimIndent())
        exec("""
            CREATE OR REPLACE RULE no_delete_entries AS ON DELETE TO entries DO INSTEAD NOTHING
        """.trimIndent())
    }
    log.info("Database initialized: $dbUrl")
}
