package com.pokerkotlin.server.config

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import java.time.Clock

/**
 * Wiring for the poker server's hardening: a [Clock] (so the sweeper and rate limiter are testable) and the two
 * servlet filters registered after Spring's ForwardedHeaderFilter, so the rate limiter sees the real client
 * address behind the gateway.
 */
@Configuration
class PokerServerConfig {

    @Bean
    fun clock(): Clock = Clock.systemUTC()

    @Bean
    fun rateLimitFilter(limits: RateLimitProperties, objectMapper: ObjectMapper, clock: Clock): RateLimitFilter =
        RateLimitFilter(limits, objectMapper, clock)

    @Bean
    fun rateLimitFilterRegistration(rateLimitFilter: RateLimitFilter): FilterRegistrationBean<RateLimitFilter> =
        FilterRegistrationBean(rateLimitFilter).apply { order = Ordered.HIGHEST_PRECEDENCE + 20 }

    @Bean
    fun securityHeadersFilterRegistration(): FilterRegistrationBean<SecurityHeadersFilter> =
        FilterRegistrationBean(SecurityHeadersFilter()).apply { order = Ordered.HIGHEST_PRECEDENCE + 21 }
}
