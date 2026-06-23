package com.newdex.semantic.search.adapter.domain.service

import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchIngestRequest
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchIngestResponse
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchSettingsResponse
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchSettingsUpdateRequest
import com.newdex.semantic.search.adapter.domain.entity.CourseSemanticSearchSettingEntity
import com.newdex.semantic.search.adapter.domain.enums.IndexingStatus
import com.newdex.semantic.search.adapter.domain.repository.CourseSemanticSearchSettingRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.ResponseStatus

@Service
class CourseSemanticSearchSettingsService(
    private val settingRepository: CourseSemanticSearchSettingRepository,
    private val ingestJobService: CourseSemanticSearchIngestJobService,
) {
    @Transactional
    fun getSettings(courseId: Long): CourseSemanticSearchSettingsResponse {
        return findOrCreate(courseId).toResponse()
    }

    @Transactional
    fun updateSettings(courseId: Long, request: CourseSemanticSearchSettingsUpdateRequest): CourseSemanticSearchSettingsResponse {
        val entity = findOrCreate(courseId)
        entity.isEnabled = request.isEnabled
        return settingRepository.save(entity).toResponse()
    }

    @Transactional
    fun ingest(courseId: Long, request: CourseSemanticSearchIngestRequest): CourseSemanticSearchIngestResponse {
        if (courseId != request.courseId) {
            throw CourseIdMismatchException(courseId, request.courseId)
        }

        val entity = findOrCreate(courseId)
        if (!entity.isEnabled) {
            throw CourseSemanticSearchDisabledException(courseId)
        }

        entity.indexingStatus = IndexingStatus.INDEXING
        entity.indexedAt = null
        settingRepository.save(entity)

        ingestJobService.runAsync(courseId, request.materials)

        return CourseSemanticSearchIngestResponse(
            courseId = courseId,
            accepted = true,
            indexingStatus = IndexingStatus.INDEXING,
        )
    }

    private fun findOrCreate(courseId: Long): CourseSemanticSearchSettingEntity {
        return settingRepository.findById(courseId).orElseGet {
            settingRepository.save(CourseSemanticSearchSettingEntity(courseId = courseId))
        }
    }

    private fun CourseSemanticSearchSettingEntity.toResponse(): CourseSemanticSearchSettingsResponse {
        return CourseSemanticSearchSettingsResponse(
            courseId = courseId,
            isEnabled = isEnabled,
            indexingStatus = indexingStatus,
        )
    }
}

@ResponseStatus(HttpStatus.BAD_REQUEST)
class CourseIdMismatchException(expectedCourseId: Long, actualCourseId: Long) : RuntimeException(
    "courseId in path and body must match: expected=$expectedCourseId actual=$actualCourseId",
)

@ResponseStatus(HttpStatus.CONFLICT)
class CourseSemanticSearchDisabledException(courseId: Long) : RuntimeException(
    "Course semantic search is disabled for courseId=$courseId",
)
