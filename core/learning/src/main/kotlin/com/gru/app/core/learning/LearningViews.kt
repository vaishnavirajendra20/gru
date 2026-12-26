package com.gru.app.core.learning

import com.gru.app.core.model.StrategyOutcome

/** What is worth revising, from the record as it stands. */
suspend fun Learning.recommendations(now: Long): List<Recommendation> {
    val concepts = store.concepts()
    val evidence = store.evidence()
    return Recommender.recommend(
        Profile.topics(concepts, evidence, now),
        mistakeHistory(concepts, evidence),
        ConceptGraph(store.links()),
        store.goals(),
        now,
    )
}

/** What the record as it stands says about answering [text]; it is not brought up to date here, to stay quick. */
suspend fun Learning.personal(
    text: String,
    documentId: String,
    outcomes: List<StrategyOutcome>,
): Personal {
    val concepts = store.concepts()
    val evidence = store.evidence()
    val topics = Profile.topics(concepts, evidence, System.currentTimeMillis())
    return personalise(text, documentId, topics, mistakeHistory(concepts, evidence), outcomes)
}

/** Every marked test, for seeing how marks have gone. */
suspend fun Learning.testScores(): List<TestScore> =
    records.tests.tests().flatMap { test ->
        records.tests.attempts(test.id).map { TestScore(it.submittedAt ?: it.startedAt, it.marks, it.outOf) }
    }

suspend fun Learning.export(): String = learningExport(store.goals(), store.concepts(), store.evidence(), store.items())

/** The files the student has, by id, for naming where a sentence is from. */
suspend fun Learning.titles(): Map<String, String> = records.documents.documents().associate { it.id to it.title }
