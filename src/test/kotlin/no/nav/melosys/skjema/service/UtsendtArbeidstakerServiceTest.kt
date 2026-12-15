package no.nav.melosys.skjema.service

import io.getunleash.FakeUnleash
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.clearMocks
import io.mockk.just
import io.mockk.mockk
import io.mockk.Runs
import io.mockk.slot
import io.mockk.verify
import java.util.Optional
import java.util.UUID
import no.nav.melosys.skjema.etAnnetKorrektSyntetiskFnr
import no.nav.melosys.skjema.entity.Skjema
import no.nav.melosys.skjema.extensions.utsendtArbeidstakerMetadataOrThrow
import no.nav.melosys.skjema.exception.AccessDeniedException
import no.nav.melosys.skjema.exception.SkjemaErIkkeRedigerbartException
import no.nav.melosys.skjema.exception.UtdatertSkjemaDefinisjonVersjonException
import no.nav.melosys.skjema.featuretoggle.ToggleNavn
import no.nav.melosys.skjema.integrasjon.aareg.AaregService
import no.nav.melosys.skjema.integrasjon.ereg.EregService
import no.nav.melosys.skjema.integrasjon.repr.ReprService
import no.nav.melosys.skjema.korrektSyntetiskFnr
import no.nav.melosys.skjema.opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier
import no.nav.melosys.skjema.organisasjonMedJuridiskEnhetDtoMedDefaultVerdier
import no.nav.melosys.skjema.personDtoMedDefaultVerdier
import no.nav.melosys.skjema.repository.InnsendingRepository
import no.nav.melosys.skjema.repository.SkjemaRepository
import no.nav.melosys.skjema.service.skjemadefinisjon.SkjemaDefinisjonService
import no.nav.melosys.skjema.sikkerhet.context.SubjectHandler
import no.nav.melosys.skjema.simpleOrganisasjonDtoMedDefaultVerdier
import no.nav.melosys.skjema.skjemaMedDefaultVerdier
import no.nav.melosys.skjema.types.felles.VedleggValgDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.Representasjonstype
import no.nav.melosys.skjema.types.SkjemaType
import no.nav.melosys.skjema.types.common.SkjemaStatus
import no.nav.melosys.skjema.arbeidsgiverOgArbeidstakerSkjemaDataDtoMedDefaultVerdier
import no.nav.melosys.skjema.arbeidsgiversSkjemaDataDtoMedDefaultVerdier
import no.nav.melosys.skjema.arbeidstakersSkjemaDataDtoMedDefaultVerdier
import no.nav.melosys.skjema.utsendingsperiodeOgLandDtoMedDefaultVerdier
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidstakersSkjemaDataDto
import no.nav.melosys.skjema.innsendingMedDefaultVerdier
import no.nav.melosys.skjema.types.utsendtarbeidstaker.Skjemadel
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidsgiversSkjemaDataDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.ArbeidsgiverensVirksomhetINorgeDto
import no.nav.melosys.skjema.utsendtArbeidstakerMetadataMedDefaultVerdier
import no.nav.melosys.skjema.types.common.Saksstatus
import no.nav.melosys.skjema.types.common.Språk
import no.nav.melosys.skjema.types.skjemadefinisjon.SkjemaDefinisjonDto
import no.nav.melosys.skjema.validators.UtsendtArbeidstakerFlyt
import no.nav.melosys.skjema.validators.UtsendtArbeidstakerSkjemaDataValidator
import no.nav.melosys.skjema.arbeidssituasjonDtoMedDefaultVerdier
import no.nav.melosys.skjema.arbeidsstedIUtlandetDtoMedDefaultVerdier
import no.nav.melosys.skjema.arbeidstakerensLonnDtoMedDefaultVerdier
import no.nav.melosys.skjema.paLandDtoMedDefaultVerdier
import no.nav.melosys.skjema.skatteforholdOgInntektDtoMedDefaultVerdier
import org.springframework.context.ApplicationEventPublisher

class UtsendtArbeidstakerServiceTest : FunSpec({

    val mockSkjemaRepository = mockk<SkjemaRepository>()
    val mockInnsendingRepository = mockk<InnsendingRepository>()
    val mockValidator = mockk<UtsendtArbeidstakerRepresentasjonValidator>(relaxed = true)
    val mockAltinnService = mockk<AltinnService>()
    val mockReprService = mockk<ReprService>() {
        every { hentFullmaktsgiverFnr() } returns emptySet()
    }
    val mockEregService = mockk<EregService>()
    val mockAaregService = mockk<AaregService>()
    val mockUtsendtArbeidstakerSkjemaKoblingService = mockk<UtsendtArbeidstakerSkjemaKoblingService>()
    val mockSubjectHandler = mockk<SubjectHandler>()
    val innsendingService = mockk<InnsendingService>()
    val mockSkjemaDataValidator = mockk<UtsendtArbeidstakerSkjemaDataValidator>(relaxed = true)
    val eventPublisher = mockk<ApplicationEventPublisher>()
    val referanseIdGenerator = mockk<ReferanseIdGenerator>()
    val mockSkjemaDefinisjonService = mockk<SkjemaDefinisjonService>()
    val mockVedleggService = mockk<VedleggService>(relaxed = true)
    val unleash = FakeUnleash()
    val service = UtsendtArbeidstakerService(
        mockSkjemaRepository,
        mockInnsendingRepository,
        mockValidator,
        mockAltinnService,
        mockReprService,
        mockEregService,
        mockAaregService,
        mockUtsendtArbeidstakerSkjemaKoblingService,
        mockSubjectHandler,
        innsendingService,
        mockSkjemaDataValidator,
        eventPublisher,
        referanseIdGenerator,
        mockSkjemaDefinisjonService,
        mockVedleggService,
        unleash
    )

    val testArbeidsgiver = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "123456789")
    val testArbeidstaker = personDtoMedDefaultVerdier(fnr = "12345678910")
    val testRadgiverfirma = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "987654321", navn = "Rådgiver AS")

    beforeTest {
        unleash.enableAll()
        clearMocks(mockVedleggService, answers = false, recordedCalls = true)
        every { mockSkjemaDefinisjonService.hentAktivVersjon(SkjemaType.UTSENDT_ARBEIDSTAKER) } returns "2"
        every { mockSkjemaRepository.findByIdForUpdate(any()) } answers {
            mockSkjemaRepository.findById(firstArg()).orElse(null)
        }
        every { mockEregService.hentOrganisasjonMedJuridiskEnhet(any()) } returns
            organisasjonMedJuridiskEnhetDtoMedDefaultVerdier()
        // Default: Ingen kobling
        every { mockUtsendtArbeidstakerSkjemaKoblingService.finnOgKobl(any()) } returns KoblingsResultat(kobletSkjemaId = null, erstatterSkjemaId = null)
    }

    context("hentInnsendtSkjema") {
        test("skal sette dokumentTittel for arbeidsgivers del") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                status = SkjemaStatus.SENDT,
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier(),
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL
                )
            )
            val innsending = innsendingMedDefaultVerdier(skjema = skjema, innsendtSprak = Språk.NORSK_BOKMAL)
            val definisjon = SkjemaDefinisjonDto(type = "A1", versjon = skjema.skjemaDefinisjonVersjon, seksjoner = emptyMap())

            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockInnsendingRepository.findBySkjemaId(skjemaId) } returns innsending
            every { mockSkjemaDefinisjonService.hent(SkjemaType.UTSENDT_ARBEIDSTAKER, skjema.skjemaDefinisjonVersjon, Språk.NORSK_BOKMAL) } returns definisjon

            val response = service.hentInnsendtSkjema(skjemaId, null)

            response.dokumentTittel shouldBe "Bekreftelse fra arbeidsgiver på utsending til annet EØS-land eller Sveits"
        }

        test("skal populere saksnummer og saksstatus fra innsendingen") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                status = SkjemaStatus.SENDT,
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier(),
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL
                )
            )
            val innsending = innsendingMedDefaultVerdier(
                skjema = skjema,
                innsendtSprak = Språk.NORSK_BOKMAL,
                saksnummer = "MEL-123456",
                saksstatus = Saksstatus.AVSLUTTET
            )
            val definisjon = SkjemaDefinisjonDto(type = "A1", versjon = skjema.skjemaDefinisjonVersjon, seksjoner = emptyMap())

            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockInnsendingRepository.findBySkjemaId(skjemaId) } returns innsending
            every { mockSkjemaDefinisjonService.hent(SkjemaType.UTSENDT_ARBEIDSTAKER, skjema.skjemaDefinisjonVersjon, any()) } returns definisjon

            val response = service.hentInnsendtSkjema(skjemaId, null)

            response.saksnummer shouldBe "MEL-123456"
            response.saksstatus shouldBe Saksstatus.AVSLUTTET
        }
    }

    context("opprettUtsendtArbeidstakerSoknad") {
        test("skal opprette skjema for DEG_SELV") {
            val currentUser = "12345678910"
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            val savedSkjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                fnr = currentUser,
                orgnr = testArbeidsgiver.orgnr,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(representasjonstype = Representasjonstype.DEG_SELV),
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.save(any()) } returns savedSkjema

            val response = service.opprettUtsendtArbeidstakerSoknad(request)

            response.id shouldNotBe null
            response.status shouldBe SkjemaStatus.UTKAST

            verify { mockValidator.validerOpprettelse(request, any()) }
            verify { mockSkjemaRepository.save(any()) }
        }

        test("skal opprette skjema for ARBEIDSGIVER med fullmakt") {
            val currentUser = "99999999999"
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            val savedSkjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                fnr = testArbeidstaker.fnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(representasjonstype = Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT),
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.save(any()) } returns savedSkjema

            val response = service.opprettUtsendtArbeidstakerSoknad(request)

            response.id shouldNotBe null
            response.status shouldBe SkjemaStatus.UTKAST

            verify { mockValidator.validerOpprettelse(request, any()) }
            verify { mockSkjemaRepository.save(any()) }
        }

        test("skal opprette skjema for RADGIVER") {
            val currentUser = "99999999999"
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.RADGIVER_MED_FULLMAKT,
                radgiverfirma = testRadgiverfirma,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            val savedSkjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                fnr = testArbeidstaker.fnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(representasjonstype = Representasjonstype.RADGIVER_MED_FULLMAKT),
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.save(any()) } returns savedSkjema

            val response = service.opprettUtsendtArbeidstakerSoknad(request)

            response.id shouldNotBe null
            response.status shouldBe SkjemaStatus.UTKAST

            verify { mockValidator.validerOpprettelse(request, any()) }
        }

        test("skal opprette skjema for ANNEN_PERSON") {
            val currentUser = "99999999999"
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.ANNEN_PERSON,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            val savedSkjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                fnr = testArbeidstaker.fnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(representasjonstype = Representasjonstype.ANNEN_PERSON),
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.save(any()) } returns savedSkjema

            val response = service.opprettUtsendtArbeidstakerSoknad(request)

            response.id shouldNotBe null
            response.status shouldBe SkjemaStatus.UTKAST

            verify { mockValidator.validerOpprettelse(request, any()) }
        }

        test("skal feile når validering feiler") {
            val currentUser = "99999999999"
            val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                arbeidsgiver = testArbeidsgiver,
                arbeidstaker = testArbeidstaker
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockValidator.validerOpprettelse(request, any()) } throws IllegalArgumentException("Validering feilet")

            val exception = shouldThrow<IllegalArgumentException> {
                service.opprettUtsendtArbeidstakerSoknad(request)
            }

            exception.message shouldContain "Validering feilet"
        }
    }

    context("opprettUtsendtArbeidstakerSoknad fra arbeidsgivers del") {
        val kildeId = UUID.randomUUID()
        val arbeidsgiversJuridiskeEnhetOrgnr = "999888777"

        fun arbeidsgiversDel(
            fnr: String = korrektSyntetiskFnr,
            juridiskEnhetOrgnr: String = arbeidsgiversJuridiskeEnhetOrgnr,
            status: SkjemaStatus = SkjemaStatus.SENDT,
            skjemadel: Skjemadel = Skjemadel.ARBEIDSGIVERS_DEL
        ) = skjemaMedDefaultVerdier(
            id = kildeId,
            fnr = fnr,
            status = status,
            data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = utsendingsperiodeOgLandDtoMedDefaultVerdier()
            ),
            metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = skjemadel,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )
        )

        val request = opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
            representasjonstype = Representasjonstype.DEG_SELV,
            arbeidsgiver = testArbeidsgiver
        ).copy(prefyllFraSkjemaId = kildeId)

        val lagret = slot<Skjema>()

        beforeTest {
            clearMocks(mockValidator, answers = false, recordedCalls = true)
            every { mockSubjectHandler.getUserID() } returns korrektSyntetiskFnr
            every { mockSkjemaRepository.save(capture(lagret)) } returns skjemaMedDefaultVerdier(id = UUID.randomUUID())
            every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns true
            every { mockEregService.hentOrganisasjonMedJuridiskEnhet(testArbeidsgiver.orgnr) } returns
                organisasjonMedJuridiskEnhetDtoMedDefaultVerdier().copy(
                    juridiskEnhet = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = arbeidsgiversJuridiskeEnhetOrgnr)
                )
        }

        test("skal prefylle fra og validere mot arbeidsgivers del under samme juridiske enhet") {
            val kilde = arbeidsgiversDel()
            every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(kilde)

            service.opprettUtsendtArbeidstakerSoknad(request)

            lagret.captured.prefyltFraSkjemaId shouldBe kildeId
            verify { mockValidator.validerOpprettelse(request, korrektSyntetiskFnr, kilde) }
        }

        listOf(
            "gjelder en annen arbeidstaker" to arbeidsgiversDel(fnr = "10987654321"),
            "gjelder en annen juridisk enhet" to arbeidsgiversDel(juridiskEnhetOrgnr = "555444333"),
            "ikke er sendt inn" to arbeidsgiversDel(status = SkjemaStatus.UTKAST),
            "er en arbeidstakers del" to arbeidsgiversDel(skjemadel = Skjemadel.ARBEIDSTAKERS_DEL),
        ).forEach { (beskrivelse, kilde) ->
            test("skal ignorere arbeidsgivers del som $beskrivelse") {
                every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(kilde)

                service.opprettUtsendtArbeidstakerSoknad(request)

                lagret.captured.prefyltFraSkjemaId shouldBe null
                verify { mockValidator.validerOpprettelse(request, korrektSyntetiskFnr, null) }
            }
        }
    }

    context("hentSkjemaMedLesetilgang - tilgangskontroll") {
        test("skal godkjenne tilgang for arbeidstaker selv") {
            val currentUser = "12345678910"
            val skjemaId = UUID.randomUUID()

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = currentUser,
                orgnr = testArbeidsgiver.orgnr,
                metadata = metadata,
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)

            val result = service.hentSkjemaMedLesetilgang(skjemaId)

            result.fnr shouldBe currentUser
        }

        test("skal godkjenne tilgang for fullmektig med aktiv fullmakt") {
            val currentUser = "99999999999"
            val arbeidstakerFnr = "12345678910"
            val skjemaId = UUID.randomUUID()

            // Metadata med fullmektigFnr
            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(

                representasjonstype = Representasjonstype.ANNEN_PERSON,
                
                fullmektigFnr = currentUser
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = metadata,
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockReprService.harSkriverettigheterForMedlemskap(arbeidstakerFnr) } returns true

            val result = service.hentSkjemaMedLesetilgang(skjemaId)

            result.fnr shouldBe arbeidstakerFnr
            verify { mockReprService.harSkriverettigheterForMedlemskap(arbeidstakerFnr) }
        }

        test("skal nekte tilgang for fullmektig uten aktiv fullmakt") {
            val currentUser = "99999999999"
            val arbeidstakerFnr = "12345678910"
            val skjemaId = UUID.randomUUID()

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ANNEN_PERSON,
                
                fullmektigFnr = currentUser
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = metadata,
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockReprService.harSkriverettigheterForMedlemskap(arbeidstakerFnr) } returns false

            val exception = shouldThrow<AccessDeniedException> {
                service.hentSkjemaMedLesetilgang(skjemaId)
            }

            exception.message shouldContain "ikke tilgang"
        }

        test("skal godkjenne tilgang for bruker med Altinn-tilgang") {
            val currentUser = korrektSyntetiskFnr
            val skjemaId = UUID.randomUUID()

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = etAnnetKorrektSyntetiskFnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = metadata,
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true

            val result = service.hentSkjemaMedLesetilgang(skjemaId)

            result.orgnr shouldBe testArbeidsgiver.orgnr
            verify { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) }
        }

        test("skal nekte tilgang for bruker uten noen tilgang") {
            val currentUser = korrektSyntetiskFnr
            val skjemaId = UUID.randomUUID()

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = etAnnetKorrektSyntetiskFnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = metadata,
                opprettetAv = currentUser,
                endretAv = currentUser
            )

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns false

            val exception = shouldThrow<AccessDeniedException> {
                service.hentSkjemaMedLesetilgang(skjemaId)
            }

            exception.message shouldContain "ikke tilgang"
        }

        test("skal feile når skjema ikke finnes") {
            val currentUser = "99999999999"
            val skjemaId = UUID.randomUUID()

            every { mockSubjectHandler.getUserID() } returns currentUser
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.empty()

            shouldThrow<NoSuchElementException> {
                service.hentSkjemaMedLesetilgang(skjemaId)
            }
        }
    }

    context("sendInnSkjema") {
        test("skal kaste SkjemaErIkkeRedigerbartException når skjema allerede er sendt") {
            val alleredeSendtSkjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                status = SkjemaStatus.SENDT,
                fnr = korrektSyntetiskFnr
            )

            every { mockSubjectHandler.getUserID() } returns alleredeSendtSkjema.fnr
            every { mockSkjemaRepository.findById(alleredeSendtSkjema.id!!) } returns Optional.of(alleredeSendtSkjema)

            shouldThrow<SkjemaErIkkeRedigerbartException> {
                service.sendInnSkjema(alleredeSendtSkjema.id!!, "1", Språk.NORSK_BOKMAL)
            }
        }
    }

    context("statsansatt") {
        val juridiskEnhetOrgnr = "999888777"
        val periode = utsendingsperiodeOgLandDtoMedDefaultVerdier()

        fun utkast(skjemadel: Skjemadel, erStatligArbeidsgiver: Boolean) = skjemaMedDefaultVerdier(
            id = UUID.randomUUID(),
            fnr = korrektSyntetiskFnr,
            skjemaDefinisjonVersjon = "2",
            data = when (skjemadel) {
                Skjemadel.ARBEIDSTAKERS_DEL -> arbeidstakersSkjemaDataDtoMedDefaultVerdier()
                Skjemadel.ARBEIDSGIVERS_DEL -> arbeidsgiversSkjemaDataDtoMedDefaultVerdier()
                Skjemadel.ARBEIDSGIVER_OG_ARBEIDSTAKERS_DEL -> arbeidsgiverOgArbeidstakerSkjemaDataDtoMedDefaultVerdier()
            },
            metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                skjemadel = skjemadel,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                erStatligArbeidsgiver = erStatligArbeidsgiver
            )
        )

        fun lagrePeriode(skjema: Skjema) {
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaRepository.save(any()) } answers { firstArg() }
            service.saveUtsendingsperiodeOgLand(skjema.id!!, "2", periode)
        }

        beforeTest { clearMocks(mockAaregService) }

        context("lagring av utsendingsperiode") {
            // MIDLERTIDIG MELOSYS-7694: regresjonstester for deaktivert statsansattflyt.
            listOf(
                Skjemadel.ARBEIDSTAKERS_DEL to false,
                Skjemadel.ARBEIDSGIVERS_DEL to true,
                Skjemadel.ARBEIDSGIVERS_DEL to false,
                Skjemadel.ARBEIDSGIVER_OG_ARBEIDSTAKERS_DEL to true,
                Skjemadel.ARBEIDSGIVER_OG_ARBEIDSTAKERS_DEL to false,
            ).forEach { (skjemadel, statlig) ->
                test("deaktivert flyt lagrer AAREG-status for $skjemadel med statlig=$statlig uten å endre svar") {
                    unleash.enableAllExcept(ToggleNavn.STATSANSATT_FLYT.navn)
                    val skjema = utkast(skjemadel, statlig)
                    every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns false
                    val forventetData = when (val data = skjema.data) {
                        is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> data.copy(utsendingsperiodeOgLand = periode)
                        is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> data.copy(utsendingsperiodeOgLand = periode)
                        is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> data.copy(utsendingsperiodeOgLand = periode)
                        else -> error("Uventet skjemadata")
                    }

                    lagrePeriode(skjema)

                    skjema.data shouldBe forventetData
                    skjema.utsendtArbeidstakerMetadataOrThrow().harArbeidsforholdIAareg shouldBe false
                    verify(exactly = 1) { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) }
                }
            }

            listOf(true, false).forEach { treff ->
                test("deaktivert flyt beholder eksisterende statsansattoppslag med treff=$treff uten å fjerne svar") {
                    unleash.enableAllExcept(ToggleNavn.STATSANSATT_FLYT.navn)
                    val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, true)
                    val opprinneligData = skjema.data
                    every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns treff

                    lagrePeriode(skjema)

                    skjema.data shouldBe opprinneligData
                    skjema.utsendtArbeidstakerMetadataOrThrow().erStatsansatt shouldBe treff
                    skjema.utsendtArbeidstakerMetadataOrThrow().harArbeidsforholdIAareg shouldBe treff
                    verify(exactly = 1) { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) }
                }
            }

            test("AAREG-status oppdateres også når statsansattflyten skrus av") {
                val skjema = utkast(Skjemadel.ARBEIDSGIVERS_DEL, false)
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returnsMany listOf(false, true)

                lagrePeriode(skjema)
                unleash.enableAllExcept(ToggleNavn.STATSANSATT_FLYT.navn)
                lagrePeriode(skjema)

                skjema.utsendtArbeidstakerMetadataOrThrow().harArbeidsforholdIAareg shouldBe true
                verify(exactly = 2) { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) }
            }

            test("arbeidstakers del hos statlig arbeidsgiver med treff i AAREG settes som statsansatt") {
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns true

                lagrePeriode(skjema)

                skjema.utsendtArbeidstakerMetadataOrThrow().erStatsansatt shouldBe true
                verify(exactly = 1) {
                    mockAaregService.harArbeidsforhold(
                        skjema.fnr,
                        skjema.orgnr,
                        juridiskEnhetOrgnr,
                        periode.utsendelsePeriode
                    )
                }
            }

            test("ny periode uten treff i AAREG overskriver et tidligere treff") {
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
                skjema.metadata = skjema.utsendtArbeidstakerMetadataOrThrow().medErStatsansatt(true)
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns false

                lagrePeriode(skjema)

                skjema.utsendtArbeidstakerMetadataOrThrow().erStatsansatt shouldBe false
            }

            test("arbeidstakers del hos statlig arbeidsgiver lagrer AAREG-treffet") {
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns true

                lagrePeriode(skjema)

                skjema.utsendtArbeidstakerMetadataOrThrow().harArbeidsforholdIAareg shouldBe true
            }

            listOf(
                Skjemadel.ARBEIDSTAKERS_DEL to false,
                Skjemadel.ARBEIDSGIVERS_DEL to true,
                Skjemadel.ARBEIDSGIVERS_DEL to false,
                Skjemadel.ARBEIDSGIVER_OG_ARBEIDSTAKERS_DEL to true,
                Skjemadel.ARBEIDSGIVER_OG_ARBEIDSTAKERS_DEL to false,
            ).forEach { (skjemadel, erStatligArbeidsgiver) ->
                test("$skjemadel med statlig arbeidsgiver=$erStatligArbeidsgiver lagrer AAREG-treffet uten å sette statsansatt") {
                    val skjema = utkast(skjemadel, erStatligArbeidsgiver = erStatligArbeidsgiver)
                    every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns false

                    lagrePeriode(skjema)

                    skjema.utsendtArbeidstakerMetadataOrThrow().harArbeidsforholdIAareg shouldBe false
                    skjema.utsendtArbeidstakerMetadataOrThrow().erStatsansatt shouldBe null
                    verify(exactly = 1) {
                        mockAaregService.harArbeidsforhold(
                            skjema.fnr,
                            skjema.orgnr,
                            juridiskEnhetOrgnr,
                            periode.utsendelsePeriode
                        )
                    }
                }
            }

            test("svar som bare hører til statsansatt fjernes når AAREG-treffet forsvinner") {
                val lonn = arbeidstakerensLonnDtoMedDefaultVerdier()
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
                skjema.metadata = skjema.utsendtArbeidstakerMetadataOrThrow()
                    .medHarArbeidsforholdIAareg(true)
                    .medErStatsansatt(true)
                skjema.data = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                    arbeidsstedIUtlandet = arbeidsstedIUtlandetDtoMedDefaultVerdier(),
                    skatteforholdOgInntekt = skatteforholdOgInntektDtoMedDefaultVerdier().copy(
                        arbeidsgiverBetalerAllLonnOgNaturaytelserIUtsendingsperioden = lonn.arbeidsgiverBetalerAllLonnOgNaturaytelserIUtsendingsperioden,
                        virksomheterSomUtbetalerLonnOgNaturalytelser = lonn.virksomheterSomUtbetalerLonnOgNaturalytelser,
                    ),
                )
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns false

                lagrePeriode(skjema)

                val data = skjema.data as UtsendtArbeidstakerArbeidstakersSkjemaDataDto
                data.arbeidsstedIUtlandet shouldBe null
                data.skatteforholdOgInntekt?.arbeidsgiverBetalerAllLonnOgNaturaytelserIUtsendingsperioden shouldBe null
                data.skatteforholdOgInntekt?.virksomheterSomUtbetalerLonnOgNaturalytelser shouldBe null
                data.skatteforholdOgInntekt?.inntektFraNorskEllerUtenlandskVirksomhet shouldBe
                    skatteforholdOgInntektDtoMedDefaultVerdier().inntektFraNorskEllerUtenlandskVirksomhet
            }

            test("svar som ikke hører til statsansatt fjernes når AAREG-treffet kommer") {
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
                skjema.data = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                    arbeidssituasjon = arbeidssituasjonDtoMedDefaultVerdier(),
                    skatteforholdOgInntekt = skatteforholdOgInntektDtoMedDefaultVerdier(),
                )
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns true

                lagrePeriode(skjema)

                val data = skjema.data as UtsendtArbeidstakerArbeidstakersSkjemaDataDto
                data.arbeidssituasjon shouldBe arbeidssituasjonDtoMedDefaultVerdier().copy(
                    harVaertEllerSkalVaereILonnetArbeidFoerUtsending = null,
                    aktivitetIMaanedenFoerUtsendingen = null,
                )
                data.skatteforholdOgInntekt shouldBe skatteforholdOgInntektDtoMedDefaultVerdier().copy(
                    inntektFraNorskEllerUtenlandskVirksomhet = null,
                    hvilkeTyperInntektHarDu = null,
                )
            }

            test("arbeidsgivers svar beholdes når AAREG-treffet snur") {
                val skjema = utkast(Skjemadel.ARBEIDSGIVERS_DEL, erStatligArbeidsgiver = true)
                val data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                    arbeidsstedIUtlandet = arbeidsstedIUtlandetDtoMedDefaultVerdier(),
                )
                skjema.data = data
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns true

                lagrePeriode(skjema)

                skjema.data shouldBe data.copy(utsendingsperiodeOgLand = periode)
            }

            test("feil fra AAREG gjør at lagringen feiler") {
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } throws
                    IllegalStateException("AAREG nede")

                shouldThrow<IllegalStateException> { lagrePeriode(skjema) }

                verify(exactly = 0) { mockSkjemaRepository.save(skjema) }
            }
        }

        context("AAREG-sjekk uten lagring") {
            test("MIDLERTIDIG MELOSYS-7694 AAREG-sjekk er tilgjengelig når statsansattflyten er deaktivert") {
                unleash.enableAllExcept(ToggleNavn.STATSANSATT_FLYT.navn)
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, true)
                every { mockSubjectHandler.getUserID() } returns skjema.fnr
                every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)

                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns false

                val resultat = service.sjekkArbeidsforholdIAareg(skjema.id!!, periode.utsendelsePeriode)

                resultat.harArbeidsforhold shouldBe false
                skjema.utsendtArbeidstakerMetadataOrThrow().harArbeidsforholdIAareg shouldBe null
                verify(exactly = 0) { mockSkjemaRepository.save(skjema) }
                verify(exactly = 1) { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) }
            }

            test("svarer med treffet for perioden og lagrer ingenting") {
                val skjema = utkast(Skjemadel.ARBEIDSGIVERS_DEL, erStatligArbeidsgiver = false)
                every { mockSubjectHandler.getUserID() } returns skjema.fnr
                every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
                every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns false

                val resultat = service.sjekkArbeidsforholdIAareg(skjema.id!!, periode.utsendelsePeriode)

                resultat.harArbeidsforhold shouldBe false
                skjema.utsendtArbeidstakerMetadataOrThrow().harArbeidsforholdIAareg shouldBe null
                verify(exactly = 0) { mockSkjemaRepository.save(skjema) }
                verify(exactly = 1) {
                    mockAaregService.harArbeidsforhold(
                        skjema.fnr,
                        skjema.orgnr,
                        juridiskEnhetOrgnr,
                        periode.utsendelsePeriode
                    )
                }
            }

            test("krever skrivetilgang til skjemaet") {
                val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = false)
                every { mockSubjectHandler.getUserID() } returns etAnnetKorrektSyntetiskFnr
                every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)

                shouldThrow<AccessDeniedException> {
                    service.sjekkArbeidsforholdIAareg(skjema.id!!, periode.utsendelsePeriode)
                }
                verify(exactly = 0) { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) }
            }
        }

        test("statsansatt som sender før arbeidsgiver kan lagre arbeidssted i arbeidstakers del") {
            val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
            skjema.metadata = skjema.utsendtArbeidstakerMetadataOrThrow()
                .medHarArbeidsforholdIAareg(true)
                .medErStatsansatt(true)
            val arbeidssted = arbeidsstedIUtlandetDtoMedDefaultVerdier().copy(
                paLand = paLandDtoMedDefaultVerdier().copy(erHjemmekontor = null)
            )
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaRepository.save(any()) } answers { firstArg() }

            service.saveArbeidsstedIUtlandet(skjema.id!!, "2", arbeidssted)

            (skjema.data as UtsendtArbeidstakerArbeidstakersSkjemaDataDto).arbeidsstedIUtlandet shouldBe arbeidssted
            verify {
                mockSkjemaDataValidator.validate(
                    arbeidssted,
                    UtsendtArbeidstakerFlyt(
                        utenlandsoppdragetSkalOppgis = false,
                        arbeidsstedSkalOppgis = true,
                        arbeidsstedForStatsansatt = true,
                        arbeidstakerdelForStatsansatt = true,
                        lonnOppgisISkatteforhold = true,
                        flereLandTillatt = true,
                    ),
                    any()
                )
            }
        }

        test("innsending slår ikke opp i AAREG, men beholder flagget fra periodesteget") {
            val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
            skjema.metadata = skjema.utsendtArbeidstakerMetadataOrThrow().medErStatsansatt(true)
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaRepository.save(any()) } answers { firstArg() }
            every { referanseIdGenerator.generer() } returns "MEL-123"
            every { innsendingService.opprettInnsending(any(), any(), any(), any()) } returns mockk()
            every { eventPublisher.publishEvent(any<Any>()) } just Runs

            service.sendInnSkjema(skjema.id!!, "2", Språk.NORSK_BOKMAL)

            skjema.status shouldBe SkjemaStatus.SENDT
            skjema.utsendtArbeidstakerMetadataOrThrow().erStatsansatt shouldBe true
            verify(exactly = 0) { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) }
        }

        test("arbeidstakers del forhåndsutfylt med periode fra motparten slår opp i AAREG ved opprettelse") {
            val kildeId = UUID.randomUUID()
            val kilde = skjemaMedDefaultVerdier(
                id = kildeId,
                fnr = korrektSyntetiskFnr,
                status = SkjemaStatus.SENDT,
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(utsendingsperiodeOgLand = periode),
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr
                )
            )
            val lagret = slot<Skjema>()
            every { mockSubjectHandler.getUserID() } returns korrektSyntetiskFnr
            every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(kilde)
            every { mockSkjemaRepository.save(capture(lagret)) } returns skjemaMedDefaultVerdier(id = UUID.randomUUID())
            every { mockEregService.hentOrganisasjonMedJuridiskEnhet(any()) } returns
                organisasjonMedJuridiskEnhetDtoMedDefaultVerdier().copy(
                    juridiskEnhet = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = juridiskEnhetOrgnr),
                    erStatligArbeidsgiver = true
                )
            every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns true

            service.opprettUtsendtArbeidstakerSoknad(
                opprettUtsendtArbeidstakerSoknadRequestMedDefaultVerdier(
                    representasjonstype = Representasjonstype.DEG_SELV,
                    arbeidsgiver = testArbeidsgiver
                ).copy(prefyllFraSkjemaId = kildeId)
            )

            lagret.captured.prefyltFraSkjemaId shouldBe kildeId
            lagret.captured.utsendtArbeidstakerMetadataOrThrow().erStatsansatt shouldBe true
            verify(exactly = 1) {
                mockAaregService.harArbeidsforhold(
                    korrektSyntetiskFnr,
                    testArbeidsgiver.orgnr,
                    juridiskEnhetOrgnr,
                    periode.utsendelsePeriode
                )
            }
        }

        test("reinitialisering av utdatert utkast nullstiller flagget fra den forkastede perioden") {
            val skjema = utkast(Skjemadel.ARBEIDSTAKERS_DEL, erStatligArbeidsgiver = true)
            skjema.skjemaDefinisjonVersjon = "1"
            skjema.metadata = skjema.utsendtArbeidstakerMetadataOrThrow().medErStatsansatt(true)
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaRepository.save(any()) } answers { firstArg() }

            val resultat = service.hentSkjema(skjema.id!!, "2")

            resultat.utkastReinitialisert shouldBe true
            resultat.metadata.erStatsansatt shouldBe null
            verify(exactly = 0) { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) }
        }
    }

    context("skjemaversjon for aktive utkast") {
        test("skal forkaste svar og oppdatere registerdata når et gammelt utkast åpnes") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = korrektSyntetiskFnr,
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier(),
                skjemaDefinisjonVersjon = "1",
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.DEG_SELV,
                    arbeidsgiverNavn = "Gammelt navn",
                    juridiskEnhetOrgnr = "111111111",
                    erStatligArbeidsgiver = false
                )
            )
            val prefyltFraSkjemaId = UUID.randomUUID()
            skjema.prefyltFraSkjemaId = prefyltFraSkjemaId
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockSkjemaRepository.findById(prefyltFraSkjemaId) } returns Optional.empty()
            every { mockSkjemaRepository.save(any()) } answers { firstArg() }
            every { mockSkjemaDefinisjonService.hentAktivVersjon(SkjemaType.UTSENDT_ARBEIDSTAKER) } returns "2"
            every { mockEregService.hentOrganisasjonMedJuridiskEnhet(skjema.orgnr) } returns
                organisasjonMedJuridiskEnhetDtoMedDefaultVerdier().copy(
                    organisasjon = simpleOrganisasjonDtoMedDefaultVerdier(navn = "Nytt navn"),
                    juridiskEnhet = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = "999888777"),
                    erStatligArbeidsgiver = true,
                    erNorskregistrertUtenlandskForetak = true,
                    antallAnsatte = 7
                )

            val resultat = service.hentSkjema(skjemaId, "2")

            resultat.skjemaDefinisjonVersjon shouldBe "2"
            resultat.utkastReinitialisert shouldBe true
            skjema.data shouldBe null
            skjema.prefyltFraSkjemaId shouldBe prefyltFraSkjemaId
            resultat.metadata.arbeidsgiverNavn shouldBe "Nytt navn"
            resultat.metadata.juridiskEnhetOrgnr shouldBe "999888777"
            resultat.metadata.erStatligArbeidsgiver shouldBe true
            resultat.metadata.antallAnsatte shouldBe 7
            resultat.metadata.erNorskregistrertUtenlandskForetak shouldBe true
            verify(exactly = 1) { mockVedleggService.slettAlleForLåstSkjema(skjemaId) }
        }

        test("skal legge inn startverdiene fra motparten på nytt etter reinitialisering") {
            val juridiskEnhetOrgnr = "999888777"
            val kildeId = UUID.randomUUID()
            val kilde = skjemaMedDefaultVerdier(
                id = kildeId,
                fnr = korrektSyntetiskFnr,
                status = SkjemaStatus.SENDT,
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                    utsendingsperiodeOgLand = utsendingsperiodeOgLandDtoMedDefaultVerdier()
                ),
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr
                )
            )
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = korrektSyntetiskFnr,
                data = arbeidstakersSkjemaDataDtoMedDefaultVerdier(),
                skjemaDefinisjonVersjon = "1",
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.DEG_SELV,
                    skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                    juridiskEnhetOrgnr = "111111111"
                )
            )
            skjema.prefyltFraSkjemaId = kildeId
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockSkjemaRepository.findById(kildeId) } returns Optional.of(kilde)
            every { mockSkjemaRepository.save(any()) } answers { firstArg() }
            every { mockAaregService.harArbeidsforhold(any(), any(), any(), any()) } returns true
            every { mockEregService.hentOrganisasjonMedJuridiskEnhet(skjema.orgnr) } returns
                organisasjonMedJuridiskEnhetDtoMedDefaultVerdier().copy(
                    juridiskEnhet = simpleOrganisasjonDtoMedDefaultVerdier(orgnr = juridiskEnhetOrgnr)
                )

            val resultat = service.hentSkjema(skjemaId, "2")

            resultat.utkastReinitialisert shouldBe true
            resultat.data shouldBe UtsendtArbeidstakerArbeidstakersSkjemaDataDto(
                utsendingsperiodeOgLand = utsendingsperiodeOgLandDtoMedDefaultVerdier()
            )
            resultat.motpartensUtsendingsperiodeOgLand shouldBe utsendingsperiodeOgLandDtoMedDefaultVerdier()
            skjema.prefyltFraSkjemaId shouldBe kildeId
        }

        test("skal avvise lagring fra en gammel nettleserfane") {
            val skjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                fnr = korrektSyntetiskFnr,
                skjemaDefinisjonVersjon = "2"
            )
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaDefinisjonService.hentAktivVersjon(SkjemaType.UTSENDT_ARBEIDSTAKER) } returns "2"

            shouldThrow<UtdatertSkjemaDefinisjonVersjonException> {
                service.saveTilleggsopplysninger(skjema.id!!, "1", mockk(relaxed = true))
            }
        }

        test("skal ikke reinitialisere et historisk innsendt skjema") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                status = SkjemaStatus.SENDT,
                fnr = korrektSyntetiskFnr,
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier(),
                skjemaDefinisjonVersjon = "1"
            )
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockSkjemaDefinisjonService.hentAktivVersjon(SkjemaType.UTSENDT_ARBEIDSTAKER) } returns "2"

            val resultat = service.hentSkjema(skjemaId, "2")
            resultat.skjemaDefinisjonVersjon shouldBe "1"
            resultat.utkastReinitialisert shouldBe false
            skjema.data shouldNotBe null
            verify(exactly = 0) { mockVedleggService.slettAlleForLåstSkjema(any()) }
        }
    }

    context("MELOSYS-8065: SENDT RADGIVER_MED_FULLMAKT-skjema med tapt fullmakt") {
        val fullmektigFnr = "99999999999"
        val arbeidstakerFnr = "12345678910"

        fun radgiverMedFullmaktSendtSkjema(skjemaId: UUID, medData: Boolean = true) = skjemaMedDefaultVerdier(
            id = skjemaId,
            status = SkjemaStatus.SENDT,
            fnr = arbeidstakerFnr,
            orgnr = testArbeidsgiver.orgnr,
            metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.RADGIVER_MED_FULLMAKT,
                skjemadel = Skjemadel.ARBEIDSGIVER_OG_ARBEIDSTAKERS_DEL,
                fullmektigFnr = fullmektigFnr
            ),
            data = if (medData) arbeidsgiverOgArbeidstakerSkjemaDataDtoMedDefaultVerdier() else null
        )

        test("hentSkjema: tapt fullmakt + Altinn-tilgang → returnerer skjema med strippet AT-data") {
            val skjemaId = UUID.randomUUID()
            every { mockSubjectHandler.getUserID() } returns fullmektigFnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(radgiverMedFullmaktSendtSkjema(skjemaId))
            every { mockReprService.harLeserettigheterForMedlemskap(arbeidstakerFnr) } returns false
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true

            val data = service.hentSkjema(skjemaId, "2").data as UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto

            data.arbeidsgiversData.arbeidsgiverensVirksomhetINorge shouldNotBe null
            data.arbeidstakersData.arbeidssituasjon shouldBe null
            data.arbeidstakersData.skatteforholdOgInntekt shouldBe null
            data.arbeidstakersData.familiemedlemmer shouldBe null
        }

        test("hentSkjema: aktiv fullmakt → returnerer full data") {
            val skjemaId = UUID.randomUUID()
            every { mockSubjectHandler.getUserID() } returns fullmektigFnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(radgiverMedFullmaktSendtSkjema(skjemaId))
            every { mockReprService.harLeserettigheterForMedlemskap(arbeidstakerFnr) } returns true

            val data = service.hentSkjema(skjemaId, "2").data as UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto

            data.arbeidstakersData.arbeidssituasjon shouldNotBe null
        }

        test("hentSkjema: tapt fullmakt + ingen Altinn-tilgang → AccessDeniedException") {
            val skjemaId = UUID.randomUUID()
            every { mockSubjectHandler.getUserID() } returns fullmektigFnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(radgiverMedFullmaktSendtSkjema(skjemaId, medData = false))
            every { mockReprService.harLeserettigheterForMedlemskap(arbeidstakerFnr) } returns false
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns false

            shouldThrow<AccessDeniedException> { service.hentSkjema(skjemaId, "2") }
        }

        test("hentSkjema: ARBEIDSGIVER (uten _MED_FULLMAKT) med Altinn-tilgang skal returnere full data uten stripping") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                status = SkjemaStatus.SENDT,
                fnr = arbeidstakerFnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL
                ),
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier()
            )

            every { mockSubjectHandler.getUserID() } returns korrektSyntetiskFnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true

            val data = service.hentSkjema(skjemaId, "2").data as UtsendtArbeidstakerArbeidsgiversSkjemaDataDto

            data.arbeidsgiverensVirksomhetINorge shouldNotBe null
        }

        test("hentSkjema: UTKAST med _MED_FULLMAKT uten fullmakt skal kaste AccessDenied (streng kontroll bevart for utkast)") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                status = SkjemaStatus.UTKAST,
                fnr = arbeidstakerFnr,
                orgnr = testArbeidsgiver.orgnr,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.RADGIVER_MED_FULLMAKT,
                    fullmektigFnr = fullmektigFnr
                ),
                opprettetAv = fullmektigFnr,
                endretAv = fullmektigFnr
            )

            every { mockSubjectHandler.getUserID() } returns fullmektigFnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockReprService.harSkriverettigheterForMedlemskap(arbeidstakerFnr) } returns false

            shouldThrow<AccessDeniedException> { service.hentSkjema(skjemaId, "2") }
        }
    }

    context("UTKAST: kun den som starta utkastet har tilgang (personlig eierskap)") {
        val hrPersonA = "11111111111"
        val hrPersonB = "22222222222"
        val arbeidstakerFnr = "12345678910"

        fun arbeidsgiverUtkastStartetAv(creatorFnr: String, skjemaId: UUID) = skjemaMedDefaultVerdier(
            id = skjemaId,
            status = SkjemaStatus.UTKAST,
            fnr = arbeidstakerFnr,
            orgnr = testArbeidsgiver.orgnr,
            metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = Skjemadel.ARBEIDSGIVERS_DEL
            ),
            opprettetAv = creatorFnr,
            endretAv = creatorFnr
        )

        test("hentSkjema: opprinnelig creator med Altinn-tilgang får tilgang til eget utkast") {
            val skjemaId = UUID.randomUUID()
            every { mockSubjectHandler.getUserID() } returns hrPersonA
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(arbeidsgiverUtkastStartetAv(hrPersonA, skjemaId))
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true

            service.hentSkjema(skjemaId, "2").id shouldBe skjemaId
        }

        test("hentSkjema: annen kollega med Altinn-tilgang får IKKE lese andres utkast") {
            val skjemaId = UUID.randomUUID()
            every { mockSubjectHandler.getUserID() } returns hrPersonB
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(arbeidsgiverUtkastStartetAv(hrPersonA, skjemaId))
            every { mockAltinnService.harBrukerTilgang(testArbeidsgiver.orgnr) } returns true

            shouldThrow<AccessDeniedException> { service.hentSkjema(skjemaId, "2") }
        }
    }

    context("saveArbeidsgiverensVirksomhetINorge") {
        test("lagrer ikke EREG-data som et brukersvar") {
            val skjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                fnr = korrektSyntetiskFnr,
                skjemaDefinisjonVersjon = "2",
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                    erStatligArbeidsgiver = false
                ),
                data = UtsendtArbeidstakerArbeidsgiversSkjemaDataDto()
            )
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaRepository.save(any()) } answers { firstArg() }
            every { mockSkjemaDefinisjonService.hentAktivVersjon(SkjemaType.UTSENDT_ARBEIDSTAKER) } returns "2"

            val resultat = service.saveArbeidsgiverensVirksomhetINorge(
                skjema.id!!,
                "2",
                ArbeidsgiverensVirksomhetINorgeDto(
                    erArbeidsgiverenOffentligVirksomhet = true,
                    erArbeidsgiverenBemanningsEllerVikarbyraa = false,
                    opprettholderArbeidsgiverenVanligDrift = true
                )
            )

            val lagret = (resultat.data as UtsendtArbeidstakerArbeidsgiversSkjemaDataDto)
                .arbeidsgiverensVirksomhetINorge!!
            lagret.erArbeidsgiverenOffentligVirksomhet shouldBe null
            lagret.erArbeidsgiverenBemanningsEllerVikarbyraa shouldBe false
            lagret.opprettholderArbeidsgiverenVanligDrift shouldBe true
        }

    }

    context("saveVedleggValg") {
        test("skal slette alle vedlegg når harAnnenDokumentasjon=false") {
            val skjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                status = SkjemaStatus.UTKAST,
                fnr = korrektSyntetiskFnr,
                skjemaDefinisjonVersjon = "2"
            )

            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaRepository.save(any()) } returns skjema

            service.saveVedleggValg(
                skjema.id!!,
                skjema.skjemaDefinisjonVersjon,
                VedleggValgDto(harAnnenDokumentasjon = false)
            )

            verify(exactly = 1) { mockVedleggService.slettAlleForLåstSkjema(skjema.id!!) }
        }

        test("skal IKKE slette vedlegg når harAnnenDokumentasjon=true") {
            val skjema = skjemaMedDefaultVerdier(
                id = UUID.randomUUID(),
                status = SkjemaStatus.UTKAST,
                fnr = korrektSyntetiskFnr,
                skjemaDefinisjonVersjon = "2"
            )

            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjema.id!!) } returns Optional.of(skjema)
            every { mockSkjemaRepository.save(any()) } returns skjema

            service.saveVedleggValg(
                skjema.id!!,
                skjema.skjemaDefinisjonVersjon,
                VedleggValgDto(harAnnenDokumentasjon = true)
            )

            verify(exactly = 0) { mockVedleggService.slettAlleForLåstSkjema(skjema.id!!) }
        }
    }

    context("slettUtkast") {
        test("skal hard-slette utkast og slette vedlegg-blobs først") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(id = skjemaId, status = SkjemaStatus.UTKAST, fnr = korrektSyntetiskFnr)
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockSkjemaRepository.delete(skjema) } just Runs

            service.slettUtkast(skjemaId)

            verify(exactly = 1) { mockVedleggService.slettBlobberForSkjema(skjemaId) }
            verify(exactly = 1) { mockSkjemaRepository.delete(skjema) }
        }

        test("skal ikke slette skjema når blob-sletting feiler") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(id = skjemaId, status = SkjemaStatus.UTKAST, fnr = korrektSyntetiskFnr)
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)
            every { mockVedleggService.slettBlobberForSkjema(skjemaId) } throws RuntimeException("blob-sletting feilet")

            shouldThrow<RuntimeException> { service.slettUtkast(skjemaId) }

            verify(exactly = 0) { mockSkjemaRepository.delete(skjema) }
        }

        test("skal kaste SkjemaErIkkeRedigerbartException for innsendt skjema og ikke slette") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(id = skjemaId, status = SkjemaStatus.SENDT, fnr = korrektSyntetiskFnr)
            every { mockSubjectHandler.getUserID() } returns skjema.fnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)

            shouldThrow<SkjemaErIkkeRedigerbartException> { service.slettUtkast(skjemaId) }

            verify(exactly = 0) { mockVedleggService.slettBlobberForSkjema(skjemaId) }
            verify(exactly = 0) { mockSkjemaRepository.delete(skjema) }
        }

        test("skal kaste AccessDeniedException ved manglende skrivetilgang og ikke slette") {
            val skjemaId = UUID.randomUUID()
            val skjema = skjemaMedDefaultVerdier(id = skjemaId, status = SkjemaStatus.UTKAST, fnr = korrektSyntetiskFnr)
            every { mockSubjectHandler.getUserID() } returns etAnnetKorrektSyntetiskFnr
            every { mockSkjemaRepository.findById(skjemaId) } returns Optional.of(skjema)

            shouldThrow<AccessDeniedException> { service.slettUtkast(skjemaId) }

            verify(exactly = 0) { mockVedleggService.slettBlobberForSkjema(skjemaId) }
            verify(exactly = 0) { mockSkjemaRepository.delete(skjema) }
        }
    }
})
