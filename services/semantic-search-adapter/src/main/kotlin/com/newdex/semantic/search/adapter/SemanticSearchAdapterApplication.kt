package com.newdex.semantic.search.adapter

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableAsync

@EnableAsync
@SpringBootApplication
class SemanticSearchAdapterApplication

fun main(args: Array<String>) {
	runApplication<SemanticSearchAdapterApplication>(*args)
}