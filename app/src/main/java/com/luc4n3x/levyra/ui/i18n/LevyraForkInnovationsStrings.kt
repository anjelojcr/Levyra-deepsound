package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.data.ContextTimeBucket

internal data class LevyraForkInnovationsCopy(
    val ultraLiteTitle: String,
    val ultraLiteSubtitle: String,
    val cacheLimitTitle: String,
    val cacheLimitSubtitle: String,
    val cacheLimitAuto: String,
    val cacheLimitMbTemplate: String,
    val cacheClearTitle: String,
    val cacheUsageTemplate: String,
    val cacheClearedTemplate: String,
    val momentsTitle: String,
    val momentsAction: String,
    val momentLabelHint: String,
    val markLoopStart: String,
    val markLoopEnd: String,
    val saveMomentNow: String,
    val momentsEmpty: String,
    val toggleAbLoop: String,
    val loopActivePrefix: String,
    val clearAbLoop: String,
    val memoryTitle: String,
    val memoryHint: String,
    val doctorTitle: String,
    val doctorSummaryTemplate: String,
    val doctorBatchLrcTitle: String,
    val doctorBatchLrcSubtitle: String,
    val doctorBatchLrcAction: String,
    val doctorBatchLrcResultTemplate: String,
    val doctorCleanTagsTitle: String,
    val doctorFixAction: String,
    val doctorNoIssues: String,
    val doctorDuplicatesTitle: String,
    val doctorNoDuplicates: String,
    val doctorKeepBest: String,
    val assistantTitle: String,
    val assistantReady: String,
    val assistantOfflineReady: String,
    val assistantConfigTitle: String,
    val assistantConfigHint: String,
    val assistantApiKeyLabel: String,
    val assistantInputHint: String,
    val assistantSend: String,
    val assistantQuickPrompts: List<String>,
    val contextMorning: String,
    val contextAfternoon: String,
    val contextEvening: String,
    val contextNight: String,
    val contextChipTemplate: String
) {
    fun formatCacheLimit(mb: Int): String =
        if (mb <= 0) cacheLimitAuto else String.format(cacheLimitMbTemplate, mb)

    fun formatCacheUsage(formattedSize: String): String =
        String.format(cacheUsageTemplate, formattedSize)

    fun formatCacheCleared(formattedSize: String): String =
        String.format(cacheClearedTemplate, formattedSize)

    fun formatDoctorSummary(duplicates: Int, cleanups: Int, total: Int): String =
        String.format(doctorSummaryTemplate, duplicates, cleanups, total)

    fun formatBatchLrcResult(saved: Int, alreadyPresent: Int): String =
        String.format(doctorBatchLrcResultTemplate, saved, alreadyPresent)

    fun formatContextChip(bucket: ContextTimeBucket, artist: String): String {
        val period = when (bucket) {
            ContextTimeBucket.Morning -> contextMorning
            ContextTimeBucket.Afternoon -> contextAfternoon
            ContextTimeBucket.Evening -> contextEvening
            ContextTimeBucket.Night -> contextNight
        }
        return String.format(contextChipTemplate, period, artist)
    }
}

internal fun LevyraStrings.forkInnovationsCopy(): LevyraForkInnovationsCopy = LevyraForkInnovationsCopy(
    ultraLiteTitle = value("ultraLiteTitle"),
    ultraLiteSubtitle = value("ultraLiteSubtitle"),
    cacheLimitTitle = value("cacheLimitTitle"),
    cacheLimitSubtitle = value("cacheLimitSubtitle"),
    cacheLimitAuto = value("cacheLimitAuto"),
    cacheLimitMbTemplate = value("cacheLimitMb"),
    cacheClearTitle = value("cacheClearTitle"),
    cacheUsageTemplate = value("cacheUsageSubtitle"),
    cacheClearedTemplate = value("cacheClearedToast"),
    momentsTitle = value("momentsTitle"),
    momentsAction = value("momentsAction"),
    momentLabelHint = value("momentLabelHint"),
    markLoopStart = value("momentMarkStart"),
    markLoopEnd = value("momentMarkEnd"),
    saveMomentNow = value("momentSaveNow"),
    momentsEmpty = value("momentsEmpty"),
    toggleAbLoop = value("momentToggleLoop"),
    loopActivePrefix = value("momentLoopActive"),
    clearAbLoop = value("momentClearLoop"),
    memoryTitle = value("memoryTitle"),
    memoryHint = value("memoryHint"),
    doctorTitle = value("doctorTitle"),
    doctorSummaryTemplate = value("doctorSummary"),
    doctorBatchLrcTitle = value("doctorBatchLrcTitle"),
    doctorBatchLrcSubtitle = value("doctorBatchLrcSubtitle"),
    doctorBatchLrcAction = value("doctorBatchLrcAction"),
    doctorBatchLrcResultTemplate = value("doctorBatchLrcResult"),
    doctorCleanTagsTitle = value("doctorCleanTagsTitle"),
    doctorFixAction = value("doctorFixAction"),
    doctorNoIssues = value("doctorNoIssues"),
    doctorDuplicatesTitle = value("doctorDuplicatesTitle"),
    doctorNoDuplicates = value("doctorNoDuplicates"),
    doctorKeepBest = value("doctorKeepBest"),
    assistantTitle = value("assistantTitle"),
    assistantReady = value("assistantReady"),
    assistantOfflineReady = value("assistantOfflineReady"),
    assistantConfigTitle = value("assistantConfigTitle"),
    assistantConfigHint = value("assistantConfigHint"),
    assistantApiKeyLabel = value("assistantApiKeyLabel"),
    assistantInputHint = value("assistantInputHint"),
    assistantSend = value("assistantSend"),
    assistantQuickPrompts = listOf(
        value("assistantPrompt1"),
        value("assistantPrompt2"),
        value("assistantPrompt3"),
        value("assistantPrompt4")
    ),
    contextMorning = value("contextDjMorning"),
    contextAfternoon = value("contextDjAfternoon"),
    contextEvening = value("contextDjEvening"),
    contextNight = value("contextDjNight"),
    contextChipTemplate = value("contextDjChip")
)
