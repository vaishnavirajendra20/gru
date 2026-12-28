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

/** Chunks and their full-text index (Part 2.12). Older imports are chunked when the library is next opened. */
private val TO_VERSION_4 =
    listOf(
        "CREATE TABLE IF NOT EXISTS `document_chunk` (`documentId` TEXT NOT NULL, `page` INTEGER NOT NULL, " +
            "`position` INTEGER NOT NULL, `heading` TEXT, `text` TEXT NOT NULL, " +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, FOREIGN KEY(`documentId`) REFERENCES " +
            "`document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_document_chunk_documentId_position` " +
            "ON `document_chunk` (`documentId`, `position`)",
    ) + CHUNK_INDEX_SQL

internal val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_4.forEach(connection::execSQL)
    }

/** Chunk vectors (Part 2.13). Chunks are dropped so the library cuts them again at the smaller size. */
internal val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("DELETE FROM document_chunk")
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `chunk_embedding` (`chunkId` INTEGER NOT NULL, `model` TEXT NOT NULL, " +
                    "`vector` BLOB NOT NULL, PRIMARY KEY(`chunkId`, `model`), FOREIGN KEY(`chunkId`) REFERENCES " +
                    "`document_chunk`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
        }
    }

/** Versioned documents and resumable imports (Part 3.1). Every existing file becomes version 1 of its document. */
private val TO_VERSION_6 =
    listOf(
        "ALTER TABLE `document` ADD COLUMN `type` TEXT NOT NULL DEFAULT 'PDF'",
        "ALTER TABLE `document` ADD COLUMN `version` INTEGER NOT NULL DEFAULT 1",
        "CREATE TABLE `document_page_new` (`documentId` TEXT NOT NULL, `version` INTEGER NOT NULL, `number` " +
            "INTEGER NOT NULL, `text` TEXT NOT NULL, PRIMARY KEY(`documentId`, `version`, `number`), FOREIGN " +
            "KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "INSERT INTO `document_page_new` SELECT `documentId`, 1, `number`, `text` FROM `document_page`",
        "DROP TABLE `document_page`",
        "ALTER TABLE `document_page_new` RENAME TO `document_page`",
        "CREATE TABLE IF NOT EXISTS `document_version` (`documentId` TEXT NOT NULL, `number` INTEGER NOT NULL, " +
            "`sha256` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `parserVersion` TEXT NOT NULL, " +
            "`chunkerVersion` TEXT NOT NULL, `pageCount` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
            "PRIMARY KEY(`documentId`, `number`), FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) " +
            "ON UPDATE NO ACTION ON DELETE CASCADE )",
        "INSERT INTO `document_version` SELECT `id`, 1, `sha256`, `sizeBytes`, '0', '2', `pageCount`, " +
            "`createdAt` FROM `document` WHERE `state` = 'READY'",
        "CREATE TABLE IF NOT EXISTS `index_job` (`documentId` TEXT NOT NULL, `version` INTEGER NOT NULL, `name` " +
            "TEXT NOT NULL, `sources` TEXT NOT NULL, `stage` TEXT NOT NULL, `type` TEXT NOT NULL, `page` " +
            "INTEGER NOT NULL, `total` INTEGER NOT NULL, `attempt` INTEGER NOT NULL, `sha256` TEXT NOT NULL, " +
            "`sizeBytes` INTEGER NOT NULL, `error` TEXT, PRIMARY KEY(`documentId`), FOREIGN KEY(`documentId`) " +
            "REFERENCES `document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    )

internal val MIGRATION_5_6 =
    object : Migration(5, 6) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_6.forEach(connection::execSQL)
    }

/** Where each page's text came from, how sure the reading was, and formula and table blocks (Part 3.2). */
private val TO_VERSION_7 =
    listOf(
        "ALTER TABLE `document` ADD COLUMN `doubtfulPages` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `document_page` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'EMBEDDED'",
        "ALTER TABLE `document_page` ADD COLUMN `confidence` REAL",
        "CREATE TABLE IF NOT EXISTS `page_block` (`documentId` TEXT NOT NULL, `version` INTEGER NOT NULL, `page` " +
            "INTEGER NOT NULL, `position` INTEGER NOT NULL, `type` TEXT NOT NULL, `text` TEXT NOT NULL, `boxLeft` " +
            "REAL NOT NULL, `boxTop` REAL NOT NULL, `boxRight` REAL NOT NULL, `boxBottom` REAL NOT NULL, PRIMARY " +
            "KEY(`documentId`, `version`, `page`, `position`), FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) " +
            "ON UPDATE NO ACTION ON DELETE CASCADE )",
    )

internal val MIGRATION_6_7 =
    object : Migration(6, 7) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_7.forEach(connection::execSQL)
    }

/** Chunk details (Part 3.4). Old chunks stay searchable until the library cuts them again. */
private val TO_VERSION_8 =
    listOf(
        "`chunkId` TEXT NOT NULL DEFAULT ''",
        "`version` INTEGER NOT NULL DEFAULT 1",
        "`sectionId` INTEGER",
        "`sectionPath` TEXT NOT NULL DEFAULT ''",
        "`blockType` TEXT NOT NULL DEFAULT 'PARAGRAPH'",
        "`confidence` REAL",
        "`previousId` TEXT",
        "`nextId` TEXT",
        "`contentHash` TEXT NOT NULL DEFAULT ''",
        "`parserVersion` TEXT NOT NULL DEFAULT ''",
        "`chunkerVersion` TEXT NOT NULL DEFAULT ''",
    ).map { "ALTER TABLE `document_chunk` ADD COLUMN $it" }

internal val MIGRATION_7_8 =
    object : Migration(7, 8) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_8.forEach(connection::execSQL)
    }

/** What made each set of vectors (Part 3.5). */
internal val MIGRATION_8_9 =
    object : Migration(8, 9) {
        override fun migrate(connection: SQLiteConnection) =
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `embedding_set` (`model` TEXT NOT NULL, `modelId` TEXT NOT NULL, `version` " +
                    "TEXT NOT NULL, `dimensions` INTEGER NOT NULL, `normalization` TEXT NOT NULL, `createdAt` INTEGER " +
                    "NOT NULL, PRIMARY KEY(`model`))",
            )
    }

/** Vectors carry a checksum (Part 3.6). Those without one are dropped and made again from their chunks. */
internal val MIGRATION_9_10 =
    object : Migration(9, 10) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("DELETE FROM chunk_embedding")
            connection.execSQL("ALTER TABLE `chunk_embedding` ADD COLUMN `checksum` INTEGER NOT NULL DEFAULT 0")
        }
    }

/** The student's place in each document (Part 4.1). */
internal val MIGRATION_10_11 =
    object : Migration(10, 11) {
        override fun migrate(connection: SQLiteConnection) =
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `reading_progress` (`documentId` TEXT NOT NULL, `page` INTEGER NOT NULL, " +
                    "`openedAt` INTEGER NOT NULL, PRIMARY KEY(`documentId`), FOREIGN KEY(`documentId`) REFERENCES " +
                    "`document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
    }

private val TO_VERSION_12 =
    listOf(
        "CREATE TABLE IF NOT EXISTS `folder` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `parentId` TEXT, " +
            "`excluded` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `filing` (`documentId` TEXT NOT NULL, `folderId` TEXT, `subject` TEXT NOT NULL " +
            "DEFAULT '', `archived` INTEGER NOT NULL, `excluded` INTEGER NOT NULL, PRIMARY KEY(`documentId`), FOREIGN " +
            "KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_filing_folderId` ON `filing` (`folderId`)",
        "CREATE TABLE IF NOT EXISTS `document_tag` (`documentId` TEXT NOT NULL, `tag` TEXT NOT NULL, PRIMARY " +
            "KEY(`documentId`, `tag`), FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION " +
            "ON DELETE CASCADE )",
    )

/** Folders, subjects and tags (Part 4.2). */
internal val MIGRATION_11_12 =
    object : Migration(11, 12) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_12.forEach(connection::execSQL)
    }

private val TO_VERSION_13 =
    listOf(
        "ALTER TABLE `reading_progress` ADD COLUMN `scroll` REAL NOT NULL DEFAULT 0",
        "ALTER TABLE `reading_progress` ADD COLUMN `seconds` INTEGER NOT NULL DEFAULT 0",
        "CREATE TABLE IF NOT EXISTS `bookmark` (`documentId` TEXT NOT NULL, `page` INTEGER NOT NULL, `createdAt` " +
            "INTEGER NOT NULL, PRIMARY KEY(`documentId`, `page`), FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) " +
            "ON UPDATE NO ACTION ON DELETE CASCADE )",
    )

/** Scroll position, reading time and bookmarks (Part 4.3). */
internal val MIGRATION_12_13 =
    object : Migration(12, 13) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_13.forEach(connection::execSQL)
    }

private val TO_VERSION_14 =
    listOf(
        "CREATE TABLE IF NOT EXISTS `annotation` (`id` TEXT NOT NULL, `documentId` TEXT NOT NULL, `version` INTEGER " +
            "NOT NULL, `page` INTEGER NOT NULL, `type` TEXT NOT NULL, `colour` TEXT NOT NULL, `boxes` TEXT NOT NULL, " +
            "`text` TEXT NOT NULL, `before` TEXT NOT NULL, `after` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAt` " +
            "INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`documentId`) REFERENCES " +
            "`document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_annotation_documentId` ON `annotation` (`documentId`)",
    )

/** Highlights and notes (Part 4.4). */
internal val MIGRATION_13_14 =
    object : Migration(13, 14) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_14.forEach(connection::execSQL)
    }

private val TO_VERSION_15 =
    listOf(
        "CREATE TABLE IF NOT EXISTS `notebook` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `folderId` " +
            "TEXT, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `note_page` (`id` TEXT NOT NULL, `notebookId` TEXT NOT NULL, " +
            "`position` INTEGER NOT NULL, `title` TEXT NOT NULL, `template` TEXT NOT NULL, PRIMARY " +
            "KEY(`id`), FOREIGN KEY(`notebookId`) REFERENCES `notebook`(`id`) ON UPDATE NO ACTION ON DELETE " +
            "CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_note_page_notebookId` ON `note_page` (`notebookId`)",
        "CREATE TABLE IF NOT EXISTS `note_block` (`id` TEXT NOT NULL, `pageId` TEXT NOT NULL, " +
            "`position` INTEGER NOT NULL, `kind` TEXT NOT NULL, `text` TEXT NOT NULL, `image` TEXT, " +
            "`documentId` TEXT, `sourcePage` INTEGER, `annotationId` TEXT, PRIMARY KEY(`id`), FOREIGN " +
            "KEY(`pageId`) REFERENCES `note_page`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN " +
            "KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
        "CREATE INDEX IF NOT EXISTS `index_note_block_pageId` ON `note_block` (`pageId`)",
        "CREATE INDEX IF NOT EXISTS `index_note_block_documentId` ON `note_block` (`documentId`)",
        "CREATE TABLE IF NOT EXISTS `note_snapshot` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`pageId` TEXT NOT NULL, `takenAt` INTEGER NOT NULL, `content` TEXT NOT NULL, FOREIGN " +
            "KEY(`pageId`) REFERENCES `note_page`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_note_snapshot_pageId` ON `note_snapshot` (`pageId`)",
    )

/** Notebooks, their pages, what is on them and earlier versions (Part 4.6). */
internal val MIGRATION_14_15 =
    object : Migration(14, 15) {
        override fun migrate(connection: SQLiteConnection) = TO_VERSION_15.forEach(connection::execSQL)
    }

/** Problems being worked through (Part 5.5). */
internal val MIGRATION_15_16 =
    object : Migration(15, 16) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `student_attempt` (`documentId` TEXT NOT NULL, `problem` TEXT NOT NULL, " +
                    "`level` INTEGER NOT NULL, `failed` INTEGER NOT NULL, `hints` TEXT NOT NULL, `finished` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`documentId`, `problem`), FOREIGN KEY(`documentId`) " +
                    "REFERENCES `document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL("CREATE INDEX IF NOT EXISTS `index_student_attempt_documentId` ON `student_attempt` (`documentId`)")
        }
    }

internal val MIGRATION_16_17 =
    object : Migration(16, 17) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `strategy_outcome` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`strategy` TEXT NOT NULL, `observation` TEXT NOT NULL, `documentId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL("CREATE INDEX IF NOT EXISTS `index_strategy_outcome_documentId` ON `strategy_outcome` (`documentId`)")
        }
    }

internal val MIGRATION_17_18 =
    object : Migration(17, 18) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `memory_record` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`category` TEXT NOT NULL, `key` TEXT NOT NULL, `value` TEXT NOT NULL, `provenance` TEXT NOT NULL, " +
                    "`confidence` REAL NOT NULL, `source` TEXT NOT NULL, `documentId` TEXT, `createdAt` INTEGER NOT NULL, " +
                    "`confirmedAt` INTEGER NOT NULL, `times` INTEGER NOT NULL, `supersededBy` INTEGER, " +
                    "FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL("CREATE INDEX IF NOT EXISTS `index_memory_record_documentId` ON `memory_record` (`documentId`)")
        }
    }

internal val MIGRATION_18_19 =
    object : Migration(18, 19) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `page_block` ADD COLUMN `latex` TEXT")
        }
    }

internal val MIGRATION_19_20 =
    object : Migration(19, 20) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `test` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `createdAt` " +
                    "INTEGER NOT NULL, `config` TEXT NOT NULL, PRIMARY KEY(`id`))",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `test_question` (`testId` TEXT NOT NULL, `position` INTEGER NOT " +
                    "NULL, `body` TEXT NOT NULL, PRIMARY KEY(`testId`, `position`), FOREIGN KEY(`testId`) " +
                    "REFERENCES `test`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `test_attempt` (`id` TEXT NOT NULL, `testId` TEXT NOT NULL, " +
                    "`startedAt` INTEGER NOT NULL, `submittedAt` INTEGER, `flags` TEXT NOT NULL, PRIMARY " +
                    "KEY(`id`), FOREIGN KEY(`testId`) REFERENCES `test`(`id`) ON UPDATE NO ACTION ON DELETE " +
                    "CASCADE )",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_test_attempt_testId` ON `test_attempt` (`testId`)",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `test_answer` (`attemptId` TEXT NOT NULL, `questionId` TEXT NOT " +
                    "NULL, `body` TEXT NOT NULL, PRIMARY KEY(`attemptId`, `questionId`), FOREIGN " +
                    "KEY(`attemptId`) REFERENCES `test_attempt`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `test_evaluation` (`attemptId` TEXT NOT NULL, `questionId` TEXT " +
                    "NOT NULL, `body` TEXT NOT NULL, PRIMARY KEY(`attemptId`, `questionId`), FOREIGN " +
                    "KEY(`attemptId`) REFERENCES `test_attempt`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
        }
    }

/** Goals, the concept graph, mastery evidence and revision (Stage 10). */
internal val MIGRATION_20_21 =
    object : Migration(20, 21) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `learning_goal` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                    "`examDate` INTEGER, `priority` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY " +
                    "KEY(`id`))",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `concept` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                    "`preferredDocumentId` TEXT, PRIMARY KEY(`id`))",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `concept_source` (`conceptId` TEXT NOT NULL, `documentId` TEXT " +
                    "NOT NULL, `page` INTEGER NOT NULL, `quote` TEXT NOT NULL, `defines` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`conceptId`, `documentId`, `quote`), FOREIGN KEY(`documentId`) REFERENCES " +
                    "`document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_concept_source_documentId` ON `concept_source` " +
                    "(`documentId`)",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `concept_link` (`fromId` TEXT NOT NULL, `toId` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, `origin` TEXT NOT NULL, `confidence` REAL NOT NULL, `quote` TEXT " +
                    "NOT NULL, `documentId` TEXT, `removed` INTEGER NOT NULL, PRIMARY KEY(`fromId`, `toId`, " +
                    "`kind`), FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION ON " +
                    "DELETE CASCADE )",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_concept_link_documentId` ON `concept_link` " +
                    "(`documentId`)",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `mastery_evidence` (`conceptId` TEXT NOT NULL, `source` TEXT " +
                    "NOT NULL, `sourceId` TEXT NOT NULL, `at` INTEGER NOT NULL, `documentId` TEXT, " +
                    "`questionType` TEXT, `level` TEXT, `helped` INTEGER NOT NULL, `share` REAL, `confidence` " +
                    "REAL NOT NULL, `mistakes` TEXT NOT NULL, `removed` INTEGER NOT NULL, PRIMARY " +
                    "KEY(`conceptId`, `source`, `sourceId`), FOREIGN KEY(`documentId`) REFERENCES " +
                    "`document`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_mastery_evidence_documentId` ON `mastery_evidence` " +
                    "(`documentId`)",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `revision_item` (`id` TEXT NOT NULL, `conceptId` TEXT NOT " +
                    "NULL, `kind` TEXT NOT NULL, `front` TEXT NOT NULL, `back` TEXT NOT NULL, `documentId` " +
                    "TEXT, `due` INTEGER NOT NULL, `intervalDays` INTEGER NOT NULL, `streak` INTEGER NOT NULL, " +
                    "`lapses` INTEGER NOT NULL, `status` TEXT NOT NULL, `reviewedAt` INTEGER, PRIMARY " +
                    "KEY(`id`), FOREIGN KEY(`documentId`) REFERENCES `document`(`id`) ON UPDATE NO ACTION ON " +
                    "DELETE CASCADE )",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_revision_item_documentId` ON `revision_item` " +
                    "(`documentId`)",
            )
        }
    }

/** Study time by day and the chosen daily goal. Nothing that was there is touched. */
internal val MIGRATION_21_22 =
    object : Migration(21, 22) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `study_day` (`day` INTEGER NOT NULL, `seconds` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`day`))",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `study_goal` (`id` INTEGER NOT NULL, `minutes` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`))",
            )
        }
    }

/** Who wrote each reply. Earlier replies were all written on the device, which null already says. */
internal val MIGRATION_22_23 =
    object : Migration(22, 23) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `conversation_message` ADD COLUMN `source` TEXT")
        }
    }
