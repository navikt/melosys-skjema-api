package no.nav.melosys.skjema.integrasjon.aareg

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.melosys.skjema.integrasjon.aareg.dto.Arbeidsforhold
import org.springframework.retry.annotation.Backoff
import org.springframework.retry.annotation.Retryable
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

private val log = KotlinLogging.logger { }

const val ARBEIDSFORHOLDTYPE_ORDINAERT = "ordinaertArbeidsforhold"
const val ARBEIDSFORHOLDTYPE_MARITIMT = "maritimtArbeidsforhold"
const val ARBEIDSFORHOLDTYPE_FRILANSER = "frilanserOppdragstakerHonorarPersonerMm"

/**
 * Arbeidsforholdtypene som regnes som at arbeidstakeren jobber for arbeidsgiveren. Forenklet oppgjørsordning
 * er ikke med, fordi opplysningspliktig der er en privatperson.
 */
val ANSATTE_ARBEIDSFORHOLDTYPER = listOf(
    ARBEIDSFORHOLDTYPE_ORDINAERT,
    ARBEIDSFORHOLDTYPE_MARITIMT,
    ARBEIDSFORHOLDTYPE_FRILANSER
)

/**
 * Klient mot AAREG v2 (`/api/v2/arbeidstaker/arbeidsforhold`). Henter ordinære, maritime og frilanser-
 * arbeidsforhold, også avsluttede, siden søknadsperioden kan ligge tilbake i tid (AAREG gir bare aktive og fremtidige
 * som standard).
 */
@Component
class AaregClient(
    private val aaregRestClient: RestClient
) {

    @Retryable(
        retryFor = [HttpServerErrorException::class, ResourceAccessException::class],
        maxAttempts = 3,
        backoff = Backoff(delay = 1000L, multiplier = 2.0, random = true)
    )
    fun hentArbeidsforhold(fnr: String): List<Arbeidsforhold> {
        log.info { "Henter ordinære, maritime og frilanserarbeidsforhold fra AAREG" }

        return aaregRestClient.get()
            .uri { uriBuilder ->
                uriBuilder
                    .path("/api/v2/arbeidstaker/arbeidsforhold")
                    .queryParam("arbeidsforholdtype", ANSATTE_ARBEIDSFORHOLDTYPER.joinToString(","))
                    .queryParam("arbeidsforholdstatus", "AKTIV,AVSLUTTET,FREMTIDIG")
                    .build()
            }
            .header("Nav-Personident", fnr)
            .retrieve()
            .body<List<Arbeidsforhold>>()
            ?: error("Fikk null response fra AAREG")
    }
}
