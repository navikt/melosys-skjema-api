package no.nav.melosys.skjema.controller

import com.ninjasquad.springmockk.MockkBean
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.mockk.clearMocks
import io.mockk.every
import no.nav.melosys.skjema.ApiTestBase
import no.nav.melosys.skjema.altinnTilgangerResponseMedDefaultVerdier
import no.nav.melosys.skjema.getToken
import no.nav.melosys.skjema.integrasjon.altinn.ArbeidsgiverAltinnTilgangerClient
import no.nav.melosys.skjema.integrasjon.altinn.dto.AltinnTilgang
import no.nav.melosys.skjema.types.felles.OrganisasjonDto
import no.nav.security.mock.oauth2.MockOAuth2Server
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody

/**
 * Integrasjonstest for AltinnController med MockOAuth2Server og WebTestClient.
 * Tester controller-laget med riktig autentisering og service-lag.
 */
class AltinnControllerIntegrationTest : ApiTestBase() {
    
    @Autowired
    private lateinit var webTestClient: WebTestClient
    
    @Autowired 
    private lateinit var mockOAuth2Server: MockOAuth2Server

    @MockkBean
    private lateinit var arbeidsgiverAltinnTilgangerClient: ArbeidsgiverAltinnTilgangerClient
    
    @Test
    fun `GET hentTilganger skal returnere underenhetene brukeren kan velge som arbeidsgiver`() {
        clearMocks(arbeidsgiverAltinnTilgangerClient)

        val juridiskEnhetOrgnr = "111111111"
        val orgnr1 = "123456789"
        val orgnr2 = "987654321"

        val altinnTilgangerResponse = altinnTilgangerResponseMedDefaultVerdier().copy(
            hierarki = listOf(
                AltinnTilgang(
                    orgnr = juridiskEnhetOrgnr,
                    navn = "Test Bedrift AS",
                    organisasjonsform = "AS",
                    underenheter = listOf(
                        AltinnTilgang(orgnr = orgnr1, navn = "Test Bedrift AS avd. Oslo", organisasjonsform = "BEDR"),
                        AltinnTilgang(orgnr = orgnr2, navn = "Test Bedrift AS avd. Bergen", organisasjonsform = "BEDR")
                    )
                )
            ),
            tilgangTilOrgNr = mapOf(
                "test-ressurs" to setOf(juridiskEnhetOrgnr, orgnr1, orgnr2)
            )
        )

        every { arbeidsgiverAltinnTilgangerClient.hentTilganger() } returns altinnTilgangerResponse
        
        val accessToken = mockOAuth2Server.getToken(
            claims = mapOf("pid" to "12345678901")
        )

        webTestClient.get()
            .uri("/api/hentTilganger")
            .header("Authorization", "Bearer $accessToken")
            .accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().isOk
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody<List<OrganisasjonDto>>()
            .consumeWith { response ->
                response.responseBody.shouldNotBeNull()
                response.responseBody!!.map { it.orgnr } shouldContainExactly listOf(orgnr1, orgnr2)
                response.responseBody!!.map { it.overordnetEnhet?.orgnr }.distinct() shouldContainExactly listOf(juridiskEnhetOrgnr)
            }
    }
    
    @Test
    fun `GET hentTilganger skal returnere tom liste når ingen tilganger`() {
        clearMocks(arbeidsgiverAltinnTilgangerClient)
        
        val response = altinnTilgangerResponseMedDefaultVerdier().copy(
            tilgangTilOrgNr = emptyMap(),
        )
        
        every { arbeidsgiverAltinnTilgangerClient.hentTilganger() } returns response
        
        val token = mockOAuth2Server.getToken(
            claims = mapOf("pid" to "12345678901")
        )

        webTestClient.get()
            .uri("/api/hentTilganger")
            .header("Authorization", "Bearer $token")
            .accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().isOk
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody<List<OrganisasjonDto>>()
            .consumeWith { response ->
                response.run {
                    response.responseBody.shouldNotBeNull()
                    response.responseBody!!.shouldHaveSize(0)
                }
            }
    }
    
    @Test
    fun `GET hentTilganger skal returnere 500 når kallet mot Altinn kaster`() {
        clearMocks(arbeidsgiverAltinnTilgangerClient)

        every { arbeidsgiverAltinnTilgangerClient.hentTilganger() } throws
            RuntimeException("Altinn er nede")

        val token = mockOAuth2Server.getToken(
            claims = mapOf("pid" to "12345678901")
        )

        webTestClient.get()
            .uri("/api/hentTilganger")
            .header("Authorization", "Bearer $token")
            .accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().is5xxServerError
    }
}
