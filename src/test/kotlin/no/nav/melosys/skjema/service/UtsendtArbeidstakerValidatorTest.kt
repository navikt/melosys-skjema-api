package no.nav.melosys.skjema.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.nav.melosys.skjema.exception.AccessDeniedException
import no.nav.melosys.skjema.integrasjon.ereg.EregService
import no.nav.melosys.skjema.integrasjon.pdl.PdlService
import no.nav.melosys.skjema.integrasjon.pdl.exception.PersonVerifiseringException
import no.nav.melosys.skjema.integrasjon.repr.ReprService
import no.nav.melosys.skjema.repository.SkjemaRepository
import no.nav.melosys.skjema.opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier
import no.nav.melosys.skjema.personDtoMedDefaultVerdier
import no.nav.melosys.skjema.simpleOrganisasjonDtoMedDefaultVerdier
import no.nav.melosys.skjema.skjemaMedDefaultVerdier
import no.nav.melosys.skjema.types.common.SkjemaStatus
import no.nav.melosys.skjema.types.utsendtarbeidstaker.Representasjonstype
import no.nav.melosys.skjema.types.utsendtarbeidstaker.Skjemadel
import no.nav.melosys.skjema.utsendtArbeidstakerMetadataMedDefaultVerdier
import java.util.Optional
import java.util.UUID

class UtsendtArbeidstakerValidatorTest : FunSpec({

    val mockAltinnService = mockk<AltinnService>()
    val mockReprService = mockk<ReprService>()
    val mockPdlService = mockk<PdlService>()
    val mockEregService = mockk<EregService>()
    val mockSkjemaRepository = mockk<SkjemaRepository>()

    val validator = UtsendtArbeidstakerRepresentasjonValidator(
        mockAltinnService,
        mockReprService,
        mockPdlService,
        mockEregService,
        mockSkjemaRepository
    )

    beforeTest {
        clearMocks(mockAltinnService, mockReprService, mockPdlService, mockEregService, mockSkjemaRepository)
        every { mockEregService.erUnderenhet(any()) } returns true
    }

    val testArbeidsgiver = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "123456789")
    val testArbeidstaker = personDtoMedDefaultVerdier(fnr = "12345678910", etternavn = null)
    val testArbeidstakerMedEtternavn = personDtoMedDefaultVerdier(fnr = "12345678910", etternavn = "Testesen")
    val testRadgiverfirma = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "987654321", navn = "Rådgiver AS")

    context("DEG_SELV validering") {
        test("skal godkjenne gyldig DEG_SELV request og returnere navn fra PDL") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockPdlService.hentNavn(testArbeidstaker.fnr) } returns "Ola Nordmann"

            val navn = validator.validerOpprettelse(request, testArbeidstaker.fnr)

            navn shouldBe "Ola Nordmann"
            verify { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) }
        }

        test("skal feile når arbeidsgiver ikke finnes i EREG") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns false

            val exception = shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }

            exception.message shouldContain "finnes ikke"
        }
    }

    context("ARBEIDSGIVER validering (uten fullmakt)") {
        test("skal godkjenne gyldig ARBEIDSGIVER request med PDL-validering") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstakerMedEtternavn
            )

            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockPdlService.verifiserOgHentPerson(testArbeidstakerMedEtternavn.fnr, testArbeidstakerMedEtternavn.etternavn!!) } returns Pair(
                "Test Testesen",
                java.time.LocalDate.of(1990, 1, 1)
            )

            validator.validerOpprettelse(request, testArbeidstaker.fnr)

            verify { mockPdlService.verifiserOgHentPerson(testArbeidstakerMedEtternavn.fnr, testArbeidstakerMedEtternavn.etternavn!!) }
        }

        test("skal feile når bruker ikke har Altinn-tilgang") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns false

            val exception = shouldThrow<AccessDeniedException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }

            exception.message shouldContain "ikke Altinn-tilgang"
        }

        test("skal feile når arbeidstaker ikke finnes i PDL") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstakerMedEtternavn
            )

            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every {
                mockPdlService.verifiserOgHentPerson(testArbeidstakerMedEtternavn.fnr, testArbeidstakerMedEtternavn.etternavn!!)
            } throws PersonVerifiseringException("Fødselsnummer og etternavn matcher ikke")

            shouldThrow<PersonVerifiseringException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }
        }
    }

    context("ARBEIDSGIVER_MED_FULLMAKT validering") {
        test("skal godkjenne gyldig ARBEIDSGIVER_MED_FULLMAKT request og returnere navn fra PDL") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) } returns true
            every { mockPdlService.hentNavn(testArbeidstaker.fnr) } returns "Ola Nordmann"

            val navn = validator.validerOpprettelse(request, testArbeidstaker.fnr)

            navn shouldBe "Ola Nordmann"
            verify { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) }
            verify { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) }
        }

        test("skal propagere PDL-feil i fullmakt-flow") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) } returns true
            every { mockPdlService.hentNavn(testArbeidstaker.fnr) } throws IllegalArgumentException("Person ikke funnet")

            shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }
        }

        test("skal feile når fullmakt mangler") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) } returns false

            val exception = shouldThrow<AccessDeniedException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }

            exception.message shouldContain "ikke fullmakt"
        }
    }

    context("RADGIVER validering (uten fullmakt)") {
        test("skal godkjenne gyldig RADGIVER request med PDL-validering") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.RADGIVER,
                radgiverfirma = testRadgiverfirma,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstakerMedEtternavn
            )

            every { mockEregService.organisasjonsnummerEksisterer(testRadgiverfirma.orgnr) } returns true
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockPdlService.verifiserOgHentPerson(testArbeidstakerMedEtternavn.fnr, testArbeidstakerMedEtternavn.etternavn!!) } returns Pair(
                "Test Testesen",
                java.time.LocalDate.of(1990, 1, 1)
            )

            validator.validerOpprettelse(request, testArbeidstaker.fnr)

            verify { mockEregService.organisasjonsnummerEksisterer(testRadgiverfirma.orgnr) }
            verify { mockPdlService.verifiserOgHentPerson(testArbeidstakerMedEtternavn.fnr, testArbeidstakerMedEtternavn.etternavn!!) }
        }

        test("skal feile når rådgiverfirma mangler") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.RADGIVER,
                radgiverfirma = null,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            val exception = shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }

            exception.message shouldContain "Rådgiverfirma må oppgis"
        }

        test("skal feile når rådgiverfirma ikke finnes i EREG") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.RADGIVER,
                radgiverfirma = testRadgiverfirma,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockEregService.organisasjonsnummerEksisterer(testRadgiverfirma.orgnr) } returns false

            val exception = shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }

            exception.message shouldContain "Rådgiverfirma"
            exception.message shouldContain "finnes ikke"
        }
    }

    context("RADGIVER_MED_FULLMAKT validering") {
        test("skal godkjenne gyldig RADGIVER_MED_FULLMAKT request") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.RADGIVER_MED_FULLMAKT,
                radgiverfirma = testRadgiverfirma,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockEregService.organisasjonsnummerEksisterer(testRadgiverfirma.orgnr) } returns true
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) } returns true
            every { mockPdlService.hentNavn(testArbeidstaker.fnr) } returns "Ola Nordmann"

            validator.validerOpprettelse(request, testArbeidstaker.fnr)

            verify { mockEregService.organisasjonsnummerEksisterer(testRadgiverfirma.orgnr) }
            verify { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) }
        }

        test("skal feile når fullmakt mangler") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.RADGIVER_MED_FULLMAKT,
                radgiverfirma = testRadgiverfirma,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockEregService.organisasjonsnummerEksisterer(testRadgiverfirma.orgnr) } returns true
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) } returns false

            val exception = shouldThrow<AccessDeniedException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }

            exception.message shouldContain "ikke fullmakt"
        }
    }

    context("ANNEN_PERSON validering") {
        test("skal godkjenne gyldig ANNEN_PERSON request") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ANNEN_PERSON,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) } returns true
            every { mockEregService.organisasjonsnummerEksisterer(testArbeidsgiver.orgnr) } returns true
            every { mockPdlService.hentNavn(testArbeidstaker.fnr) } returns "Ola Nordmann"

            validator.validerOpprettelse(request, testArbeidstaker.fnr)

            verify { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) }
        }

        test("skal feile når bruker ikke har fullmakt") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ANNEN_PERSON,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockReprService.harSkriverettigheterForMedlemskap(testArbeidstaker.fnr) } returns false

            val exception = shouldThrow<AccessDeniedException> {
                validator.validerOpprettelse(request, testArbeidstaker.fnr)
            }

            exception.message shouldContain "ikke fullmakt"
        }
    }

    context("Arbeidsgiver må være en underenhet") {
        val juridiskEnhet = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "123456789", navn = "Juridisk Enhet AS")
        val kildeId = UUID.randomUUID()

        fun arbeidsgiversDel(
            fnr: String = testArbeidstaker.fnr,
            orgnr: String = juridiskEnhet.orgnr,
            status: SkjemaStatus = SkjemaStatus.SENDT,
            skjemadel: Skjemadel = Skjemadel.ARBEIDSGIVERS_DEL
        ) = skjemaMedDefaultVerdier(
            id = kildeId,
            fnr = fnr,
            orgnr = orgnr,
            status = status,
            metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = skjemadel
            )
        )

        fun degSelvRequest(prefyllFraSkjemaId: UUID? = null) = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
            representasjonstype = Representasjonstype.DEG_SELV,
            arbeidsgiver = juridiskEnhet,
            arbeidstaker = testArbeidstaker
        ).copy(prefyllFraSkjemaId = prefyllFraSkjemaId)

        beforeTest {
            every { mockEregService.organisasjonsnummerEksisterer(juridiskEnhet.orgnr) } returns true
            every { mockEregService.erUnderenhet(juridiskEnhet.orgnr) } returns false
            every { mockPdlService.hentNavn(testArbeidstaker.fnr) } returns "Ola Nordmann"
        }

        test("skal feile når arbeidstaker velger en juridisk enhet") {
            val exception = shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(degSelvRequest(), testArbeidstaker.fnr)
            }

            exception.message shouldContain "må være en underenhet"
        }

        test("skal feile når arbeidsgiver velger en juridisk enhet") {
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                arbeidsgiver = juridiskEnhet,
                arbeidstaker = testArbeidstakerMedEtternavn
            )
            every { mockAltinnService.harBrukerTilgang(juridiskEnhet.orgnr) } returns true

            val exception = shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(request, "98765432100")
            }

            exception.message shouldContain "må være en underenhet"
        }

        test("skal godkjenne juridisk enhet når arbeidstaker fyller ut fra sin egen innsendte arbeidsgiver-del på samme enhet") {
            every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(arbeidsgiversDel())

            validator.validerOpprettelse(degSelvRequest(prefyllFraSkjemaId = kildeId), testArbeidstaker.fnr) shouldBe "Ola Nordmann"
        }

        test("skal feile når arbeidsgiver-delen gjelder en annen arbeidstaker") {
            every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(arbeidsgiversDel(fnr = "10987654321"))

            shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(degSelvRequest(prefyllFraSkjemaId = kildeId), testArbeidstaker.fnr)
            }.message shouldContain "må være en underenhet"
        }

        test("skal feile når arbeidsgiver-delen gjelder en annen organisasjon") {
            every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(arbeidsgiversDel(orgnr = "999999999"))

            shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(degSelvRequest(prefyllFraSkjemaId = kildeId), testArbeidstaker.fnr)
            }.message shouldContain "må være en underenhet"
        }

        test("skal feile når arbeidsgiver-delen ikke er sendt inn") {
            every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(arbeidsgiversDel(status = SkjemaStatus.UTKAST))

            shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(degSelvRequest(prefyllFraSkjemaId = kildeId), testArbeidstaker.fnr)
            }.message shouldContain "må være en underenhet"
        }

        test("skal feile når kilden er en arbeidstakers del") {
            every { mockSkjemaRepository.findById(kildeId) } returns
                Optional.of(arbeidsgiversDel(skjemadel = Skjemadel.ARBEIDSTAKERS_DEL))

            shouldThrow<IllegalArgumentException> {
                validator.validerOpprettelse(degSelvRequest(prefyllFraSkjemaId = kildeId), testArbeidstaker.fnr)
            }.message shouldContain "må være en underenhet"
        }
    }
})
