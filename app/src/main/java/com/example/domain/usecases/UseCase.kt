package com.example.domain.usecases

/**
 * Base contract for domain use cases keeping business rules independent from UI and storage.
 */
interface SuspendUseCase<in Params, out Result> {
    suspend operator fun invoke(params: Params): Result
}
