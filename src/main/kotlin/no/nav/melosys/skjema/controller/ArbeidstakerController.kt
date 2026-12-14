package no.nav.melosys.skjema.controller

import io.github.oshai.kotlinlogging.KotlinLogging
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.nav.melosys.skjema.controller.dto.VerifiserPersonRequest
import no.nav.melosys.skjema.controller.dto.VerifiserPersonResponse
import no.nav.melosys.skjema.integrasjon.aareg.AaregService
import no.nav.melosys.skjema.integrasjon.ereg.EregService
import no.nav.melosys.skjema.integrasjon.pdl.PdlService
import no.nav.melosys.skjema.service.RateLimitOperationType
import no.nav.melosys.skjema.service.RateLimiterService
import no.nav.melosys.skjema.service.exception.RateLimitExceededException
import no.nav.melosys.skjema.sikkerhet.context.SubjectHandler
import no.nav.melosys.skjema.types.felles.SimpleOrganisasjonDto
import no.nav.security.token.support.core.api.Protected
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

private val log = KotlinLogging.logger { }

@RestController
@RequestMapping("/api/arbeidstaker")
@Tag(name = "Arbeidstaker", description = "Endepunkter for arbeidstaker-verifisering")
@Protected
class ArbeidstakerController(
    private val pdlService: PdlService,
    private val rateLimiterService: RateLimiterService,
    private val aaregService: AaregService,
    private val eregService: EregService
) {

    @GetMapping("/arbeidsgivere-i-aareg")
    @Operation(
        summary = "Hent arbeidsgivere fra Aa-registeret",
        description = "Returnerer underenhetene (arbeidssteder) der innlogget bruker har et " +
                "ordinært, maritimt eller frilanserarbeidsforhold som er aktivt i dag eller starter i fremtiden, " +
                "med navn fra Enhetsregisteret."
    )
    @ApiResponse(responseCode = "200", description = "Arbeidsgivere, tom liste hvis brukeren ikke har aktive eller fremtidige arbeidsforhold")
    @ApiResponse(responseCode = "401", description = "Ikke autentisert")
    fun hentArbeidsgivereIAareg(): ResponseEntity<List<SimpleOrganisasjonDto>> {
        val fnr = SubjectHandler.getInstance().getUserID()
        val arbeidsgivere = aaregService.hentArbeidsstederForAktiveOgFremtidigeArbeidsforhold(fnr)
            .map { eregService.hentOrganisasjon(it) }
        return ResponseEntity.ok(arbeidsgivere)
    }

    @PostMapping("/verifiser-person")
    @Operation(
        summary = "Verifiser person uten fullmakt",
        description = "Verifiserer at en person med gitt fødselsnummer og etternavn eksisterer i PDL. " +
                "Brukes for arbeidstakere uten fullmakt. " +
                "Returnerer 400 hvis fødselsnummer og etternavn ikke matcher. " +
                "Inkluderer rate limiting (se RateLimitConfig for grenser)."
    )
    @ApiResponse(responseCode = "200", description = "Person verifisert - returnerer navn og fødselsdato")
    @ApiResponse(responseCode = "400", description = "Ugyldig input eller finner ikke person med oppgitt fødselsnummer og etternavn")
    @ApiResponse(responseCode = "401", description = "Ikke autentisert")
    @ApiResponse(responseCode = "429", description = "Rate limit overskredet")
    fun verifiserPerson(@Valid @RequestBody request: VerifiserPersonRequest): ResponseEntity<VerifiserPersonResponse> {
        val userId = SubjectHandler.getInstance().getUserID()
        if (rateLimiterService.isRateLimited(userId, RateLimitOperationType.PERSONVERIFISERING)) {
            throw RateLimitExceededException(RateLimitOperationType.PERSONVERIFISERING)
        }

        log.info { "Verifiserer person" }

        val (navn, fodselsdato) = pdlService.verifiserOgHentPerson(
            fodselsnummer = request.fodselsnummer,
            etternavn = request.etternavn
        )

        // TODO: Legg til auditlogs av personverifiseringen

        return ResponseEntity.ok(
            VerifiserPersonResponse(
                navn = navn,
                fodselsdato = fodselsdato
            )
        )
    }
}
