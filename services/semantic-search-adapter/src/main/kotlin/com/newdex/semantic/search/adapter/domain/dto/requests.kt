requests.kt
package com.newdex.services.contract.grading.external.proctoring

import jakarta.validation.Valid
import jakarta.validation.constraints.Future
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

data class CreateOnlineProctoringExternalRequest(
    @field:NotBlank
    @field:Size(max = 255)
    val name: String,
    
    @field:Positive
    val courseId: Long,
    
    val proctoredModuleIds: List<Long>,
    
    @field:Valid
    val attempt: CreateOnlineProctoringAttemptExternalRequest,
    
    val settings: OnlineProctoringSettings = OnlineProctoringSettings()
)

data class CreateOnlineProctoringAttemptExternalRequest(
    @field:Future
    val plannedToStartAt: LocalDateTime?,
    
    @field:Positive
    val durationInMinutes: Int?,
    
    @field:Valid
    val participants: List<ParticipantOnlineProctoringAttemptDto>,
    
    val isLeavePageTrackingEnabled: Boolean = true
)

data class OnlineProctoringSettings(
    val enableFaceDetection: Boolean = true,
    val enableObjectDetection: Boolean = true,
    val enableTabSwitchDetection: Boolean = true,
    val screenshotIntervalSeconds: Int = 30,
    val enableLiveProctoring: Boolean = true
)

data class ParticipantOnlineProctoringAttemptDto(
    val type: ProctoringParticipantType = ProctoringParticipantType.INCLUDE,
    @field:Positive
    val programId: Long? = null,
    @field:Positive
    val groupId: Long? = null,
    val studentId: String? = null,
)

enum class ProctoringParticipantType {
    INCLUDE, EXCLUDE
}



responses.kt
package com.newdex.services.contract.grading.external.proctoring

data class ProctoringEduSessionExternalResponse(
    val sessionId: String,
    val embedUrl: String,
    val status: String,
)

data class EmbedUrlExternalResponse(
    val url: String,
    val sessionId: String,
)

ProctoringEduDto.kt

package com.newdex.services.contract.grading.internal.proctoring

import jakarta.validation.constraints.*
import java.time.LocalDateTime
import com.newdex.services.contract.grading.internal.proctoring.ProctoringViolationType

data class StartProctoringEduSessionRequest(
    @field:Positive
    val attemptId: Long,
    @field:NotBlank
    val studentId: String,
    @field:Positive
    val moduleId: Long,
    val settings: ProctoringEduSettings? = null,
)

data class ProctoringEduSettings(
    val enableFaceDetection: Boolean = true,
    val enableObjectDetection: Boolean = true,
    val enableTabSwitchDetection: Boolean = true,
    val screenshotIntervalSeconds: Int = 30,
)

data class ProctoringEduSessionResponse(
    val sessionId: String,
    val embedUrl: String,
    val status: ProctoringEduSessionStatus,
)

enum class ProctoringEduSessionStatus {
    ACTIVE, ENDED, ERROR,
}

data class ProctoringEduWebhookEvent(
    val attemptId: Long,
    val studentId: String,
    val sessionId: String,
    val eventType: ProctoringEduEventType,
    val timestamp: LocalDateTime,
    val details: ProctoringEduEventDetails? = null,
)

enum class ProctoringEduEventType {
    SESSION_STARTED, SESSION_ENDED, VIOLATION_DETECTED,
    FACE_MISMATCH, MULTIPLE_FACES, OBJECT_DETECTED, SCREENSHOT_TAKEN,
}

data class ProctoringEduEventDetails(
    val violationType: String? = null,
    val confidence: Double? = null,
    val screenshotUrl: String? = null,
    val metadata: Map<String, Any>? = null,
)

data class ProctoringEduReportResponse(
    val sessionId: String,
    val attemptId: Long,
    val studentId: String,
    val startTime: LocalDateTime,
    val endTime: LocalDateTime? = null,
    val violations: List<ProctoringEduViolation>,
    val screenshots: List<String>,
    val summary: ProctoringEduSummary,
)

data class ProctoringEduViolation(
    val type: ProctoringViolationType,
    val timestamp: LocalDateTime,
    val severity: ViolationSeverity,
    val screenshotUrl: String? = null,
)

enum class ViolationSeverity {
    LOW, MEDIUM, HIGH, CRITICAL,
}

data class ProctoringEduSummary(
    val totalViolations: Int,
    val criticalViolations: Int,
    val isPassed: Boolean,
    val recommendation: String? = null,
)

events.kt
package com.newdex.services.contract.grading.internal.proctoring

import com.newdex.services.contract.common.internal.NewdexEvent
import com.newdex.services.contract.common.internal.NewdexEventType
import com.newdex.services.contract.common.internal.NewdexEventVersion

data class ProctoringEduSessionEventV1(
    val attemptId: Long,
    val studentId: String,
    val sessionId: String,
    val eventType: ProctoringEduEventType,
    val details: Map<String, Any>? = null,
) : NewdexEvent(
    eventType = NewdexEventType.PROCTORING_EDU_SESSION_EVENT,
    eventVersion = NewdexEventVersion.V1,
)


ProctoringEduWebhookDto.kt
package com.newdex.services.contract.grading.internal.proctoring

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.LocalDateTime

data class ProctoringWebhookPayload(
    @JsonProperty("identifier")
    val identifier: String,
    @JsonProperty("status")
    val status: String,
    @JsonProperty("score")
    val score: Double,
    @JsonProperty("duration")
    val duration: Double? = null,
    @JsonProperty("startedAt")
    val startedAt: String? = null,
    @JsonProperty("stoppedAt")
    val stoppedAt: String? = null,
    @JsonProperty("student")
    val student: String? = null,
    @JsonProperty("proctor")
    val proctor: String? = null,
    @JsonProperty("comment")
    val comment: String? = null,
    @JsonProperty("link")
    val link: String? = null
)

enum class ProctoringWebhookStatus {
    ACCEPTED, REJECTED, STOPPED, STARTED, SKIPPED
}

ProctoringEduController.kt

package com.newdex.services.gateway.api.http.proctoring

import com.newdex.services.contract.grading.internal.proctoring.ProctoringWebhookPayload
import com.newdex.services.gateway.domain.service.proctoring.ProctoringEduGatewayService
import org.springframework.web.bind.annotation.*
import com.newdex.services.contract.grading.external.proctoring.CreateOnlineProctoringExternalRequest
import com.newdex.services.contract.grading.external.proctoring.CreateOnlineProctoringResponse
import jakarta.validation.Valid

@RestController
@RequestMapping("/v2/proctoring-edu")
class ProctoringEduController(
    private val proctoringEduGatewayService: ProctoringEduGatewayService,
) {
    @PostMapping("/webhook")
    fun handleWebhook(
        @RequestBody payload: ProctoringWebhookPayload,
        @RequestHeader("X-Api-Key") apiKey: String,
    ): Map<String, String> {
        proctoringEduGatewayService.handleWebhook(payload, apiKey)
        return mapOf("status" to "ok")
    }

    @GetMapping("/token")
    fun getToken(
        @RequestParam attemptId: Long,
        @RequestParam moduleId: Long,
        @RequestParam userId: Long,
    ): TokenResponse {
        return proctoringEduGatewayService.getToken(attemptId, moduleId, userId)
    }

    @PostMapping("/create")
    fun createOnlineProctoring(
        @RequestBody @Valid request: CreateOnlineProctoringExternalRequest
    ): CreateOnlineProctoringResponse {
        return proctoringEduGatewayService.createOnlineProctoring(request)
    }
}

data class TokenResponse(val token: String)

GradingServiceClient.kt
package com.newdex.services.gateway.domain.service.proctoring

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate

@Component
class GradingServiceClient(
   private val restTemplate: RestTemplate,
   private val objectMapper: ObjectMapper,
   @Value("\${services.grading.url:http://localhost:8082}")
   private val gradingServiceUrl: String,
) {

   inline fun <reified T> get(
       url: String,
       responseType: Class<T>,
   ): T {
       val fullUrl = "$gradingServiceUrl$url"
       return restTemplate.getForObject(fullUrl, responseType)
           ?: throw IllegalStateException("Empty response from grading service: $fullUrl")
   }

   inline fun <reified T> post(
       url: String,
       body: Any,
       responseType: Class<T>,
       headers: Map<String, Any?> = emptyMap(),
   ): T {
       val fullUrl = "$gradingServiceUrl$url"
       val httpHeaders = HttpHeaders().apply {
           contentType = MediaType.APPLICATION_JSON
           headers.forEach { (key, value) ->
               value?.let { set(key, it.toString()) }
           }
       }

       val entity = HttpEntity(body, httpHeaders)
       return restTemplate.postForObject(fullUrl, entity, responseType)
           ?: throw IllegalStateException("Empty response from grading service: $fullUrl")
   }

   fun postWithoutResponse(
       url: String,
       body: Any,
       headers: Map<String, Any?> = emptyMap(),
   ) {
       val fullUrl = "$gradingServiceUrl$url"
       val httpHeaders = HttpHeaders().apply {
           contentType = MediaType.APPLICATION_JSON
           headers.forEach { (key, value) ->
               value?.let { set(key, it.toString()) }
           }
       }

       val entity = HttpEntity(body, httpHeaders)
       restTemplate.postForObject(fullUrl, entity, Unit::class.java)
   }
}

ProctoringEduGatewayService.kt
package com.newdex.services.gateway.domain.service.proctoring

import com.newdex.services.contract.grading.internal.proctoring.ProctoringWebhookPayload
import org.springframework.stereotype.Service
import com.newdex.services.contract.grading.external.proctoring.CreateOnlineProctoringExternalRequest
import com.newdex.services.contract.grading.external.proctoring.CreateOnlineProctoringResponse
import com.newdex.services.gateway.api.http.proctoring.TokenResponse

@Service
class ProctoringEduGatewayService(
    private val gradingServiceClient: GradingServiceClient,
) {
    fun handleWebhook(payload: ProctoringWebhookPayload, apiKey: String) {
        gradingServiceClient.postWithoutResponse(
            url = "/api/v2/proctoring-edu/webhook",
            body = payload,
            headers = mapOf("X-Api-Key" to apiKey)
        )
    }

    fun createOnlineProctoring(request: CreateOnlineProctoringExternalRequest): CreateOnlineProctoringResponse {
        return gradingServiceClient.post(
            url = "/api/v2/proctoring-edu/create",
            body = request,
            responseType = CreateOnlineProctoringResponse::class.java
        )
    }

    fun getToken(attemptId: Long, moduleId: Long, userId: Long): TokenResponse {
        return gradingServiceClient.get(
            url = "/api/v2/proctoring-edu/token?attemptId=$attemptId&moduleId=$moduleId&userId=$userId",
            responseType = TokenResponse::class.java
        )
    }
}


ProctoringEduController.kt
package com.newdex.services.grading.api.http.proctoring

import com.newdex.services.contract.grading.internal.proctoring.ProctoringWebhookPayload
import com.newdex.services.grading.config.properties.ProctoringEduConfig
import com.newdex.services.grading.domain.proctoring.service.ProctoringEduTokenService
import com.newdex.services.grading.domain.proctoring.service.OnlineProctoringResultService
import org.springframework.web.bind.annotation.*
import com.newdex.services.contract.grading.internal.proctoring.CreateOnlineProctoringInternalRequest
import com.newdex.services.contract.grading.internal.proctoring.CreateOnlineProctoringInternalResponse
import com.newdex.services.grading.domain.proctoring.service.ProctoringEduService
import jakarta.validation.Valid

@RestController
@RequestMapping("/api/v2/proctoring-edu")
class ProctoringEduController(
    private val proctoringEduConfig: ProctoringEduConfig,
    private val proctoringResultService: OnlineProctoringResultService,
    private val proctoringEduTokenService: ProctoringEduTokenService,
    private val proctoringEduService: ProctoringEduService,
) {
    @PostMapping("/webhook")
    fun handleWebhook(
        @RequestBody payload: ProctoringWebhookPayload,
        @RequestHeader("X-Api-Key") apiKey: String,
    ): Map<String, String> {
        if (apiKey != proctoringEduConfig.api.key) {
            throw SecurityException("Invalid API key")
        }
        proctoringResultService.saveResult(
            identifier = payload.identifier,
            status = payload.status,
            score = payload.score
        )
        return mapOf("status" to "ok")
    }

    @PostMapping("/create")
    fun createOnlineProctoring(
        @RequestBody @Valid request: CreateOnlineProctoringInternalRequest
    ): CreateOnlineProctoringInternalResponse {
        return proctoringEduService.createOnlineProctoring(request)
    }

    @GetMapping("/token")
    fun getToken(
        @RequestParam attemptId: Long,
        @RequestParam moduleId: Long,
        @RequestParam userId: Long,
    ): TokenResponse {
        val token = proctoringEduTokenService.generateToken(attemptId, moduleId, userId)
        return TokenResponse(token)
    }

    data class TokenResponse(val token: String)
}

ProctoringEduConfig.kt
package com.newdex.services.grading.config.properties

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "proctoring.edu")
class ProctoringEduConfig {
    lateinit var api: ApiConfig
    lateinit var webhook: WebhookConfig
    var enabled: Boolean = false

    data class ApiConfig(
        var url: String = "https://api.proctoringedu.com/v1",
        var key: String = "",
        var timeout: Long = 30000
    )

    data class WebhookConfig(
        var secret: String = ""
    )
}


ProctoringEduService.kt
package com.newdex.services.grading.domain.proctoring.service

import com.newdex.services.common.logging.log
import com.newdex.services.grading.config.properties.ProctoringEduConfig
import com.newdex.services.contract.grading.internal.proctoring.*
import com.newdex.services.grading.domain.proctoring.service.action.v2.HandleProctoringEduWebhookActionV2
import com.newdex.services.grading.infrastructure.http.ProctoringEduClient
import com.newdex.services.grading.infrastructure.storage.proctoring.model.ProctoringEduSessionEntity
import com.newdex.services.grading.infrastructure.storage.proctoring.model.ProctoringEduSessionStatus
import com.newdex.services.grading.infrastructure.storage.proctoring.repo.ProctoringEduSessionRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import org.springframework.security.core.context.SecurityContextHolder
import com.fasterxml.jackson.databind.ObjectMapper
import com.newdex.services.grading.infrastructure.storage.proctoring.repo.OnlineProctoringRepository
import com.newdex.services.grading.infrastructure.storage.proctoring.repo.OnlineProctoringAttemptRepository
import com.newdex.services.grading.domain.gradingPolicy.model.ProctoredModuleRepository
import com.newdex.services.grading.domain.onlineproctoring.model.OnlineProctoringStatus
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest

@Service
class ProctoringEduService(
   private val proctoringEduClient: ProctoringEduClient,
   private val proctoringAttemptService: ProctoringAttemptService,
   private val proctoringEduSessionRepository: ProctoringEduSessionRepository,
   private val handleProctoringEduWebhookAction: HandleProctoringEduWebhookActionV2,
   private val eventPublisher: ApplicationEventPublisher,
   private val proctoringEduConfig: ProctoringEduConfig,
	private val onlineProctoringRepository: OnlineProctoringRepository,
    private val onlineProctoringAttemptRepository: OnlineProctoringAttemptRepository,
    private val proctoredModuleRepository: ProctoredModuleRepository,
    private val objectMapper: ObjectMapper,


) {
	fun createOnlineProctoring(request: CreateOnlineProctoringInternalRequest): CreateOnlineProctoringInternalResponse {
        log.info("Creating online proctoring: ${request.name}")
        
	val createdByUser = SecurityContextHolder.getContext().authentication.name

        val onlineProctoring = OnlineProctoringEntity(
            name = request.name,
            courseId = request.courseId,
            createdBy = createdByUser,
            settingsJson = objectMapper.writeValueAsString(request.settings)
        )
        
        onlineProctoring.proctoredModules.addAll(
            request.proctoredModuleIds.map { moduleId ->
                proctoredModuleRepository.findById(moduleId).orElseThrow()
            }
        )
        
        val saved = onlineProctoringRepository.save(onlineProctoring)
        
        val attempt = OnlineProctoringAttemptEntity(
            onlineProctoring = saved,
            attemptNumber = 1,
            status = OnlineProctoringStatus.PLANNED,
            plannedToStartAt = request.attempt.plannedToStartAt,
            durationInMinutes = request.attempt.durationInMinutes,
            isLeavePageTrackingEnabled = request.attempt.isLeavePageTrackingEnabled
        )
        
        val savedAttempt = onlineProctoringAttemptRepository.save(attempt)
        
        return CreateOnlineProctoringInternalResponse(
            onlineProctoringId = saved.id,
            attemptId = savedAttempt.id
        )
    }

   fun startSession(request: StartProctoringEduSessionRequest): ProctoringEduSessionResponse {
       log.info("Starting ProctoringEDU session for attempt: ${request.attemptId}")

       proctoringAttemptService.validateAttemptStatus(
           attemptId = request.attemptId,
           expectedStatus = OfflineProctoringStatus.OPEN_TO_CONNECT
       )

       val existingSession = proctoringEduSessionRepository
           .findByAttemptIdAndStudentId(request.attemptId, request.studentId)
       if (existingSession?.status == ProctoringEduSessionStatus.ACTIVE) {
           return ProctoringEduSessionResponse(
               sessionId = existingSession.sessionId,
               embedUrl = existingSession.embedUrl ?: "",
               status = ProctoringEduSessionStatus.ACTIVE
           )
       }

       val response = proctoringEduClient.createSession(request)

       val sessionEntity = ProctoringEduSessionEntity(
           attemptId = request.attemptId,
           sessionId = response.sessionId,
           studentId = request.studentId,
           moduleId = request.moduleId,
           status = ProctoringEduSessionStatus.ACTIVE,
           embedUrl = response.embedUrl,
           startedAt = LocalDateTime.now(),
       )
       proctoringEduSessionRepository.save(sessionEntity)

       eventPublisher.publishEvent(
           ProctoringEduSessionEventV1(
               attemptId = request.attemptId,
               studentId = request.studentId,
               sessionId = response.sessionId,
               eventType = ProctoringEduEventType.SESSION_STARTED,
           )
       )

       return response
   }

   fun handleWebhook(event: ProctoringEduWebhookEvent, signature: String?) {
       if (signature != null && proctoringEduConfig.webhook.secret.isNotBlank()) {
           val isValid = validateWebhookSignature(
               signature = signature,
               payload = event,
               secret = proctoringEduConfig.webhook.secret
           )
           if (!isValid) {
               log.warn("Invalid webhook signature for event: ${event.eventType}")
               throw SecurityException("Invalid webhook signature")
           }
       }

       log.info("Processing webhook: ${event.eventType} for attempt ${event.attemptId}")
       handleProctoringEduWebhookAction(event)
   }

   fun getReport(attemptId: Long): ProctoringEduReportResponse {
       log.info("Getting ProctoringEDU report for attempt: $attemptId")


       val sessions = proctoringEduSessionRepository.findByAttemptId(attemptId)
       if (sessions.isEmpty()) {
           throw IllegalStateException("No ProctoringEDU sessions found for attempt: $attemptId")
       }

       val session = sessions.find { it.status == ProctoringEduSessionStatus.ACTIVE }
           ?: sessions.maxByOrNull { it.createdAt }
           ?: throw IllegalStateException("No valid ProctoringEDU session found")

       return proctoringEduClient.getReport(session.sessionId)
   }

   fun getEmbedUrl(attemptId: Long, studentId: String): EmbedUrlResponse {
       log.info("Getting ProctoringEDU embed URL for attempt: $attemptId, student: $studentId")

       val session = proctoringEduSessionRepository.findByAttemptIdAndStudentId(attemptId, studentId)
           ?: throw IllegalStateException("No ProctoringEDU session found for attempt: $attemptId and student: $studentId")

       return EmbedUrlResponse(
           url = session.embedUrl ?: proctoringEduClient.getEmbedUrl(session.sessionId),
           sessionId = session.sessionId
       )
   }

   private fun validateWebhookSignature(signature: String, payload: Any, secret: String): Boolean {
       val expectedSignature = calculateHmacSha256(payload.toString(), secret)
       return signature == expectedSignature
   }

   private fun calculateHmacSha256(data: String, secret: String): String {
       val hmac = javax.crypto.Mac.getInstance("HmacSHA256")
       val secretKey = javax.crypto.spec.SecretKeySpec(secret.toByteArray(), "HmacSHA256")
       hmac.init(secretKey)
       val hash = hmac.doFinal(data.toByteArray())
       return hash.joinToString("") { "%02x".format(it) }
   }
}

data class EmbedUrlResponse(
   val url: String,
   val sessionId: String,
)


ProctoringEduTokenService.kt
package com.newdex.services.grading.domain.proctoring.service

import com.newdex.services.grading.config.properties.ProctoringEduConfig
import com.newdex.services.grading.infrastructure.storage.proctoring.repo.OfflineProctoringAttemptRepository
import com.newdex.services.grading.infrastructure.storage.proctoring.repo.UserRepository
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import org.springframework.stereotype.Service
import java.util.Date

@Service
class ProctoringEduTokenService(
    private val proctoringEduConfig: ProctoringEduConfig,
    private val offlineProctoringAttemptRepository: OfflineProctoringAttemptRepository,
    private val userRepository: UserRepository,
) {

    fun generateToken(attemptId: Long, moduleId: Long, userId: Long): String {
        val attempt = offlineProctoringAttemptRepository.findById(attemptId)
            .orElseThrow { IllegalArgumentException("Attempt not found: $attemptId") }
        
        val user = userRepository.findById(userId)
            .orElseThrow { IllegalArgumentException("User not found: $userId") }
        
        val now = Date()
        val expiration = Date(now.time + 8 * 3600 * 1000) // 8 часов
        
        val payload = mapOf(
            "username" to userId.toString(),
            "nickname" to (user.name ?: "Student $userId"),
            "identifier" to attemptId.toString(),
            "template" to "default",
            "subject" to "Module $moduleId",
            "timeout" to 5,
            "lifetime" to 480,
            "api" to "${proctoringEduConfig.api.url}/webhook",
            "exp" to expiration.time / 1000
        )
        
        return Jwts.builder()
            .setHeaderParam("typ", "JWT")
            .setHeaderParam("alg", "HS256")
            .setIssuer("newdex-lms")
            .setIssuedAt(now)
            .setExpiration(expiration)
            .addClaims(payload)
            .signWith(SignatureAlgorithm.HS256, proctoringEduConfig.api.key.toByteArray())
            .compact()
    }
    
    fun generateProctorToken(proctorId: String, sessionId: String? = null): String {
        val now = Date()
        val expiration = Date(now.time + 24 * 3600 * 1000) // 24 часа
        
        val payload = mutableMapOf<String, Any>(
            "username" to proctorId,
            "role" to "proctor",
            "exp" to expiration.time / 1000
        )
        
        sessionId?.let {
            payload["identifier"] = it
        }
        
        return Jwts.builder()
            .setHeaderParam("typ", "JWT")
            .setHeaderParam("alg", "HS256")
            .setIssuer("newdex-lms")
            .setIssuedAt(now)
            .setExpiration(expiration)
            .addClaims(payload)
            .signWith(SignatureAlgorithm.HS256, proctoringEduConfig.api.key.toByteArray())
            .compact()
    }
}


OnlineProctoringResultService.kt
package com.newdex.services.grading.domain.proctoring.service

import com.newdex.services.contract.grading.internal.proctoring.OfflineProctoringStatus
import com.newdex.services.contract.grading.internal.proctoring.OfflineProctoringStatus
import com.newdex.services.grading.infrastructure.storage.proctoring.repo.OfflineProctoringAttemptRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import com.newdex.services.grading.domain.gradingPolicy.service.GradingPolicyService

@Service
class OnlineProctoringResultService(
    private val onlineProctoringAttemptRepository: OnlineProctoringAttemptRepository,
    private val gradingPolicyService: GradingPolicyService,
) {
    @Transactional
    fun saveResult(identifier: String, status: String, score: Number) {
        val attemptId = identifier.toLongOrNull()
            ?: throw IllegalArgumentException("Invalid identifier")
        val attempt = onlineProctoringAttemptRepository.findById(attemptId).orElseThrow()
        val newStatus = when (status.lowercase()) {
            "accepted" -> OfflineProctoringStatus.VERIFIED
            "rejected" -> OfflineProctoringStatus.REJECTED
            else -> OfflineProctoringStatus.WAITING_FOR_VERIFICATION
        }
        attempt.status = newStatus
        if (score.toInt() > 0) attempt.proctoringScore = score.toInt()
        onlineProctoringAttemptRepository.save(attempt)
	val trustScore = score.toInt()
	if (trustScore < 70) {
            gradingPolicyService.resetModuleGrade(moduleId, studentId)
        } else {
            gradingPolicyService.recalculateModuleGrade(moduleId, studentId)
        }
    }
}


ProctoringEduClient.kt
package com.newdex.services.grading.infrastructure.http

import com.newdex.services.contract.grading.internal.proctoring.StartProctoringEduSessionRequest
import com.newdex.services.contract.grading.internal.proctoring.ProctoringEduSessionResponse
import com.newdex.services.contract.grading.internal.proctoring.ProctoringEduReportResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

@Service
class ProctoringEduClient(
    @Value("\${proctoring.edu.api.url}") private val apiUrl: String,
    @Value("\${proctoring.edu.api.key}") private val apiKey: String,
) {
    private val restClient = RestClient.builder()
        .baseUrl(apiUrl)
        .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
        .defaultHeader("X-API-Key", apiKey)
        .build()

    fun createSession(request: StartProctoringEduSessionRequest): ProctoringEduSessionResponse {
        return restClient.post()
            .uri("/api/v1/sessions")
            .body(request)
            .retrieve()
            .body() ?: throw IllegalStateException("Empty response")
    }

    fun getReport(sessionId: String): ProctoringEduReportResponse { }
    fun getEmbedUrl(sessionId: String): String { }
    fun closeSession(sessionId: String) { }
}


OnlineProctoring.kt
package com.newdex.services.grading.domain.onlineproctoring.model

import com.newdex.services.common.misc.currentUTCTime
import com.newdex.services.grading.domain.gradingPolicy.model.ProctoredModuleEntity
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "online_proctoring")
class OnlineProctoringEntity(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
    var name: String,
    var courseId: Long,
    var createdAt: LocalDateTime = currentUTCTime(),
    var createdBy: String,
    var settingsJson: String? = null,
    var isActive: Boolean = true,
    @ManyToMany
    var proctoredModules: MutableList<ProctoredModuleEntity> = mutableListOf(),
    @OneToMany(mappedBy = "onlineProctoring")
    var attempts: MutableList<OnlineProctoringAttemptEntity> = mutableListOf()
)

@Entity
@Table(name = "online_proctoring_attempt")
class OnlineProctoringAttemptEntity(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
    @ManyToOne
    var onlineProctoring: OnlineProctoringEntity,
    var attemptNumber: Int,
    @Enumerated(EnumType.STRING)
    var status: OnlineProctoringStatus,
    var plannedToStartAt: LocalDateTime?,
    var durationInMinutes: Int?,
    var startedAt: LocalDateTime?,
    var endedAt: LocalDateTime?,
    var proctoringSessionId: String?,
    var embedUrl: String?,
    var score: Int = 0,
    var createdAt: LocalDateTime = currentUTCTime(),
    var updatedAt: LocalDateTime = currentUTCTime()
)

enum class OnlineProctoringStatus {
    DRAFT, PLANNED, READY, IN_PROGRESS, COMPLETED, VERIFIED, REJECTED
}



Приложение 2

proctoring.d.ts
export interface SupervisorConfig {
 url: string
}

export interface SupervisorInstance {
 init: (config: { token: string; provider?: string }) => Promise<void>
 start: () => Promise<void>
 stop: () => Promise<void>
 logout: () => Promise<void>
 on: (event: string, callback: () => void) => void
}

export interface SupervisorConstructor {
 new (config: SupervisorConfig): SupervisorInstance
}

declare global {
 interface Window {
   Supervisor: SupervisorConstructor
 }
}

export {}

proctored-course-content-page.tsx
import React, { useCallback, useEffect, useState } from 'react';
import {
  CourseStructureMenuGraded,
  useParamsByRoles,
  offlineProctoringServiceApi,
  AuthCache,
} from '@newdex/core';
import {
  FlexCenter,
  NduiLoader,
  useGetNumberQueryParam,
  NduiButton,
  Text,
} from '@newdex/design-system';
import { useNavigate } from 'react-router-dom';
import { useAtomValue } from 'jotai';
import toast from 'react-hot-toast';

import { useLmsRoutes } from '../../../utils/routes';
import { ProctoringOverlay } from './components/proctoring-overlay';
import { useProctoringSession } from './hooks/useProctoringSession';

interface ProctoredCourseContentPageProps {
  attemptId: number;
  moduleId: number;
  onProctoringComplete?: () => void;
}

export const ProctoredCourseContentPage: React.FC<ProctoredCourseContentPageProps> = ({
  attemptId,
  moduleId,
  onProctoringComplete,
}) => {
  const { programId } = useParamsByRoles();
  const courseId = useGetNumberQueryParam('courseId');
  const navigate = useNavigate();
  const { toModuleStructure, toChapterStructure } = useLmsRoutes();
  const userData = useAtomValue(AuthCache.userDataAtom);

  const { startSession, stopSession, isInitializing, isActive } = useProctoringSession();
  const [showProctoringUI, setShowProctoringUI] = useState(false);
  const [isBlocked, setIsBlocked] = useState(false);
  const [blockReason, setBlockReason] = useState<string>();

  const { data: attemptInfo } = offlineProctoringServiceApi.useGetOfflineProctoringAttemptQuery({
    attemptId,
    programId: programId!,
    courseId: courseId!,
  });

  const handleViolation = useCallback((violationType: string) => {
    console.warn('[Proctoring] Violation detected:', violationType);
  }, [attemptId, moduleId]);

  useEffect(() => {
    if (!courseId || !programId || !userData?.subId) return;

    const initProctoring = async () => {
      const success = await startSession({
        attemptId,
        moduleId,
        userId: userData.subId,
        onSessionStart: () => {
          console.log('[Proctoring] Session started');
          setShowProctoringUI(true);
          toast.success('Прокторинг запущен');
        },
        onSessionStop: () => {
          console.log('[Proctoring] Session stopped');
          setShowProctoringUI(false);
          onProctoringComplete?.();
        },
        onViolation: handleViolation,
      });

      if (!success) {
        toast.error('Не удалось запустить прокторинг');
        navigate(-1);
      }
    };

    initProctoring();

    return () => {
      stopSession();
    };
  }, [attemptId, moduleId, courseId, programId, userData?.subId, startSession, stopSession, handleViolation, navigate, onProctoringComplete]);

  useEffect(() => {
    if (!attemptInfo) return;

    if (attemptInfo.status === 'VERIFIED') {
      setShowProctoringUI(false);
      onProctoringComplete?.();
    } else if (attemptInfo.status === 'REJECTED') {
      setIsBlocked(true);
      setBlockReason(attemptInfo.rejectReason || 'Прокторинг отклонён');
    } else if (attemptInfo.status === 'WAITING_FOR_VERIFICATION') {
      toast.warning('Результаты прокторинга ожидают проверки');
    }
  }, [attemptInfo, onProctoringComplete]);

  const handleModuleClick = useCallback(
    (chapterId: number, targetModuleId: number) => {
      if (isActive && targetModuleId !== moduleId) {
        toast.error('Во время прокторинга нельзя переходить к другим модулям');
        return;
      }
      navigate(toModuleStructure(chapterId, targetModuleId));
    },
    [isActive, moduleId, navigate, toModuleStructure]
  );

  const handleChapterClick = useCallback(
    (chapterId: number) => {
      if (isActive) {
        toast.error('Во время прокторинга нельзя переходить к другим разделам');
        return;
      }
      navigate(toChapterStructure(chapterId));
    },
    [isActive, navigate, toChapterStructure]
  );

  if (!courseId) {
    return (
      <FlexCenter>
        <NduiLoader />
      </FlexCenter>
    );
  }

  if (isInitializing) {
    return (
      <FlexCenter>
        <div style={{ textAlign: 'center' }}>
          <NduiLoader />
          <Text level={2}>Запуск прокторинга...</Text>
        </div>
      </FlexCenter>
    );
  }

  if (isBlocked) {
    return (
      <FlexCenter>
        <div style={{ textAlign: 'center', maxWidth: '500px', padding: '20px' }}>
          <Text level={1} color="error">
            Доступ заблокирован
          </Text>
          <Text level={2}>{blockReason || 'Прокторинг не пройден'}</Text>
          <NduiButton onClick={() => navigate(-1)} style={{ marginTop: '20px' }}>
            Вернуться назад
          </NduiButton>
        </div>
      </FlexCenter>
    );
  }

  return (
    <>
      <div style={{ opacity: isBlocked ? 0.5 : 1, pointerEvents: isBlocked ? 'none' : 'auto' }}>
        <CourseStructureMenuGraded
          courseId={courseId}
          programId={programId}
          onChapterClick={handleChapterClick}
          onModuleClick={handleModuleClick}
          restrictedModuleId={isActive ? moduleId : undefined}
        />
      </div>

      {showProctoringUI && (
        <ProctoringOverlay
          attemptId={attemptId}
          moduleId={moduleId}
          onViolation={handleViolation}
          onSessionEnd={() => {
            setShowProctoringUI(false);
            onProctoringComplete?.();
          }}
        />
      )}
    </>
  );
};


observed-trial-editor-page.tsx

import { useCallback } from 'react'
import {
  AuthCache,
  CreateOfflineProctoringRequest,
  handlerError,
  offlineProctoringServiceApi,
  RhgCourseAutocomplete,
} from '@newdex/core'
import {
  FlexCenter,
  Header,
  NduiButton,
  NduiCenterLoader,
  RhfCheckbox,
  RhfInput,
  RhfInputDate,
} from '@newdex/design-system'
import { useAtomValue } from 'jotai'
import classNames from 'classnames'
import toast from 'react-hot-toast'
import { useNavigate, useParams } from 'react-router-dom'
import { Controller } from 'react-hook-form'

import { useOfflineProctoringAccess } from '../../../../hooks/observerd-trial-page/use-offline-proctoring-access'
import { routes } from '../../../../utils/routing'
import { ObservedControlPanel } from '../component/observed-control-panel/observed-control-panel'
import { ObservedTrialPermissionPanel } from '../component/observed-trial-permission-panel/observed-trial-permission-panel'
import { ObservedModulesModal } from '../modals/observed-modules-modal/observed-modules-modal'

import { useTrialEditorForm } from './use-trial-editor-form'

import './observed-trial-editor-page.scss'

const { toObservedTrialEditor } = routes

type ProctoringTypeValue = 'offline' | 'proctoredu'

export const ObservedTrialEditorPage = () => {
  const params = useParams()
  const navigate = useNavigate()
  const userData = useAtomValue(AuthCache.userDataAtom)

  const offlineProctoringId = Number(params['observedProctoredId'])

  const { proctoring, isProctoringLoading, proctoringError, canMutate } =
    useOfflineProctoringAccess({ offlineProctoringId })

  const isEditMode = params['observedProctoredId'] !== 'create'

  const { form, disableEditMainInfo } = useTrialEditorForm(proctoring)

  const { control, handleSubmit, watch } = form

  const [createOffline, { isLoading: isCreating }] =
    offlineProctoringServiceApi.useCreateOfflineProctoringMutation()
  const [updateOffline, { isLoading: isUpdating }] =
    offlineProctoringServiceApi.useUpdateOfflineProctoringMutation()

  const isLoading = isCreating || isUpdating
  
  const selectedProctoringType = watch('proctoringType') as ProctoringTypeValue

  const onCreate = useCallback(
    async (values: any) => {
      const {
        course,
        name,
        isLeavePageTrackingEnabled,
        proctoredModules,
        durationInMinutes,
        plannedToStartAt,
        proctoringType,
      } = values

      if (!course) {
        toast.error('Добавьте курс')
        return
      }

      if (!proctoredModules || proctoredModules.length === 0) {
        toast.error('Выберите хотя бы один модуль для прокторинга')
        return
      }

      if (proctoringType === 'offline') {
        const body: CreateOfflineProctoringRequest = {
          name,
          courseId: course.id,
          proctoredModuleIds: proctoredModules.map(({ module }: any) => module.id),
          attempt: {
            isLeavePageTrackingEnabled,
            durationInMinutes: durationInMinutes || null,
            plannedToStartAt: plannedToStartAt?.toISOString() ?? null,
            participants: [],
          },
        }

        createOffline(body)
          .unwrap()
          .then((proctoringResponse) => {
            toast.success('Офлайн испытание создано')
            navigate(toObservedTrialEditor(proctoringResponse.offlineProctoringId))
          })
          .catch(
            handlerError({
              INVALID_OPERATION: 'Ошибка при создании испытания',
              BODY_NOT_READABLE: 'Некорректные данные',
            })
          )
        return
      }


      if (proctoringType === 'proctoredu') {
        try {
          const requestBody = {
            name,
            courseId: course.id,
            proctoredModuleIds: proctoredModules.map(({ module }: any) => module.id),
            attempt: {
              plannedToStartAt: plannedToStartAt?.toISOString() ?? null,
              durationInMinutes: durationInMinutes || null,
              participants: [],
              isLeavePageTrackingEnabled,
            },
            settings: {
              enableFaceDetection: true,
              enableObjectDetection: true,
              enableTabSwitchDetection: true,
              screenshotIntervalSeconds: 30,
              enableLiveProctoring: true,
            },
          }

          const response = await fetch('/v2/proctoring-edu/create', {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
            },
            body: JSON.stringify(requestBody),
          })

          if (!response.ok) {
            const errorText = await response.text()
            throw new Error(errorText || 'Ошибка создания онлайн прокторинга')
          }

          const result = await response.json()
          toast.success('Прокторинг ProctorEDU создан')

          navigate(`/online-proctoring/${result.onlineProctoringId}`)
        } catch (error: any) {
          console.error('Failed to create online proctoring:', error)
          toast.error(error.message || 'Не удалось создать онлайн прокторинг')
        }
      }
    },
    [navigate, createOffline]
  )

  const onUpdate = useCallback(
    async (values: any) => {
      const {
        course,
        name,
        isLeavePageTrackingEnabled,
        proctoredModules,
        durationInMinutes,
        plannedToStartAt,
      } = values

      if (!course || !offlineProctoringId || !proctoring?.lastAttempt?.id) {
        toast.error('Добавьте курс')
        return
      }

      const participants = proctoring.lastAttempt.participants.map(
        (participant: any) => ({
          type: participant.resolveType,
          [`${participant.type}Id`]: participant.id,
        })
      )

      const updateProctoringPromise = updateOffline({
        offlineProctoringId,
        name,
        ...(disableEditMainInfo
          ? {}
          : {
              courseId: course.id,
              proctoredModuleIds: proctoredModules.map(
                (proctoredModule: any) => proctoredModule.id ?? 0
              ),
            }),
      }).unwrap()

      const updateAttemptPromise = offlineProctoringServiceApi
        .useUpdateOfflineProctoringAttemptMutation()[0]({
          isLeavePageTrackingEnabled,
          attemptId: proctoring.lastAttempt.id,
          durationInMinutes: durationInMinutes || null,
          plannedToStartAt: plannedToStartAt?.toISOString() ?? null,
          participants,
        })
        .unwrap()

      Promise.all([updateProctoringPromise, updateAttemptPromise])
        .then(() => {
          toast.success('Данные успешно изменены')
        })
        .catch(
          handlerError({
            INVALID_OPERATION: 'Во время сохранения произошла ошибка',
            BODY_NOT_READABLE: 'Произошла ошибка в переданных данных',
          })
        )
    },
    [offlineProctoringId, updateOffline, disableEditMainInfo, proctoring]
  )

  const courseId = watch('course')?.id

  if (isProctoringLoading) return <NduiCenterLoader />

  if (params['observedProctoredId'] && proctoringError) {
    return (
      <FlexCenter>
        <Header level={2}>
          Испытания с ID = {params['observedProctoredId']} не существует
        </Header>
      </FlexCenter>
    )
  }

  return (
    <div className="observed-trial-editor-page">
      <div
        className={classNames('observed-trial-editor-page__columns-layout', {
          'observed-trial-editor-page__columns-layout--two-columns': isEditMode,
        })}
      >
        <form
          noValidate
          className="observed-trial-editor-page__form"
          onSubmit={handleSubmit(isEditMode ? onUpdate : onCreate)}
        >
          {!isEditMode && (
            <div className="form-field">
              <label className="form-label">Тип прокторинга</label>
              <Controller
                name="proctoringType"
                control={control}
                render={({ field }) => (
                  <div className="proctoring-type-selector">
                    <label className="radio-label">
                      <input
                        type="radio"
                        {...field}
                        value="offline"
                        checked={field.value === 'offline'}
                        onChange={() => field.onChange('offline')}
                      />
                      <span>Офлайн прокторинг</span>
                      <small>Классический прокторинг с записью экрана и камеры</small>
                    </label>
                    <label className="radio-label">
                      <input
                        type="radio"
                        {...field}
                        value="proctoredu"
                        checked={field.value === 'proctoredu'}
                        onChange={() => field.onChange('proctoredu')}
                      />
                      <span>ProctorEDU</span>
                      <small>Онлайн прокторинг с AI-аналитикой и живым наблюдением</small>
                    </label>
                  </div>
                )}
              />
            </div>
          )}

          
          {isEditMode && proctoring?.proctoringType && (
            <div className="form-field">
              <label className="form-label">Тип прокторинга</label>
              <div className="proctoring-type-badge">
                {proctoring.proctoringType === 'PROCTORING_EDU' ? (
                  <span className="badge badge-primary">ProctorEDU (онлайн)</span>
                ) : (
                  <span className="badge badge-secondary">Офлайн прокторинг</span>
                )}
              </div>
            </div>
          )}

          <RhfInput
            name="name"
            control={control}
            label="Название"
            placeholder="Введите название"
            backgroundColor="white"
            required
          />

          <RhgCourseAutocomplete
            name="course"
            control={control}
            disabled={disableEditMainInfo}
            required
          />

          <ObservedModulesModal
            courseId={courseId}
            control={control}
            disabledButton={disableEditMainInfo}
          />

          <RhfCheckbox
            name="isLeavePageTrackingEnabled"
            control={control}
            label="Включить отслеживание покидания со страницы"
          />

          <RhfInput
            name="durationInMinutes"
            control={control}
            type="number"
            label="Длительность (минуты)"
            placeholder="Введите длительность"
            backgroundColor="white"
            min={0}
            max={1440}
            helperText={
              selectedProctoringType === 'proctoredu'
                ? 'Для ProctorEDU рекомендуется указывать длительность'
                : 'Оставьте пустым, если не требуется'
            }
          />

          <RhfInputDate
            name="plannedToStartAt"
            control={control}
            label="Дата старта"
            placeholder="Введите дату старта"
            backgroundColor="white"
            minDate={new Date()}
            minDateErrorMessage="Нельзя выставить дату в прошедшем времени"
            isTime
          />

          <NduiButton 
            type="submit" 
            isLoading={isLoading} 
            disabled={!canMutate}
            variant="primary"
            fullWidth
          >
            {isEditMode ? 'Сохранить изменения' : 'Создать испытание'}
          </NduiButton>
        </form>

        {isEditMode && (
          <div className="observed-trial-editor-page__control-panel">
            <ObservedControlPanel canMutate={canMutate} />
            <ObservedTrialPermissionPanel
              offlineProctoringId={offlineProctoringId}
            />
          </div>
        )}
      </div>

      <style>{`
        .form-field {
          margin-bottom: 20px;
        }
        
        .form-label {
          display: block;
          margin-bottom: 8px;
          font-weight: 500;
          color: #374151;
        }
        
        .proctoring-type-selector {
          display: flex;
          flex-direction: column;
          gap: 12px;
        }
        
        .radio-label {
          display: flex;
          align-items: flex-start;
          gap: 12px;
          padding: 12px;
          border: 1px solid #e5e7eb;
          border-radius: 8px;
          cursor: pointer;
          transition: all 0.2s;
        }
        
        .radio-label:hover {
          background-color: #f9fafb;
          border-color: #d1d5db;
        }
        
        .radio-label input[type="radio"] {
          margin-top: 2px;
          width: 18px;
          height: 18px;
          cursor: pointer;
        }
        
        .radio-label span {
          font-weight: 500;
          color: #111827;
        }
        
        .radio-label small {
          display: block;
          font-size: 12px;
          color: #6b7280;
          margin-top: 4px;
          font-weight: normal;
        }
        
        .proctoring-type-badge {
          padding: 8px 0;
        }
        
        .badge {
          display: inline-block;
          padding: 4px 12px;
          border-radius: 20px;
          font-size: 14px;
          font-weight: 500;
        }
        
        .badge-primary {
          background-color: #dbeafe;
          color: #1e40af;
        }
        
        .badge-secondary {
          background-color: #f3f4f6;
          color: #374151;
        }
      `}</style>
    </div>
  )
}
