package com.pary.app.notify

/**
 * A Telegram update that creates a draft is acknowledged only after the draft is durable.
 */
internal fun checkpointAfterDraftFlush(
    flushDrafts: () -> Boolean,
    checkpoint: () -> Boolean,
): Boolean {
    if (!flushDrafts()) return false
    return checkpoint()
}
