package com.newdex.semantic.search.adapter.domain.service

import com.newdex.semantic.search.adapter.domain.dto.QueryRequest
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.buffer.DataBuffer
import org.springframework.core.io.buffer.DataBufferUtils
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.nio.charset.StandardCharsets

@Service
class QuestionService(
    webClientBuilder: WebClient.Builder
) {
    private val log = LoggerFactory.getLogger(QuestionService::class.java.name)

    private val webClient: WebClient = webClientBuilder.build()

    @Value("\${semantic.search.service.url}")
    private lateinit var pythonServiceUrl: String

    fun answerQuestion(request: QueryRequest): Mono<Any> {
        val validated = validateRequest(request)
        log.info("Запрос: " + validated.toString())
        return webClient.post()
            .uri("${pythonServiceUrl}/ask")
            .bodyValue(validated)
            .retrieve()
            .bodyToMono(Any::class.java)
            .doOnNext { response ->
                log.info("Ответ от python-service: {}", response)
            }
            .doOnError { error ->
                log.error("Ошибка при запросе в python-service", error)
            }
    }

    fun answerQuestionStream(request: QueryRequest): Flux<String> {
        val validated = validateRequest(request)

        log.info("Запрос потоковый: {}", validated)

        return webClient.post()
            .uri("${pythonServiceUrl}/ask/stream")
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.TEXT_PLAIN, MediaType.TEXT_EVENT_STREAM)
            .bodyValue(validated)
            .retrieve()
            .bodyToFlux(String::class.java)
            .doOnNext { chunk ->
                log.info("Ответ потоковый chunk: {}", chunk)
            }
            .doOnError { error ->
                log.error("Ошибка при потоковом запросе в python-service", error)
            }
            .doOnComplete {
                log.info("Потоковый ответ завершён")
            }
    }

    private fun validateRequest(request: QueryRequest): QueryRequest {
        require(request.course.isNotBlank()) { "Course is required" }
        require(request.question.isNotBlank()) { "Question is required" }

        require(request.k in 1..50) { "k must be between 1 and 50" }
        require(request.fuzzThreshold in 0..100) { "fuzzThreshold must be between 0 and 100" }
        require(request.maxChunks in 1..50) { "maxChunks must be between 1 and 50" }
        require(request.neighborChunks in 0..10) { "neighborChunks must be between 0 and 10" }

        return request
    }
}
