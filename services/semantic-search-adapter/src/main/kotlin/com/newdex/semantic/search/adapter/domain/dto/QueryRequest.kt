package com.newdex.semantic.search.adapter.domain.dto

import com.fasterxml.jackson.annotation.JsonProperty

data class QueryRequest(
    val course: String,
    val question: String,
    val k: Int = 5,

    @JsonProperty("fuzz_threshold")
    val fuzzThreshold: Int = 85,

    @JsonProperty("max_chunks")
    val maxChunks: Int = 8,

    @JsonProperty("neighbor_chunks")
    val neighborChunks: Int = 1
)