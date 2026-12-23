package com.cloudspace.common

/** Keyset pagination: the repository fetches one extra row to detect the end. */
data class Page<T>(
    val items: List<T>,
    val size: Int,
    val hasNext: Boolean,
    val nextAfterId: Long?,
) {
    companion object {
        fun validateSize(size: Int) {
            require(size in 1..100) { "size must be between 1 and 100" }
        }

        fun <T> from(rows: List<T>, size: Int, idOf: (T) -> Long): Page<T> {
            validateSize(size)
            val items = rows.take(size)
            val hasNext = rows.size > size
            return Page(items, size, hasNext, if (hasNext) idOf(items.last()) else null)
        }
    }
}
