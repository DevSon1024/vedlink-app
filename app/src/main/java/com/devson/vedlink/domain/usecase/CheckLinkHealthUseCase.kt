package com.devson.vedlink.domain.usecase

import com.devson.vedlink.data.network.health.LinkHealthChecker
import com.devson.vedlink.data.network.health.LinkHealthResult
import com.devson.vedlink.domain.repository.LinkRepository
import javax.inject.Inject

class CheckLinkHealthUseCase @Inject constructor(
    private val linkHealthChecker: LinkHealthChecker,
    private val linkRepository: LinkRepository
) {
    suspend operator fun invoke(linkId: Int, url: String): Result<LinkHealthResult> {
        return try {
            val result = linkHealthChecker.checkHealth(url)
            linkRepository.updateLinkHealth(
                linkId = linkId,
                checkedAt = result.checkedAt,
                status = result.status,
                code = result.statusCode
            )
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
