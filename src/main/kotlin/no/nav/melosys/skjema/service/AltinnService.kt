package no.nav.melosys.skjema.service

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.melosys.skjema.integrasjon.altinn.ArbeidsgiverAltinnTilgangerClient
import no.nav.melosys.skjema.integrasjon.altinn.dto.AltinnTilgang
import no.nav.melosys.skjema.integrasjon.altinn.dto.AltinnTilgangerResponse
import no.nav.melosys.skjema.types.felles.OrganisasjonDto
import no.nav.melosys.skjema.types.felles.SimpleOrganisasjonDto
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

private val log = KotlinLogging.logger { }

/** Organisasjonsformene til underenheter i Enhetsregisteret: bedrift og annen aktivitet fra foretak. */
private val UNDERENHET_ORGANISASJONSFORMER = setOf("BEDR", "AAFY")

@Service
class AltinnService(
    private val arbeidsgiverAltinnTilgangerClient: ArbeidsgiverAltinnTilgangerClient,
    @param:Value("\${altinn.ressurs}") private val altinnRessurs: String
) {

    /**
     * Henter alle organisasjoner brukeren har tilgang til i Altinn, på alle nivåer i hierarkiet.
     */
    fun hentBrukersTilganger(): List<OrganisasjonDto> {
        log.info { "Henter brukers tilganger fra Altinn" }

        return try {
            finnOrganisasjonerMedRessurs(arbeidsgiverAltinnTilgangerClient.hentTilganger(), altinnRessurs)
        } catch (e: Exception) {
            throw RuntimeException("Kunne ikke hente tilganger fra Altinn", e)
        }
    }

    /**
     * Henter underenhetene brukeren har tilgang til i Altinn. Det er bare underenheter som kan
     * velges som arbeidsgiver, fordi arbeidstakeren er ansatt i underenheten.
     */
    fun hentTilgangerTilUnderenheter(): List<OrganisasjonDto> =
        hentBrukersTilganger().filter { it.organisasjonsform in UNDERENHET_ORGANISASJONSFORMER }

    fun harBrukerTilgang(orgnr: String): Boolean {
        log.info { "Sjekker om bruker har tilgang til organisasjon: $orgnr" }

        val tilganger = finnOrganisasjonerMedRessurs(arbeidsgiverAltinnTilgangerClient.hentTilganger(), altinnRessurs)
        return tilganger.any { it.orgnr == orgnr }
    }

    private fun finnOrganisasjonerMedRessurs(
        response: AltinnTilgangerResponse,
        ressurs: String
    ): List<OrganisasjonDto> {
        val orgnrMedRessurs = response.tilgangTilOrgNr[ressurs].orEmpty()

        return response.hierarki
            .flatMap { it.medOverordnetEnhet(overordnetEnhet = null) }
            .filter { (organisasjon, _) -> organisasjon.orgnr in orgnrMedRessurs }
            .distinctBy { (organisasjon, _) -> organisasjon.orgnr }
            .map { (organisasjon, overordnetEnhet) ->
                OrganisasjonDto(
                    orgnr = organisasjon.orgnr,
                    navn = organisasjon.navn,
                    organisasjonsform = organisasjon.organisasjonsform,
                    overordnetEnhet = overordnetEnhet?.let { SimpleOrganisasjonDto(orgnr = it.orgnr, navn = it.navn) }
                )
            }
    }

    private fun AltinnTilgang.medOverordnetEnhet(overordnetEnhet: AltinnTilgang?): List<Pair<AltinnTilgang, AltinnTilgang?>> =
        listOf(this to overordnetEnhet) + underenheter.flatMap { it.medOverordnetEnhet(overordnetEnhet = this) }
}
