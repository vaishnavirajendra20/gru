package com.gru.app.core.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Version 1 held only the Part 1.3 probe table. The statements are the ones Room exported for version 2. */
private val TO_VERSION_2 =
    listOf(
        "DROP TABLE IF EXISTS `probe`",
        "CREATE TABLE IF NOT EXISTS `conversation` (`id` TEXT NOT NULL, `documentId` TEXT, `title` TEXT NOT " +
            "NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_conversation_documentId` ON `conversation` (`documentId`)",
        "CREATE TABLE IF NOT EXISTS `conversation_message` (`id` TEXT NOT NULL, `conversationId` TEXT NOT " +
            "NULL, `role` TEXT NOT NULL, `text` TEXT NOT NULL, `citations` TEXT, `position` INTEGER NOT NULL, " +
            "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN " +
            "KEY(`conversationId`) REFERENCES `conversation`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_conversation_message_conversationId_position` ON " +
            "`conversation_message` (`conversationId`, `position`)",
        "CREATE TABLE IF NOT EXISTS `session_summary` (`id` TEXT NOT NULL, `conversationId` TEXT NOT NULL, " +
            "`text` TEXT NOT NULL, `coveredUpTo` INTEGER NOT NULL, `byModel` INTEGER NOT NULL, `createdAt` " +
            "INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`conversationId`) " +
            "REFERENCES `conversation`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_session_summary_conversationId` ON `session_summary` " +
            "(`conversationId`)",
    )

internal val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_2.forEach(connection::execSQL)
    }

/** Documents and their page text (Part 2.11). */
private val TO_VERSION_3 =
    listOf(
        "CREATE TABLE IF NOT EXISTS `document` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `sha256` TEXT NOT " +
            "NULL, `sizeBytes` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
            "`state` TEXT NOT NULL, `pageCount` INTEGER NOT NULL, `textPages` INTEGER NOT NULL, `error` TEXT, " +
            "PRIMARY KEY(`id`))",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_document_sha256` ON `document` (`sha256`)",
        "CREATE TABLE IF NOT EXISTS `document_page` (`documentId` TEXT NOT NULL, `number` INTEGER NOT NULL, " +
            "`text` TEXT NOT NULL, PRIMARY KEY(`documentId`, `number`), FOREIGN KEY(`documentId`) REFERENCES " +
            "`document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    )

internal val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_3.forEach(connection::execSQL)
    }
