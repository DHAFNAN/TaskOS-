package com.example.data.repository

/**
 * Marker interface for offline-first repositories separating domain logic from storage engines.
 * Designed to allow optional future sync adapters without rewriting domain or UI layers.
 */
interface TaskOsRepository
