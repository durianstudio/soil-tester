package com.soiltester.data.model

/** A plot with its readings (newest first) evaluated against the plot's crop. */
data class PlotSummary(
    val plot: Plot,
    /** Newest first. */
    val readings: List<SoilReading>,
) {
    val latest: SoilReading? get() = readings.firstOrNull()
    val evaluation: Evaluation? by lazy { latest?.let { SoilScore.evaluate(it, plot.cropInfo) } }

    /** Scores of up to the last [n] readings, oldest first (for the little bar chart). */
    fun recentScores(n: Int = 4): List<Int> =
        readings.take(n).map { SoilScore.evaluate(it, plot.cropInfo).score }.reversed()
}
