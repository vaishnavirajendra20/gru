package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.gru.app.core.model.ConceptLink
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.Level
import com.gru.app.core.model.LinkKind
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.Origin
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.RevisionItem
import com.gru.app.core.model.RevisionKind
import com.gru.app.core.model.RevisionStatus
import com.gru.app.core.model.StudyConcept

@Entity(tableName = "learning_goal")
internal data class GoalEntity(
    @PrimaryKey val id: String,
    val title: String,
    val examDate: Long?,
    val priority: Int,
    val createdAt: Long,
)

@Entity(tableName = "concept")
internal data class ConceptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val preferredDocumentId: String?,
)

@Entity(
    tableName = "concept_source",
    primaryKeys = ["conceptId", "documentId", "quote"],
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class ConceptSourceEntity(
    val conceptId: String,
    val documentId: String,
    val page: Int,
    val quote: String,
    val defines: Boolean,
)

@Entity(
    tableName = "concept_link",
    primaryKeys = ["fromId", "toId", "kind"],
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class ConceptLinkEntity(
    val fromId: String,
    val toId: String,
    val kind: String,
    val origin: String,
    val confidence: Float,
    val quote: String,
    val documentId: String?,
    val removed: Boolean,
)

@Entity(
    tableName = "mastery_evidence",
    primaryKeys = ["conceptId", "source", "sourceId"],
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class EvidenceEntity(
    val conceptId: String,
    val source: String,
    val sourceId: String,
    val at: Long,
    val documentId: String?,
    val questionType: String?,
    val level: String?,
    val helped: Boolean,
    val share: Float?,
    val confidence: Float,
    val mistakes: String,
    val removed: Boolean,
)

@Entity(
    tableName = "revision_item",
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class RevisionEntity(
    @PrimaryKey val id: String,
    val conceptId: String,
    val kind: String,
    val front: String,
    val back: String,
    val documentId: String?,
    val due: Long,
    val intervalDays: Int,
    val streak: Int,
    val lapses: Int,
    val status: String,
    val reviewedAt: Long?,
)

@Dao
@Suppress("TooManyFunctions") // one set of queries for each learning table
internal interface LearningDao {
    @Query("SELECT * FROM learning_goal ORDER BY priority DESC, examDate IS NULL, examDate, createdAt")
    suspend fun goals(): List<GoalEntity>

    @Upsert
    suspend fun save(goal: GoalEntity)

    @Query("DELETE FROM learning_goal WHERE id = :id")
    suspend fun deleteGoal(id: String)

    @Query("SELECT * FROM concept ORDER BY name COLLATE NOCASE")
    suspend fun concepts(): List<ConceptEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addConcepts(concepts: List<ConceptEntity>)

    @Query("UPDATE concept SET preferredDocumentId = :documentId WHERE id = :id")
    suspend fun prefer(
        id: String,
        documentId: String?,
    )

    @Query("SELECT * FROM concept_source ORDER BY conceptId, documentId, page")
    suspend fun sources(): List<ConceptSourceEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSources(sources: List<ConceptSourceEntity>)

    @Query("SELECT * FROM concept_link ORDER BY fromId, toId")
    suspend fun links(): List<ConceptLinkEntity>

    /** Leaves what is there, so a link the student changed or removed stays as they left it. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addLinks(links: List<ConceptLinkEntity>)

    @Upsert
    suspend fun save(link: ConceptLinkEntity)

    @Query("SELECT * FROM mastery_evidence ORDER BY at, conceptId, sourceId")
    suspend fun evidence(): List<EvidenceEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addEvidence(evidence: List<EvidenceEntity>)

    @Query("UPDATE mastery_evidence SET removed = 1 WHERE conceptId = :conceptId")
    suspend fun removeEvidenceOf(conceptId: String)

    @Query("SELECT * FROM revision_item ORDER BY due, id")
    suspend fun items(): List<RevisionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItems(items: List<RevisionEntity>)

    @Upsert
    suspend fun save(item: RevisionEntity)

    @Query("DELETE FROM revision_item WHERE id = :id")
    suspend fun deleteItem(id: String)

    @Query("DELETE FROM mastery_evidence")
    suspend fun clearEvidence()

    @Query("DELETE FROM revision_item")
    suspend fun clearItems()

    @Query("DELETE FROM concept_link")
    suspend fun clearLinks()

    @Query("DELETE FROM concept_source")
    suspend fun clearSources()

    @Query("DELETE FROM concept")
    suspend fun clearConcepts()
}

/** Goals, concepts, evidence and revision (Stage 10). The database is the only copy. */
@Suppress("TooManyFunctions")
interface LearningStore {
    suspend fun goals(): List<LearningGoal>

    suspend fun save(goal: LearningGoal)

    suspend fun deleteGoal(id: String)

    suspend fun concepts(): List<StudyConcept>

    /** Adds what is new; what is already there keeps the student's choices. */
    suspend fun addConcepts(
        concepts: List<StudyConcept>,
        sources: List<ConceptSource>,
    )

    suspend fun prefer(
        conceptId: String,
        documentId: String?,
    )

    suspend fun sources(): List<ConceptSource>

    suspend fun links(): List<ConceptLink>

    suspend fun addLinks(links: List<ConceptLink>)

    /** The student's change, which takes the place of what was there. */
    suspend fun save(link: ConceptLink)

    suspend fun evidence(): List<Evidence>

    suspend fun addEvidence(evidence: List<Evidence>)

    suspend fun removeEvidenceOf(conceptId: String)

    suspend fun items(): List<RevisionItem>

    suspend fun addItems(items: List<RevisionItem>)

    suspend fun save(item: RevisionItem)

    suspend fun deleteItem(id: String)

    /** Everything learned about the student; goals stay, as they are the student's own words. */
    suspend fun forgetLearning()

    companion object {
        fun open(context: Context): LearningStore = RoomLearningStore(GruDatabase.shared(context).learning())
    }
}

@Suppress("TooManyFunctions")
internal class RoomLearningStore(
    private val dao: LearningDao,
) : LearningStore {
    override suspend fun goals() = dao.goals().map { LearningGoal(it.id, it.title, it.examDate, it.priority, it.createdAt) }

    override suspend fun save(goal: LearningGoal) = with(goal) { dao.save(GoalEntity(id, title, examDate, priority, createdAt)) }

    override suspend fun deleteGoal(id: String) = dao.deleteGoal(id)

    override suspend fun concepts() = dao.concepts().map { StudyConcept(it.id, it.name, it.preferredDocumentId) }

    override suspend fun addConcepts(
        concepts: List<StudyConcept>,
        sources: List<ConceptSource>,
    ) {
        dao.addConcepts(concepts.map { ConceptEntity(it.id, it.name, it.preferredDocumentId) })
        dao.addSources(sources.map { ConceptSourceEntity(it.conceptId, it.documentId, it.page, it.quote, it.defines) })
    }

    override suspend fun prefer(
        conceptId: String,
        documentId: String?,
    ) = dao.prefer(conceptId, documentId)

    override suspend fun sources() = dao.sources().map { ConceptSource(it.conceptId, it.documentId, it.page, it.quote, it.defines) }

    override suspend fun links() =
        dao.links().map {
            ConceptLink(
                it.fromId,
                it.toId,
                LinkKind.valueOf(it.kind),
                Origin.valueOf(it.origin),
                it.confidence,
                it.quote,
                it.documentId,
                it.removed,
            )
        }

    override suspend fun addLinks(links: List<ConceptLink>) = dao.addLinks(links.map { it.toEntity() })

    override suspend fun save(link: ConceptLink) = dao.save(link.toEntity())

    override suspend fun evidence() = dao.evidence().map { it.toModel() }

    override suspend fun addEvidence(evidence: List<Evidence>) = dao.addEvidence(evidence.map { it.toEntity() })

    override suspend fun removeEvidenceOf(conceptId: String) = dao.removeEvidenceOf(conceptId)

    override suspend fun items() = dao.items().map { it.toModel() }

    override suspend fun addItems(items: List<RevisionItem>) = dao.addItems(items.map { it.toEntity() })

    override suspend fun save(item: RevisionItem) = dao.save(item.toEntity())

    override suspend fun deleteItem(id: String) = dao.deleteItem(id)

    override suspend fun forgetLearning() {
        dao.clearEvidence()
        dao.clearItems()
        dao.clearLinks()
        dao.clearSources()
        dao.clearConcepts()
    }
}

private fun ConceptLink.toEntity() = ConceptLinkEntity(from, to, kind.name, origin.name, confidence, quote, documentId, removed)

private fun Evidence.toEntity() =
    EvidenceEntity(
        conceptId,
        source.name,
        sourceId,
        at,
        documentId,
        questionType?.name,
        level?.name,
        helped,
        share,
        confidence,
        mistakes.joinToString(",") { it.name },
        removed,
    )

private fun EvidenceEntity.toModel() =
    Evidence(
        conceptId,
        EvidenceSource.valueOf(source),
        sourceId,
        at,
        documentId,
        questionType?.let(QuestionType::valueOf),
        level?.let(Level::valueOf),
        helped,
        share,
        confidence,
        mistakes
            .split(',')
            .filter(String::isNotEmpty)
            .map(MistakeKind::valueOf)
            .toSet(),
        removed,
    )

private fun RevisionItem.toEntity() =
    RevisionEntity(id, conceptId, kind.name, front, back, documentId, due, intervalDays, streak, lapses, status.name, reviewedAt)

private fun RevisionEntity.toModel() =
    RevisionItem(
        id,
        conceptId,
        RevisionKind.valueOf(kind),
        front,
        back,
        documentId,
        due,
        intervalDays,
        streak,
        lapses,
        RevisionStatus.valueOf(status),
        reviewedAt,
    )
