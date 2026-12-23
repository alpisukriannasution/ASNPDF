package com.asnproject.asnpdf.util

class InsufficientMemoryException(message: String) : RuntimeException(message)

object MemoryGuard {
    private const val MIN_FREE_MB = 40L

    fun checkMemory(operationName: String) {
        val runtime = Runtime.getRuntime()
        val freeMb = (runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory()) / (1024 * 1024)
        if (freeMb < MIN_FREE_MB) {
            throw InsufficientMemoryException("Memori tidak cukup untuk $operationName: tersedia ${freeMb}MB")
        }
    }
}
