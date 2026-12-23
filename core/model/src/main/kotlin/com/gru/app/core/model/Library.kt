package com.gru.app.core.model

/** A folder of the library. [excluded] keeps everything under it out of questions. */
data class Folder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val excluded: Boolean = false,
)

/** Where the student has put a document. A document that was never filed has the defaults. */
data class Filing(
    val documentId: String,
    val folderId: String? = null,
    val subject: String = "",
    val archived: Boolean = false,
    /** Left out of questions that may use more than one file. */
    val excluded: Boolean = false,
    val tags: Set<String> = emptySet(),
)

enum class LibrarySort { NEWEST, NAME, LONGEST }

/** Which documents the library shows. Null means any; [anyFolder] false means those directly in [folderId]. */
data class LibraryQuery(
    val folderId: String? = null,
    val anyFolder: Boolean = false,
    val title: String = "",
    val type: DocumentType? = null,
    val subject: String? = null,
    val tag: String? = null,
    val archived: Boolean = false,
    val sort: LibrarySort = LibrarySort.NEWEST,
)

/** What removing a document takes with it (docs/data/DELETION.md). */
data class Footprint(
    val pages: Int,
    val passages: Int,
    val vectors: Int,
)

/** [id] and the folders above it, nearest first. */
fun List<Folder>.lineage(id: String?): List<Folder> {
    val byId = associateBy { it.id }
    val seen = mutableSetOf<String>()
    return generateSequence(byId[id]) { byId[it.parentId] }.takeWhile { seen.add(it.id) }.toList()
}

/** A folder cannot go into itself or into a folder under it. */
fun List<Folder>.canMove(
    id: String,
    into: String?,
): Boolean = lineage(into).none { it.id == id }

/** The documents a question may be answered from: not archived, not left out, and in no folder that is left out. */
fun included(
    documents: List<Document>,
    filings: Map<String, Filing>,
    folders: List<Folder>,
): Set<String> =
    documents
        .filter { it.state == DocumentState.READY }
        .filter { document ->
            val filing = filings[document.id] ?: return@filter true
            !filing.archived && !filing.excluded && folders.lineage(filing.folderId).none { it.excluded }
        }.map { it.id }
        .toSet()
