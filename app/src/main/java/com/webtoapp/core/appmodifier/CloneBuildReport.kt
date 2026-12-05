package com.webtoapp.core.appmodifier

enum class CloneStepStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED,
    SKIPPED
}

data class CloneBuildStep(
    val key: String,
    val label: String,
    val status: CloneStepStatus = CloneStepStatus.PENDING,
    val detail: String? = null,
    val durationMs: Long = 0L
)

class CloneBuildReport {

    private val steps = LinkedHashMap<String, CloneBuildStep>()
    private val notes = ArrayList<String>()
    private var startedAt = 0L
    private var finishedAt = 0L

    @Synchronized
    fun begin() {
        startedAt = System.currentTimeMillis()
    }

    @Synchronized
    fun start(key: String, label: String) {
        steps[key] = CloneBuildStep(key = key, label = label, status = CloneStepStatus.RUNNING)
    }

    @Synchronized
    fun done(key: String, detail: String? = null) {
        val previous = steps[key] ?: return
        steps[key] = previous.copy(status = CloneStepStatus.DONE, detail = detail)
    }

    @Synchronized
    fun failed(key: String, message: String) {
        val previous = steps[key] ?: return
        steps[key] = previous.copy(status = CloneStepStatus.FAILED, detail = message)
    }

    @Synchronized
    fun skipped(key: String, reason: String) {
        val previous = steps[key] ?: return
        steps[key] = previous.copy(status = CloneStepStatus.SKIPPED, detail = reason)
    }

    @Synchronized
    fun note(message: String) {
        notes += message
    }

    @Synchronized
    fun finish() {
        finishedAt = System.currentTimeMillis()
    }

    @Synchronized
    fun snapshot(): List<CloneBuildStep> = steps.values.toList()

    @Synchronized
    fun notesSnapshot(): List<String> = notes.toList()

    @Synchronized
    fun durationMs(): Long =
        if (startedAt == 0L) 0L else (finishedAt.takeIf { it > 0 } ?: System.currentTimeMillis()) - startedAt

    @Synchronized
    fun hasFailure(): Boolean = steps.values.any { it.status == CloneStepStatus.FAILED }

    @Synchronized
    fun toText(): String {
        val builder = StringBuilder()
        steps.values.forEach { step ->
            builder.append('[').append(step.status.name).append("] ")
                .append(step.label)
            if (!step.detail.isNullOrBlank()) {
                builder.append(" — ").append(step.detail)
            }
            builder.append('\n')
        }
        notes.forEach { builder.append("• ").append(it).append('\n') }
        return builder.toString().trimEnd()
    }
}
