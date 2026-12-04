package com.pary.app.data

/** A sync worker reports success only after queued state changes are committed. */
internal fun <T> completeAfterPersistenceFlush(
    flush: () -> Boolean,
    onSuccess: () -> T,
    onFailure: () -> T,
): T = if (flush()) onSuccess() else onFailure()
