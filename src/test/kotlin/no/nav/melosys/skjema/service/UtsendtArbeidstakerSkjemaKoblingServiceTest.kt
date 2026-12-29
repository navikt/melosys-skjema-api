package no.nav.melosys.skjema.service

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.util.Optional
import java.util.UUID
import no.nav.melosys.skjema.arbeidsgiversSkjemaDataDtoMedDefaultVerdier
import no.nav.melosys.skjema.arbeidstakersSkjemaDataDtoMedDefaultVerdier
import no.nav.melosys.skjema.korrektSyntetiskFnr
import no.nav.melosys.skjema.repository.SkjemaRepository
import no.nav.melosys.skjema.skjemaMedDefaultVerdier
import no.nav.melosys.skjema.types.utsendtarbeidstaker.Representasjonstype
import no.nav.melosys.skjema.types.utsendtarbeidstaker.Skjemadel
import no.nav.melosys.skjema.types.common.SkjemaStatus
import no.nav.melosys.skjema.types.felles.PeriodeDto
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendingsperiodeOgLandDto
import no.nav.melosys.skjema.utsendtArbeidstakerMetadataMedDefaultVerdier

class UtsendtArbeidstakerSkjemaKoblingServiceTest : FunSpec({

    val mockSkjemaRepository = mockk<SkjemaRepository>(relaxed = true)

    val service = UtsendtArbeidstakerSkjemaKoblingService(
        mockSkjemaRepository
    )

    val juridiskEnhetOrgnr = "999888777"
    val arbeidstakerFnr = korrektSyntetiskFnr

    val overlappendePeriode = PeriodeDto(
        fraDato = LocalDate.of(2024, 1, 1),
        tilDato = LocalDate.of(2024, 12, 31)
    )

    context("motpart-kobling") {
        test("skal returnere null når ingen kandidater finnes") {
            val skjemaId = UUID.randomUUID()
            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns emptyList()

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe null
            resultat.erstatterSkjemaId shouldBe null
        }

        test("skal returnere null når kandidat allerede er koblet") {
            val skjemaId = UUID.randomUUID()
            val kandidatId = UUID.randomUUID()

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata
            )

            // Kandidat som allerede er koblet til et annet skjema
            val kandidatMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                kobletSkjemaId = UUID.randomUUID()
            )

            val kandidat = skjemaMedDefaultVerdier(
                id = kandidatId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = kandidatMetadata
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidat)

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe null
        }

        test("skal returnere null når kandidat har samme skjemadel") {
            val skjemaId = UUID.randomUUID()
            val kandidatId = UUID.randomUUID()

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata
            )

            // Kandidat med samme skjemadel
            val kandidatMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL, // Samme som skjema
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val kandidat = skjemaMedDefaultVerdier(
                id = kandidatId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = kandidatMetadata
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidat)

            val resultat = service.finnOgKobl(skjema)

            // Samme del → erstatter-match, ikke motpart. Ingen kobling fordi erstatter ikke har arvet kobling.
            resultat.kobletSkjemaId shouldBe null
        }

        test("skal returnere null når kandidat har annen juridisk enhet") {
            val skjemaId = UUID.randomUUID()
            val kandidatId = UUID.randomUUID()

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata
            )

            // Kandidat med annen juridisk enhet
            val kandidatMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                juridiskEnhetOrgnr = "111222333"
            )

            val kandidat = skjemaMedDefaultVerdier(
                id = kandidatId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = kandidatMetadata
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidat)

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe null
        }

        test("skal koble skjemaer med ulike versjoner uten versjonsarv") {
            val skjemaId = UUID.randomUUID()
            val kandidatId = UUID.randomUUID()

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = overlappendePeriode
                )
            )

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata,
                data = arbeidstakerData,
                skjemaDefinisjonVersjon = "2"
            )

            val arbeidsgiverData = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = overlappendePeriode
                )
            )

            val kandidatMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val kandidat = skjemaMedDefaultVerdier(
                id = kandidatId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = kandidatMetadata,
                data = arbeidsgiverData,
                skjemaDefinisjonVersjon = "1"
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidat)
            every { mockSkjemaRepository.save(any()) } returnsArgument 0

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe kandidatId
            resultat.erstatterSkjemaId shouldBe null
            skjema.skjemaDefinisjonVersjon shouldBe "2"
            kandidat.skjemaDefinisjonVersjon shouldBe "1"
            verify(exactly = 2) { mockSkjemaRepository.save(any()) }
        }

        test("skal returnere null når perioder ikke overlapper") {
            val skjemaId = UUID.randomUUID()
            val kandidatId = UUID.randomUUID()

            // Arbeidstakers periode: jan-jun 2024
            val arbeidstakerPeriode = PeriodeDto(
                fraDato = LocalDate.of(2024, 1, 1),
                tilDato = LocalDate.of(2024, 6, 30)
            )

            // Arbeidsgivers periode: jul-des 2024 (ingen overlapp)
            val arbeidsgiverPeriode = PeriodeDto(
                fraDato = LocalDate.of(2024, 7, 1),
                tilDato = LocalDate.of(2024, 12, 31)
            )

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = arbeidstakerPeriode
                )
            )

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata,
                data = arbeidstakerData
            )

            val arbeidsgiverData = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = arbeidsgiverPeriode
                )
            )

            val kandidatMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val kandidat = skjemaMedDefaultVerdier(
                id = kandidatId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = kandidatMetadata,
                data = arbeidsgiverData
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidat)

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe null
        }

        test("skal koble når perioder overlapper med kun 1 dag") {
            val skjemaId = UUID.randomUUID()
            val kandidatId = UUID.randomUUID()

            val arbeidstakerPeriode = PeriodeDto(
                fraDato = LocalDate.of(2024, 1, 1),
                tilDato = LocalDate.of(2024, 6, 30)
            )
            val arbeidsgiverPeriode = PeriodeDto(
                fraDato = LocalDate.of(2024, 6, 30),
                tilDato = LocalDate.of(2024, 12, 31)
            )

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = arbeidstakerPeriode
                )
            )

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata,
                data = arbeidstakerData
            )

            val arbeidsgiverData = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = arbeidsgiverPeriode
                )
            )

            val kandidatMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val kandidat = skjemaMedDefaultVerdier(
                id = kandidatId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = kandidatMetadata,
                data = arbeidsgiverData
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidat)
            every { mockSkjemaRepository.save(any()) } returnsArgument 0

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe kandidatId
        }

        test("skal ikke inkludere seg selv som kandidat") {
            val skjemaId = UUID.randomUUID()

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = overlappendePeriode
                )
            )

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata,
                data = arbeidstakerData
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(skjema)

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe null
            resultat.erstatterSkjemaId shouldBe null
        }
        test("skal kun matche kandidat med overlappende periode, ikke koble via samlet periode-spektrum") {
            // Regresjon: før ble samlet periode (min fraDato, max tilDato) brukt, som lagde en bro
            // over gap mellom kandidater. Et nytt skjema kunne da koble seg til en kandidat med
            // periode som ikke faktisk overlappet, så lenge en annen kandidat dro samletPeriode
            // langt nok ut.
            val skjemaId = UUID.randomUUID()
            val kandidatMaiId = UUID.randomUUID()
            val kandidatAugustId = UUID.randomUUID()

            // Nytt skjema (arbeidstaker) med periode 13.-16. august
            val skjemaPeriode = PeriodeDto(
                fraDato = LocalDate.of(2024, 8, 13),
                tilDato = LocalDate.of(2024, 8, 16)
            )

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = skjemaPeriode
                )
            )

            val metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = metadata,
                data = arbeidstakerData
            )

            // Kandidat i mai (overlapper IKKE august) — denne lå først i listen og ble feilaktig valgt før
            val kandidatMaiData = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = PeriodeDto(
                        fraDato = LocalDate.of(2024, 5, 7),
                        tilDato = LocalDate.of(2024, 5, 7)
                    )
                )
            )

            val kandidatMai = skjemaMedDefaultVerdier(
                id = kandidatMaiId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr
                ),
                data = kandidatMaiData
            )

            // Kandidat i august (overlapper) — den korrekte motparten
            val kandidatAugustData = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = PeriodeDto(
                        fraDato = LocalDate.of(2024, 8, 13),
                        tilDato = LocalDate.of(2024, 8, 15)
                    )
                )
            )

            val kandidatAugust = skjemaMedDefaultVerdier(
                id = kandidatAugustId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr
                ),
                data = kandidatAugustData
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidatMai, kandidatAugust)
            every { mockSkjemaRepository.save(any()) } returnsArgument 0

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe kandidatAugustId
            resultat.erstatterSkjemaId shouldBe null
        }

        test("skal ikke koble når ingen enkelt-kandidat har overlappende periode") {
            val skjemaId = UUID.randomUUID()
            val kandidatAId = UUID.randomUUID()
            val kandidatBId = UUID.randomUUID()

            // Nytt skjema med periode apr-jun
            val skjemaPeriode = PeriodeDto(
                fraDato = LocalDate.of(2024, 4, 1),
                tilDato = LocalDate.of(2024, 6, 30)
            )

            val skjema = skjemaMedDefaultVerdier(
                id = skjemaId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.DEG_SELV,
                    skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr
                ),
                data = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                    utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                        utsendelseLand = listOf(LandKode.SE),
                        utsendelsePeriode = skjemaPeriode
                    )
                )
            )

            // Kandidat A: jan-mar (ingen overlapp), Kandidat B: jul-des (ingen overlapp)
            val kandidatA = skjemaMedDefaultVerdier(
                id = kandidatAId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr
                ),
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                    utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                        utsendelseLand = listOf(LandKode.SE),
                        utsendelsePeriode = PeriodeDto(
                            fraDato = LocalDate.of(2024, 1, 1),
                            tilDato = LocalDate.of(2024, 3, 31)
                        )
                    )
                )
            )

            val kandidatB = skjemaMedDefaultVerdier(
                id = kandidatBId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                    representasjonstype = Representasjonstype.ARBEIDSGIVER,
                    skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr
                ),
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier().copy(
                    utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                        utsendelseLand = listOf(LandKode.SE),
                        utsendelsePeriode = PeriodeDto(
                            fraDato = LocalDate.of(2024, 7, 1),
                            tilDato = LocalDate.of(2024, 12, 31)
                        )
                    )
                )
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(kandidatA, kandidatB)

            val resultat = service.finnOgKobl(skjema)

            resultat.kobletSkjemaId shouldBe null
            resultat.erstatterSkjemaId shouldBe null
        }
    }

    context("erstatter-kobling") {
        test("skal finne forrige versjon av samme arbeidstaker-del") {
            val gammelId = UUID.randomUUID()
            val nyId = UUID.randomUUID()

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = overlappendePeriode
                )
            )

            val gammelMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val gammelSkjema = skjemaMedDefaultVerdier(
                id = gammelId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = gammelMetadata,
                data = arbeidstakerData
            )

            val nyMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val nyttSkjema = skjemaMedDefaultVerdier(
                id = nyId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = nyMetadata,
                data = arbeidstakerData
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(gammelSkjema)
            every { mockSkjemaRepository.save(any()) } returnsArgument 0

            val resultat = service.finnOgKobl(nyttSkjema)

            resultat.erstatterSkjemaId shouldBe gammelId
            resultat.kobletSkjemaId shouldBe null
        }

        test("skal arve kobling fra forrige versjon") {
            val gammelId = UUID.randomUUID()
            val nyId = UUID.randomUUID()
            val motpartId = UUID.randomUUID()

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = overlappendePeriode
                )
            )

            // Gammel versjon er allerede koblet til motpart
            val gammelMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                kobletSkjemaId = motpartId
            )

            val gammelSkjema = skjemaMedDefaultVerdier(
                id = gammelId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = gammelMetadata,
                data = arbeidstakerData
            )

            val nyMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val nyttSkjema = skjemaMedDefaultVerdier(
                id = nyId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = nyMetadata,
                data = arbeidstakerData
            )

            // Motpart-skjema
            val motpartMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.ARBEIDSGIVER,
                skjemadel = Skjemadel.ARBEIDSGIVERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                kobletSkjemaId = gammelId
            )

            val motpartSkjema = skjemaMedDefaultVerdier(
                id = motpartId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = motpartMetadata,
                data = arbeidsgiversSkjemaDataDtoMedDefaultVerdier()
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(gammelSkjema, motpartSkjema)
            every { mockSkjemaRepository.findById(motpartId) } returns Optional.of(motpartSkjema)
            every { mockSkjemaRepository.save(any()) } returnsArgument 0

            val resultat = service.finnOgKobl(nyttSkjema)

            resultat.erstatterSkjemaId shouldBe gammelId
            resultat.kobletSkjemaId shouldBe motpartId
        }

        test("skal ikke matche erstatter med annen juridisk enhet") {
            val gammelId = UUID.randomUUID()
            val nyId = UUID.randomUUID()

            val arbeidstakerData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = overlappendePeriode
                )
            )

            val gammelMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = "111222333" // Annen juridisk enhet
            )

            val gammelSkjema = skjemaMedDefaultVerdier(
                id = gammelId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = gammelMetadata,
                data = arbeidstakerData
            )

            val nyMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val nyttSkjema = skjemaMedDefaultVerdier(
                id = nyId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = nyMetadata,
                data = arbeidstakerData
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(gammelSkjema)

            val resultat = service.finnOgKobl(nyttSkjema)

            resultat.erstatterSkjemaId shouldBe null
        }

        test("skal ikke matche erstatter med ikke-overlappende perioder") {
            val gammelId = UUID.randomUUID()
            val nyId = UUID.randomUUID()

            val gammelData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = PeriodeDto(
                        fraDato = LocalDate.of(2023, 1, 1),
                        tilDato = LocalDate.of(2023, 6, 30)
                    )
                )
            )

            val nyData = arbeidstakersSkjemaDataDtoMedDefaultVerdier().copy(
                utsendingsperiodeOgLand = UtsendingsperiodeOgLandDto(
                    utsendelseLand = listOf(LandKode.SE),
                    utsendelsePeriode = overlappendePeriode
                )
            )

            val gammelMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val gammelSkjema = skjemaMedDefaultVerdier(
                id = gammelId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = gammelMetadata,
                data = gammelData
            )

            val nyMetadata = utsendtArbeidstakerMetadataMedDefaultVerdier(
                representasjonstype = Representasjonstype.DEG_SELV,
                skjemadel = Skjemadel.ARBEIDSTAKERS_DEL,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr
            )

            val nyttSkjema = skjemaMedDefaultVerdier(
                id = nyId,
                fnr = arbeidstakerFnr,
                status = SkjemaStatus.SENDT,
                metadata = nyMetadata,
                data = nyData
            )

            every { mockSkjemaRepository.findByFnrAndTypeAndStatus(arbeidstakerFnr, any(), SkjemaStatus.SENDT) } returns listOf(gammelSkjema)

            val resultat = service.finnOgKobl(nyttSkjema)

            resultat.erstatterSkjemaId shouldBe null
        }
    }
})
