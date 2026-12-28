package com.gru.app.core.modelmanager

import com.gru.app.core.model.ModelPurpose

/** A part of the app a student would name. */
enum class Feature { TUTOR, SEARCH, SCANS, EQUATIONS, HANDWRITING, SPEECH, TEST_WRITING }

enum class Level { FULL, REDUCED, OFF }

/** [canRun] is false when nothing the feature needs can run here, so adding a file would not help. */
data class FeatureState(
    val feature: Feature,
    val level: Level,
    val canRun: Boolean = true,
)

/**
 * What works now, from what is on the device and what the device can run (feature F-004). It says nothing about
 * speed: no tier has been measured (D-010). Reading, notes, search by words, diagrams and revision need no model and
 * are not listed.
 * With [cloud] on, the tutor and test writing work whether or not their files are here.
 */
fun featureReport(
    models: List<ModelStatus>,
    cloud: Boolean = false,
): List<FeatureState> {
    val files = Files(models)
    val report =
        listOf(
            files.needs(Feature.TUTOR, ModelPurpose.LANGUAGE),
            // Search by words is always there.
            FeatureState(Feature.SEARCH, files.fullElse(ModelPurpose.SEARCH, Level.REDUCED), files.runs(ModelPurpose.SEARCH)),
            files.needs(Feature.SCANS, ModelPurpose.READING),
            files.needs(Feature.EQUATIONS, ModelPurpose.FORMULA),
            FeatureState(Feature.HANDWRITING, files.writing(), files.runs(ModelPurpose.HANDWRITING)),
            files.needs(Feature.SPEECH, ModelPurpose.SPEECH),
            // Without its own model the tutor writes the questions, and without either they are made by rules.
            FeatureState(Feature.TEST_WRITING, files.fullElse(ModelPurpose.QUESTIONS, Level.REDUCED)),
        )
    if (!cloud) return report
    return report.map {
        if (it.feature == Feature.TUTOR || it.feature == Feature.TEST_WRITING) FeatureState(it.feature, Level.FULL) else it
    }
}

/** The model files as the report asks about them. */
private class Files(
    private val models: List<ModelStatus>,
) {
    private fun of(purpose: ModelPurpose) = models.filter { it.model.asset.purpose == purpose }

    private fun installed(status: ModelStatus) =
        status.state != ModelState.NotInstalled && status.state !is ModelState.Importing && status.fit != Fit.UNSUPPORTED

    fun runs(purpose: ModelPurpose) = of(purpose).any { it.fit != Fit.UNSUPPORTED }

    /** Every file of the kind is needed; [otherwise] is what is left without them. */
    fun fullElse(
        purpose: ModelPurpose,
        otherwise: Level,
    ) = if (of(purpose).isNotEmpty() && of(purpose).all(::installed)) Level.FULL else otherwise

    fun needs(
        feature: Feature,
        purpose: ModelPurpose,
    ) = FeatureState(feature, fullElse(purpose, Level.OFF), runs(purpose))

    /** The words reader works alone; maths needs its two files as well. */
    fun writing(): Level {
        val words = of(ModelPurpose.HANDWRITING).any { installed(it) && it.model.asset.family == WORDS_FAMILY }
        return fullElse(ModelPurpose.HANDWRITING, if (words) Level.REDUCED else Level.OFF)
    }
}

private const val WORDS_FAMILY = "ppocrv6"
