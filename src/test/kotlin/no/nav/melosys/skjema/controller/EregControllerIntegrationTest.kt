package no.nav.melosys.skjema.controller

import com.ninjasquad.springmockk.MockkBean
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import java.util.stream.Stream
import no.nav.melosys.skjema.ApiTestBase
import no.nav.melosys.skjema.getToken
import no.nav.melosys.skjema.inngaarIJuridiskEnhetMedDefaultVerdier
import no.nav.melosys.skjema.integrasjon.ereg.EregService
import no.nav.melosys.skjema.integrasjon.ereg.dto.toSimpleOrganisasjonDto
import no.nav.melosys.skjema.juridiskEnhetMedDefaultVerdier
import no.nav.melosys.skjema.korrektSyntetiskOrgnr
import no.nav.melosys.skjema.service.RateLimitOperationType
import no.nav.melosys.skjema.service.RateLimiterService
import no.nav.melosys.skjema.simpleOrganisasjonDtoMedDefaultVerdier
import no.nav.melosys.skjema.types.felles.OrganisasjonMedJuridiskEnhetDto
import no.nav.melosys.skjema.types.felles.SimpleOrganisasjonDto
import no.nav.melosys.skjema.virksomhetMedDefaultVerdier
import no.nav.security.mock.oauth2.MockOAuth2Server
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody

/**
 * Integrasjonstest for EregController med MockOAuth2Server og WebTestClient.
 * Tester controller-laget med riktig autentisering og service-lag.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EregControllerIntegrationTest : ApiTestBase() {

    @Autowired
    private lateinit var webTestClient: WebTestClient

    @Autowired
    private lateinit var mockOAuth2Server: MockOAuth2Server

    @MockkBean
    private lateinit var eregService: EregService

    @MockkBean
    private lateinit var rateLimiterService: RateLimiterService

    @Test
    fun `GET organisasjon skal returnere organisasjon med juridisk enhet`() {
        clearMocks(eregService, rateLimiterService)

        val juridiskEnhet = juridiskEnhetMedDefaultVerdier()
        val virksomhet = virksomhetMedDefaultVerdier().copy(
            inngaarIJuridiskEnheter = listOf(
                inngaarIJuridiskEnhetMedDefaultVerdier().copy(
                    organisasjonsnummer = juridiskEnhet.organisasjonsnummer
                )
            )
        )

        val expected = OrganisasjonMedJuridiskEnhetDto(
            organisasjon = virksomhet.toSimpleOrganisasjonDto(),
            juridiskEnhet = juridiskEnhet.toSimpleOrganisasjonDto(),
            erUnderenhet = true,
            erStatligArbeidsgiver = false,
            erNorskregistrertUtenlandskForetak = false,
            antallAnsatte = 50
        )

        every { rateLimiterService.isRateLimited(any(), any()) } returns false
        every { eregService.hentOrganisasjonMedJuridiskEnhet(virksomhet.organisasjonsnummer) } returns expected

        val accessToken = mockOAuth2Server.getToken(
            claims = mapOf("pid" to "12345678901")
        )

        webTestClient.get()
            .uri("/api/ereg/organisasjon-med-juridisk-enhet/${virksomhet.organisasjonsnummer}")
            .header("Authorization", "Bearer $accessToken")
            .accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().isOk
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody<OrganisasjonMedJuridiskEnhetDto>()
            .consumeWith { response ->
                response.responseBody shouldBe expected
            }
    }

    @Test
    fun `GET organisasjon uten hierarki skal returnere organisasjon`() {
        clearMocks(eregService, rateLimiterService)

        val virksomhet = virksomhetMedDefaultVerdier()

        every { rateLimiterService.isRateLimited(any(), any()) } returns false
        every { eregService.hentOrganisasjon(virksomhet.organisasjonsnummer) } returns virksomhet.toSimpleOrganisasjonDto()

        val accessToken = mockOAuth2Server.getToken(
            claims = mapOf("pid" to "12345678901")
        )

        webTestClient.get()
            .uri("/api/ereg/organisasjon/${virksomhet.organisasjonsnummer}")
            .header("Authorization", "Bearer $accessToken")
            .accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().isOk
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody<SimpleOrganisasjonDto>()
            .consumeWith { response ->
                response.responseBody shouldBe virksomhet.toSimpleOrganisasjonDto()
            }
    }

    @Test
    fun `GET underenheter skal returnere underenhetene til organisasjonen`() {
        clearMocks(eregService, rateLimiterService)

        val hovedenhetOrgnr = korrektSyntetiskOrgnr
        val underenheter = listOf(
            simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "222222222", navn = "Bergen"),
            simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "333333333", navn = "Tromsø")
        )

        every { rateLimiterService.isRateLimited(any(), any()) } returns false
        every { eregService.hentUnderenheter(hovedenhetOrgnr) } returns underenheter

        val accessToken = mockOAuth2Server.getToken(
            claims = mapOf("pid" to "12345678901")
        )

        webTestClient.get()
            .uri("/api/ereg/organisasjon/$hovedenhetOrgnr/underenheter")
            .header("Authorization", "Bearer $accessToken")
            .accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().isOk
            .expectBody<List<SimpleOrganisasjonDto>>()
            .consumeWith { response ->
                response.responseBody shouldBe underenheter
            }
    }

    @ParameterizedTest
    @MethodSource("rateLimitEndpoints")
    fun `GET organisasjon skal returnere 429 når rate limit er overskredet`(uri: String) {
        clearMocks(eregService, rateLimiterService)

        val pid = "12345678901"

        every { rateLimiterService.isRateLimited(pid, RateLimitOperationType.ORGANISASJONSSOK) } returns true

        val accessToken = mockOAuth2Server.getToken(
            claims = mapOf("pid" to pid)
        )

        webTestClient.get()
            .uri(uri)
            .header("Authorization", "Bearer $accessToken")
            .accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().isEqualTo(429)
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
    }

    fun rateLimitEndpoints(): Stream<String> = Stream.of(
        "/api/ereg/organisasjon-med-juridisk-enhet/889640782",
        "/api/ereg/organisasjon/889640782",
        "/api/ereg/organisasjon/889640782/underenheter"
    )
}
