package com.newdex.semantic.search.adapter.api

import com.newdex.semantic.search.adapter.domain.dto.QueryRequest
import com.newdex.semantic.search.adapter.domain.service.QuestionService
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.web.bind.annotation.*
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@RestController
@RequestMapping("/v1/semantic-search-service/questions")
class QuestionController(
    private val questionService: QuestionService
) {
    private val log = LoggerFactory.getLogger(QuestionController::class.java.name)
    @PostMapping
    fun askQuestion(@RequestBody request: QueryRequest): Mono<Any> {
        log.info("получен запрос " + request.toString())
        return questionService.answerQuestion(request)
    }

    @PostMapping("/stream", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun askQuestionStream(
        @RequestBody request: QueryRequest
    ): Flux<ServerSentEvent<String>> {
        return questionService.answerQuestionStream(request)
            .map { chunk ->
                ServerSentEvent.builder<String>()
                    .data(chunk)
                    .build()
            }
    }
}
