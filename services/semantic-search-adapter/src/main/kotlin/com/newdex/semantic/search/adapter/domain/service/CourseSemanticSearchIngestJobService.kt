package com.newdex.semantic.search.adapter.domain.service

import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchIndexedMaterialPayload
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchIndexerRequest
import com.newdex.semantic.search.adapter.domain.dto.CourseSemanticSearchMaterialRequest
import com.newdex.semantic.search.adapter.domain.entity.CourseSemanticSearchSettingEntity
import com.newdex.semantic.search.adapter.domain.enums.IndexingStatus
import com.newdex.semantic.search.adapter.domain.repository.CourseSemanticSearchSettingRepository
import jakarta.persistence.EntityNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient
import java.time.LocalDateTime
import java.util.Base64

@Service
class CourseSemanticSearchIngestJobService(
    webClientBuilder: WebClient.Builder,
    private val settingRepository: CourseSemanticSearchSettingRepository,
) {
    private val log = LoggerFactory.getLogger(CourseSemanticSearchIngestJobService::class.java)

    private val webClient: WebClient = webClientBuilder.build()

    @Value("\${file.service.download-url-template}")
    private lateinit var fileDownloadUrlTemplate: String

    @Value("\${semantic.search.service.url}")
    private lateinit var pythonServiceUrl: String

    @Async
    fun runAsync(courseId: Long, materials: List<CourseSemanticSearchMaterialRequest>) {
        try {
            val payload = CourseSemanticSearchIndexerRequest(
                courseId = courseId,
                materials = materials.map { material ->
                    val bytes = downloadFile(material)
                    CourseSemanticSearchIndexedMaterialPayload(
                        fileId = material.fileId,
                        fileName = material.fileName,
                        contentBase64 = Base64.getEncoder().encodeToString(bytes),
                    )
                },
            )

            webClient.post()
                .uri("${pythonServiceUrl}/v1/semantic-search-service/courses/{courseId}/ingest", courseId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .toBodilessEntity()
                .block()

            updateStatus(courseId, IndexingStatus.INDEXED, LocalDateTime.now())
        } catch (exception: Exception) {
            log.error("Failed to ingest course semantic search materials for courseId={}", courseId, exception)
            updateStatus(courseId, IndexingStatus.NOT_INDEXED, null)
        }
    }

    private fun downloadFile(material: CourseSemanticSearchMaterialRequest): ByteArray {
        val url = fileDownloadUrlTemplate.replace("{fileId}", material.fileId)
        return webClient.get()
            .uri(url)
            .retrieve()
            .bodyToMono(ByteArray::class.java)
            .block() ?: throw IllegalStateException("Empty file content for fileId=${material.fileId}")
    }

    private fun updateStatus(courseId: Long, indexingStatus: IndexingStatus, indexedAt: LocalDateTime?) {
        val entity: CourseSemanticSearchSettingEntity = settingRepository.findById(courseId)
            .orElseThrow { EntityNotFoundException("Course settings not found for courseId=$courseId") }

        entity.indexingStatus = indexingStatus
        entity.indexedAt = indexedAt
        settingRepository.save(entity)
    }
}
