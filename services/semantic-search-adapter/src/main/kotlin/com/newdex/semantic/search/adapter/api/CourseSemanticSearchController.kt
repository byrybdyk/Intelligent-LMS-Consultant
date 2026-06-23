package com.newdex.semantic.search.adapter.api

import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchIngestRequest
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchIngestResponse
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchSettingsResponse
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchSettingsUpdateRequest
import com.newdex.semantic.search.adapter.domain.service.CourseSemanticSearchSettingsService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/v1/semantic-search-service/courses")
class CourseSemanticSearchController(
    private val settingsService: CourseSemanticSearchSettingsService,
) {
    @GetMapping("/{courseId}/settings")
    fun getSettings(@PathVariable courseId: Long): CourseSemanticSearchSettingsResponse {
        return settingsService.getSettings(courseId)
    }

    @PutMapping("/{courseId}/settings")
    fun updateSettings(
        @PathVariable courseId: Long,
        @RequestBody request: CourseSemanticSearchSettingsUpdateRequest,
    ): CourseSemanticSearchSettingsResponse {
        return settingsService.updateSettings(courseId, request)
    }

    @PostMapping("/{courseId}/ingest")
    fun ingest(
        @PathVariable courseId: Long,
        @RequestBody request: CourseSemanticSearchIngestRequest,
    ): ResponseEntity<CourseSemanticSearchIngestResponse> {
        val response = settingsService.ingest(courseId, request)
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response)
    }
}