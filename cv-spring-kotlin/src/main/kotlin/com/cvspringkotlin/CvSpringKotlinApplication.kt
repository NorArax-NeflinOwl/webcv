package com.cvspringkotlin

import com.pokerkotlin.server.config.PokerProperties
import com.pokerkotlin.server.config.RateLimitProperties
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication(scanBasePackages = ["com.cvspringkotlin", "com.pokerkotlin"])
@EnableScheduling
@EnableConfigurationProperties(PokerProperties::class, RateLimitProperties::class)
class CvSpringKotlinApplication

fun main(args: Array<String>) {
    runApplication<CvSpringKotlinApplication>(*args)
}
