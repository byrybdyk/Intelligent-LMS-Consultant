package com.newdex.semantic.search.adapter.domain.dto

import com.newdex.semantic.search.adapter.domain.enums.IndexingStatus

data class CourseSemanticSearchSettingsResponse(
    val courseId: Long,
    val isEnabled: Boolean,
    val indexingStatus: IndexingStatus,
)

data class CourseSemanticSearchSettingsUpdateRequest(
    val isEnabled: Boolean,
)

data class CourseSemanticSearchIngestRequest(
    val courseId: Long,
    val materials: List<CourseSemanticSearchMaterialRequest>,
)

data class CourseSemanticSearchMaterialRequest(
    val fileId: String,
    val fileName: String,
)

data class CourseSemanticSearchIngestResponse(
    val courseId: Long,
    val accepted: Boolean,
    val indexingStatus: IndexingStatus,
)

data class CourseSemanticSearchIndexedMaterialPayload(
    val fileId: String,
    val fileName: String,
    val contentBase64: String,
)

data class CourseSemanticSearchIndexerRequest(
    val courseId: Long,
    val materials: List<CourseSemanticSearchIndexedMaterialPayload>,
)