package com.example.catchcheck.batch

import com.example.catchcheck.species.ScreeningVerdict
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory batch manager for the current inspection session.
 *
 * A future version will persist batches via Room. This singleton holds the
 * current batch in memory so it survives Compose recomposition and navigation.
 */
object BatchManager {

    private val _records = MutableStateFlow<List<BatchRecord>>(emptyList())
    val records: StateFlow<List<BatchRecord>> = _records.asStateFlow()

    val isEmpty: Boolean get() = _records.value.isEmpty()
    val size: Int get() = _records.value.size

    val belowCount: Int get() = _records.value.count { it.verdict == ScreeningVerdict.BELOW }
    val aboveCount: Int get() = _records.value.count { it.verdict == ScreeningVerdict.ABOVE }
    val reviewCount: Int get() = _records.value.count { it.verdict == ScreeningVerdict.REVIEW }

    /** Add a classified fish to the batch. */
    fun add(record: BatchRecord) {
        _records.value = _records.value + record
    }

    /** Clear the entire batch. */
    fun clear() {
        _records.value = emptyList()
    }
}
