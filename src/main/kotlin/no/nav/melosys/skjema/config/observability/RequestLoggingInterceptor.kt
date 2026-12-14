package no.nav.melosys.skjema.config.observability

import io.github.oshai.kotlinlogging.KotlinLogging
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor
import org.springframework.web.servlet.HandlerMapping

private val log = KotlinLogging.logger {}

/**
 * Logger request method/URL-mønster og response status for innkommende requests.
 * Bruker route-mønsteret fremfor rå URI slik at path-parametre med potensiell brukerinput
 * (f.eks. orgnr/fnr) ikke havner i loggene.
 */
@Component
class RequestLoggingInterceptor : HandlerInterceptor {

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        log.info { "Incoming request: ${request.method} ${loggbarPath(request)}" }
        return true
    }

    override fun afterCompletion(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any,
        ex: Exception?
    ) {
        log.info { "Response: ${request.method} ${loggbarPath(request)} - ${response.status}" }
    }

    private fun loggbarPath(request: HttpServletRequest): String =
        request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) as? String ?: "<ukjent-rute>"
}
