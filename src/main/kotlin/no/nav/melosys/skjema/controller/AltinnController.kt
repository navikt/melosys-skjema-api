package no.nav.melosys.skjema.controller

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.melosys.skjema.service.AltinnService
import no.nav.melosys.skjema.types.felles.OrganisasjonDto
import no.nav.security.token.support.core.api.Protected
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

private val log = KotlinLogging.logger { }

@RestController
@RequestMapping("/api")
@Protected
class AltinnController(
    private val altinnService: AltinnService
) {

    @GetMapping("/hentTilganger")
    fun hentTilganger(): ResponseEntity<List<OrganisasjonDto>> {
        log.info { "Henter tilganger for innlogget bruker" }

        val tilganger = altinnService.hentTilgangerTilUnderenheter()

        return ResponseEntity.ok(tilganger)
    }
}