package no.nav.melosys.skjema.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.melosys.skjema.altinnTilgangMedDefaultVerdier
import no.nav.melosys.skjema.altinnTilgangerResponseMedDefaultVerdier
import no.nav.melosys.skjema.integrasjon.altinn.ArbeidsgiverAltinnTilgangerClient
import no.nav.melosys.skjema.integrasjon.altinn.dto.AltinnTilgang
import no.nav.melosys.skjema.integrasjon.altinn.dto.AltinnTilgangerResponse
import no.nav.melosys.skjema.types.felles.SimpleOrganisasjonDto

class AltinnServiceTest : FunSpec({
    
    val mockClient = mockk<ArbeidsgiverAltinnTilgangerClient>()
    val altinnRessurs = "test-fager"
    val service = AltinnService(mockClient, altinnRessurs)
    
    test("hentBrukersTilganger skal returnere organisasjoner med riktig ressurs") {
        val response = AltinnTilgangerResponse(
            isError = false,
            hierarki = listOf(
                AltinnTilgang(
                    orgnr = "123456789",
                    navn = "Test AS",
                    organisasjonsform = "AS",
                    altinn3Tilganger = setOf("test-fager", "annen-rolle")
                ),
                AltinnTilgang(
                    orgnr = "987654321",
                    navn = "Test2 AS", 
                    organisasjonsform = "AS",
                    altinn3Tilganger = setOf("annen-rolle")
                )
            ),
            tilgangTilOrgNr = mapOf(
                "test-fager" to setOf("123456789"),
                "annen-rolle" to setOf("123456789", "987654321")
            ),
            orgNrTilTilganger = emptyMap()
        )
        
        every { mockClient.hentTilganger(null) } returns response
        
        val result = service.hentBrukersTilganger()
        
        result shouldHaveSize 1
        result[0].orgnr shouldBe "123456789"
        result[0].navn shouldBe "Test AS"
        result[0].organisasjonsform shouldBe "AS"
        
        verify(exactly = 1) { mockClient.hentTilganger(null) }
    }
    
    test("hentBrukersTilganger skal kaste videre ved exception") {
        every {
            mockClient.hentTilganger(null) 
        } throws RuntimeException("Nettverksfeil")
        
        shouldThrow<RuntimeException> {
            service.hentBrukersTilganger()
        }
    }
    
    test("harBrukerTilgang skal returnere true når bruker har tilgang") {
        val orgnr = "123456789"
        val response = AltinnTilgangerResponse(
            isError = false,
            hierarki = listOf(
                AltinnTilgang(
                    orgnr = orgnr,
                    navn = "Test AS",
                    organisasjonsform = "AS"
                )
            ),
            tilgangTilOrgNr = mapOf(
                "test-fager" to setOf(orgnr)
            ),
            orgNrTilTilganger = emptyMap()
        )
        
        every { mockClient.hentTilganger(null) } returns response
        
        val result = service.harBrukerTilgang(orgnr)
        
        result shouldBe true
    }
    
    test("harBrukerTilgang skal returnere false når bruker ikke har tilgang") {
        val orgnr = "123456789"
        val response = AltinnTilgangerResponse(
            isError = false,
            hierarki = listOf(
                AltinnTilgang(
                    orgnr = "987654321",
                    navn = "Annen AS",
                    organisasjonsform = "AS"
                )
            ),
            tilgangTilOrgNr = mapOf(
                "test-fager" to setOf("987654321")
            ),
            orgNrTilTilganger = emptyMap()
        )
        
        every { mockClient.hentTilganger(null) } returns response
        
        val result = service.harBrukerTilgang(orgnr)
        
        result shouldBe false
    }
    
    test("harBrukerTilgang skal kaste videre ved exception") {
        val orgnr = "123456789"
        
        every { 
            mockClient.hentTilganger(null) 
        } throws RuntimeException("Tilgangsfeil")
        
        shouldThrow<RuntimeException> {
            service.harBrukerTilgang(orgnr)
        }
    }
    
    test("skal finne organisasjoner i hierarki med underenheter") {
        val response = AltinnTilgangerResponse(
            isError = false,
            hierarki = listOf(
                AltinnTilgang(
                    orgnr = "111111111",
                    navn = "Hovedorg",
                    organisasjonsform = "AS",
                    underenheter = listOf(
                        AltinnTilgang(
                            orgnr = "222222222",
                            navn = "Underenhet",
                            organisasjonsform = "BEDR"
                        )
                    )
                )
            ),
            tilgangTilOrgNr = mapOf(
                "test-fager" to setOf("222222222")
            ),
            orgNrTilTilganger = emptyMap()
        )
        
        every { mockClient.hentTilganger(null) } returns response
        
        val result = service.hentBrukersTilganger()
        
        result shouldHaveSize 1
        result[0].orgnr shouldBe "222222222"
        result[0].navn shouldBe "Underenhet"
        result[0].organisasjonsform shouldBe "BEDR"
        result[0].overordnetEnhet shouldBe SimpleOrganisasjonDto(orgnr = "111111111", navn = "Hovedorg")
    }

    context("hentTilgangerTilUnderenheter") {
        val departementOrgnr = "111111111"
        val direktoratOrgnr = "222222222"
        val direktoratAvdelingOrgnr = "333333333"
        val enkeltpersonforetakOrgnr = "444444444"
        val enkeltpersonforetakAktivitetOrgnr = "555555555"
        val underenhetUtenTilgangOrgnr = "666666666"

        val response = altinnTilgangerResponseMedDefaultVerdier().copy(
            hierarki = listOf(
                altinnTilgangMedDefaultVerdier().copy(
                    orgnr = departementOrgnr,
                    organisasjonsform = "STAT",
                    underenheter = listOf(
                        altinnTilgangMedDefaultVerdier().copy(
                            orgnr = direktoratOrgnr,
                            organisasjonsform = "ORGL",
                            underenheter = listOf(
                                altinnTilgangMedDefaultVerdier().copy(orgnr = direktoratAvdelingOrgnr, organisasjonsform = "BEDR")
                            )
                        )
                    )
                ),
                altinnTilgangMedDefaultVerdier().copy(
                    orgnr = enkeltpersonforetakOrgnr,
                    organisasjonsform = "ENK",
                    underenheter = listOf(
                        altinnTilgangMedDefaultVerdier().copy(orgnr = enkeltpersonforetakAktivitetOrgnr, organisasjonsform = "AAFY"),
                        altinnTilgangMedDefaultVerdier().copy(orgnr = underenhetUtenTilgangOrgnr, organisasjonsform = "BEDR")
                    )
                )
            ),
            tilgangTilOrgNr = mapOf(
                altinnRessurs to setOf(
                    departementOrgnr,
                    direktoratOrgnr,
                    direktoratAvdelingOrgnr,
                    enkeltpersonforetakOrgnr,
                    enkeltpersonforetakAktivitetOrgnr
                )
            )
        )

        test("skal bare returnere underenheter brukeren har tilgang til, med enheten rett over") {
            every { mockClient.hentTilganger(null) } returns response

            service.hentTilgangerTilUnderenheter().map { it.orgnr to it.overordnetEnhet?.orgnr } shouldBe listOf(
                direktoratAvdelingOrgnr to direktoratOrgnr,
                enkeltpersonforetakAktivitetOrgnr to enkeltpersonforetakOrgnr
            )
        }

        test("hentBrukersTilganger skal fortsatt returnere alle nivåer") {
            every { mockClient.hentTilganger(null) } returns response

            service.hentBrukersTilganger().map { it.orgnr } shouldBe listOf(
                departementOrgnr,
                direktoratOrgnr,
                direktoratAvdelingOrgnr,
                enkeltpersonforetakOrgnr,
                enkeltpersonforetakAktivitetOrgnr
            )
        }
    }
})