package com.gru.app.debug

import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.MemoryStore
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.database.TestStore
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.learning.Learning
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.teaching.ActionDispatcher
import com.gru.app.feature.diagram.DiagramMaker
import com.gru.app.feature.testbook.TestFactory
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * The running app's own wired objects, for instrumented tests. Only in debug builds: a test then drives what the
 * screens drive, not a second copy wired by hand.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface Workbench {
    fun importer(): DocumentImporter

    fun documents(): DocumentStore

    fun feed(): LibraryFeed

    fun chunks(): ChunkContext

    fun dispatcher(): ActionDispatcher

    fun conversations(): ConversationStore

    fun memories(): MemoryStore

    fun tests(): TestStore

    fun testFactory(): TestFactory

    fun generator(): StructuredGenerator

    fun learning(): Learning

    fun notebooks(): NotebookStore

    fun noteBlocks(): NoteBlockStore

    fun diagramMaker(): DiagramMaker

    fun models(): ModelManager
}
