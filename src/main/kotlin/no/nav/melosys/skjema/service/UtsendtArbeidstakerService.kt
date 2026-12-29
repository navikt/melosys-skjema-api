package no.nav.melosys.skjema.service

import io.getunleash.Unleash
import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.melosys.skjema.entity.Skjema
import no.nav.melosys.skjema.event.InnsendingOpprettetEvent
import no.nav.melosys.skjema.exception.AccessDeniedException
import no.nav.melosys.skjema.exception.SkjemaErIkkeRedigerbartException
import no.nav.melosys.skjema.exception.UtdatertSkjemaDefinisjonVersjonException
import no.nav.melosys.skjema.extensions.tilSkjemadel
import no.nav.melosys.skjema.extensions.toUtsendtArbeidstakerDto
import no.nav.melosys.skjema.extensions.utsendelsePeriode
import no.nav.melosys.skjema.extensions.utsendtArbeidstakerMetadataOrThrow
import no.nav.melosys.skjema.extensions.utsendtArbeidstakerSkjemaDataOrEmpty
import no.nav.melosys.skjema.extensions.utsendtArbeidstakerSkjemaDataOrThrow
import no.nav.melosys.skjema.featuretoggle.ToggleNavn
import no.nav.melosys.skjema.integrasjon.aareg.AaregService
import no.nav.melosys.skjema.integrasjon.ereg.EregService
import no.nav.melosys.skjema.integrasjon.repr.ReprService
import no.nav.melosys.skjema.repository.InnsendingRepository
import no.nav.melosys.skjema.repository.SkjemaRepository
import no.nav.melosys.skjema.service.skjemadefinisjon.SkjemaDefinisjonService
import no.nav.melosys.skjema.sikkerhet.context.SubjectHandler
import no.nav.melosys.skjema.types.InnsendtSkjemaResponse
import no.nav.melosys.skjema.types.SkjemaInnsendtKvittering
import no.nav.melosys.skjema.types.SkjemaType
import no.nav.melosys.skjema.types.common.SkjemaStatus
import no.nav.melosys.skjema.types.common.Språk
import no.nav.melosys.skjema.types.felles.OrganisasjonMedJuridiskEnhetDto
import no.nav.melosys.skjema.types.felles.PeriodeDto
import no.nav.melosys.skjema.types.felles.TilleggsopplysningerDto
import no.nav.melosys.skjema.types.felles.VedleggValgDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.*
import no.nav.melosys.skjema.validators.FELT_ER_PAAKREVD
import no.nav.melosys.skjema.validators.UtsendtArbeidstakerFlyt
import no.nav.melosys.skjema.validators.UtsendtArbeidstakerSkjemaDataValidator
import no.nav.melosys.skjema.validators.ValidationException
import no.nav.melosys.skjema.validators.Violation
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

private val log = KotlinLogging.logger { }

/**
 * Service for håndtering av Utsendt Arbeidstaker søknader.
 * Inneholder all forretningslogikk for opprettelse, henting og tilgangskontroll.
 */
@Service
class UtsendtArbeidstakerService(
    private val skjemaRepository: SkjemaRepository,
    private val innsendingRepository: InnsendingRepository,
    private val representasjonValidator: UtsendtArbeidstakerRepresentasjonValidator,
    private val altinnService: AltinnService,
    private val reprService: ReprService,
    private val eregService: EregService,
    private val aaregService: AaregService,
    private val skjemaKoblingService: UtsendtArbeidstakerSkjemaKoblingService,
    private val subjectHandler: SubjectHandler,
    private val innsendingService: InnsendingService,
    private val skjemaDataValidator: UtsendtArbeidstakerSkjemaDataValidator,
    private val eventPublisher: ApplicationEventPublisher,
    private val referanseIdGenerator: ReferanseIdGenerator,
    private val skjemaDefinisjonService: SkjemaDefinisjonService,
    @param:Lazy private val vedleggService: VedleggService,
    private val unleash: Unleash,
) {

    /**
     * Oppretter en ny Utsendt Arbeidstaker søknad med forhåndsvalgt kontekst.
     *
     * Validerer all input basert på representasjonstype før opprettelse.
     *
     * @param request Forespørsel med representasjonskontekst
     * @return Response med skjema-ID og status
     * @throws IllegalArgumentException hvis validering feiler
     */
    fun opprettUtsendtArbeidstakerSoknad(request: OpprettUtsendtArbeidstakerSoknadRequest): OpprettUtsendtArbeidstakerSoknadResponse {
        val innloggetBrukerFnr = subjectHandler.getUserID()
        log.info { "Oppretter Utsendt Arbeidstaker søknad for representasjonstype: ${request.representasjonstype}" }

        val prefyllKilde = request.prefyllFraSkjemaId?.let {
            finnEgenInnsendtArbeidsgiversDel(it, request.representasjonstype.tilSkjemadel(), request.arbeidsgiver.orgnr, innloggetBrukerFnr)
        }

        val arbeidstakerNavn = representasjonValidator.validerOpprettelse(request, innloggetBrukerFnr, prefyllKilde)

        val organisasjonMedJuridiskEnhet = eregService.hentOrganisasjonMedJuridiskEnhet(request.arbeidsgiver.orgnr)
        log.info { "Hentet juridisk enhet ${organisasjonMedJuridiskEnhet.juridiskEnhet.orgnr.take(3)}*** for org ${request.arbeidsgiver.orgnr.take(3)}***" }

        val skjemaDefinisjonVersjon = skjemaDefinisjonService.hentAktivVersjon(SkjemaType.UTSENDT_ARBEIDSTAKER)
        val metadata = byggMetadata(request, innloggetBrukerFnr, organisasjonMedJuridiskEnhet, arbeidstakerNavn)

        val skjema = when (request.representasjonstype) {
            Representasjonstype.DEG_SELV -> {
                // Arbeidstaker fyller ut for seg selv
                Skjema(
                    status = SkjemaStatus.UTKAST,
                    fnr = innloggetBrukerFnr,
                    orgnr = request.arbeidsgiver.orgnr,
                    metadata = metadata,
                    opprettetVia = request.opprettetVia,
                    skjemaDefinisjonVersjon = skjemaDefinisjonVersjon,
                    opprettetAv = innloggetBrukerFnr,
                    endretAv = innloggetBrukerFnr
                )
            }

            Representasjonstype.ARBEIDSGIVER,
            Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT,
            Representasjonstype.RADGIVER,
            Representasjonstype.RADGIVER_MED_FULLMAKT -> {
                // Arbeidsgiver eller rådgiver fyller ut på vegne av arbeidstaker
                Skjema(
                    status = SkjemaStatus.UTKAST,
                    orgnr = request.arbeidsgiver.orgnr,
                    fnr = request.arbeidstaker.fnr,
                    metadata = metadata,
                    opprettetVia = request.opprettetVia,
                    skjemaDefinisjonVersjon = skjemaDefinisjonVersjon,
                    opprettetAv = innloggetBrukerFnr,
                    endretAv = innloggetBrukerFnr
                )
            }

            Representasjonstype.ANNEN_PERSON -> {
                // Fullmektig fyller ut på vegne av arbeidstaker
                Skjema(
                    status = SkjemaStatus.UTKAST,
                    fnr = request.arbeidstaker.fnr,
                    orgnr = request.arbeidsgiver.orgnr,
                    metadata = metadata,
                    opprettetVia = request.opprettetVia,
                    skjemaDefinisjonVersjon = skjemaDefinisjonVersjon,
                    opprettetAv = innloggetBrukerFnr,
                    endretAv = innloggetBrukerFnr
                )
            }
        }

        prefyllKilde?.let { prefyllFraMotpartsDel(skjema, it) }

        val savedSkjema = skjemaRepository.save(skjema)
        log.info { "Opprettet Utsendt Arbeidstaker søknad med id: ${savedSkjema.id}, representasjonstype: ${request.representasjonstype}" }

        return OpprettUtsendtArbeidstakerSoknadResponse(
            id = savedSkjema.id ?: throw IllegalStateException("Skjema ID var null etter lagring"),
            status = savedSkjema.status
        )
    }

    /**
     * Finner arbeidsgiver-delen et arbeidstaker-utkast forhåndsutfylles fra (motpart-CTA). Kilden må være
     * innlogget brukers egen innsendte arbeidsgiver-del under samme juridiske enhet; alt annet ignoreres slik at
     * opprettelsen aldri feiler på en ugyldig kilde.
     */
    private fun finnEgenInnsendtArbeidsgiversDel(
        kildeId: UUID,
        skjemadel: Skjemadel,
        arbeidsgiverOrgnr: String,
        innloggetBrukerFnr: String
    ): Skjema? {
        if (skjemadel != Skjemadel.ARBEIDSTAKERS_DEL) {
            log.warn { "Prefyll fra skjema $kildeId ignorert: gjelder kun arbeidstakers del" }
            return null
        }

        val kilde = skjemaRepository.findById(kildeId).orElse(null)
        val kildeMetadata = kilde?.metadata as? UtsendtArbeidstakerMetadata
        if (kilde == null
            || kilde.fnr != innloggetBrukerFnr
            || kilde.status != SkjemaStatus.SENDT
            || kildeMetadata?.skjemadel != Skjemadel.ARBEIDSGIVERS_DEL
            || kildeMetadata.juridiskEnhetOrgnr != eregService.hentOrganisasjonMedJuridiskEnhet(arbeidsgiverOrgnr).juridiskEnhet.orgnr
        ) {
            log.warn { "Prefyll fra skjema $kildeId ignorert: ikke en innsendt arbeidsgiver-del for innlogget bruker og samme arbeidsgiver" }
            return null
        }
        return kilde
    }

    /**
     * Forhåndsutfyller land og utsendingsperiode i et arbeidstaker-utkast fra arbeidsgiver-delen funnet av
     * [finnEgenInnsendtArbeidsgiversDel]. Verdiene er kun startverdier og kan fritt overskrives i utfyllingen.
     * Siden perioden settes her, slås arbeidsforholdet opp i AAREG på samme måte som når periodesteget lagres.
     */
    private fun prefyllFraMotpartsDel(skjema: Skjema, kilde: Skjema) {
        val utsendingsperiodeOgLand = (kilde.data as? UtsendtArbeidstakerSkjemaData)?.utsendingsperiodeOgLand
        if (utsendingsperiodeOgLand == null) {
            log.info { "Prefyll fra skjema ${kilde.id} hoppet over: kilden mangler utsendingsperiode og land" }
            return
        }

        skjema.data = UtsendtArbeidstakerArbeidstakersSkjemaDataDto(utsendingsperiodeOgLand = utsendingsperiodeOgLand)
        skjema.prefyltFraSkjemaId = kilde.id
        oppdaterAaregStatus(skjema)
    }

    /**
     * Legger ved motpartens oppgitte land og periode fra arbeidsgiver-delen utkastet ble
     * forhåndsutfylt fra, slik at frontend kan vise dem selv etter at bruker har endret verdiene.
     */
    private fun medMotpartensOppgitteVerdier(dto: UtsendtArbeidstakerSkjemaDto, skjema: Skjema): UtsendtArbeidstakerSkjemaDto {
        val kildeId = skjema.prefyltFraSkjemaId ?: return dto
        val motpartensVerdier = skjemaRepository.findById(kildeId).orElse(null)
            ?.let { (it.data as? UtsendtArbeidstakerSkjemaData)?.utsendingsperiodeOgLand }
            ?: return dto
        return dto.copy(motpartensUtsendingsperiodeOgLand = motpartensVerdier)
    }

    /**
     * Henter et skjema for visning.
     *
     * For UTKAST: krever skrivetilgang og at innlogget bruker er den som starta utkastet.
     * Et utdatert utkast reinitialiseres til aktiv skjemaversjon.
     * For SENDT: lenient kontroll via [validerLesetilgangForSendtSkjema] — fullmektig som har mistet
     * fullmakten men fortsatt har Altinn-tilgang får se skjemaet med arbeidstakers data strippet.
     */
    @Transactional
    fun hentSkjema(skjemaId: UUID, klientVersjon: String?): UtsendtArbeidstakerSkjemaDto {
        val skjema = findByIdOrThrow(skjemaId)
        if (skjema.status == SkjemaStatus.UTKAST) {
            krevSkrivetilgang(skjema)
            krevAktivKlientVersjon(skjema.type, klientVersjon)
            val reinitialisert = oppgraderUtdatertUtkastHvisNødvendig(skjema)
            return medMotpartensOppgitteVerdier(
                skjema.toUtsendtArbeidstakerDto().copy(utkastReinitialisert = reinitialisert),
                skjema
            )
        }

        val dto = skjema.toUtsendtArbeidstakerDto()
        return if (validerLesetilgangForSendtSkjema(skjema) == false) {
            dto.copy(data = stripArbeidstakersData(dto.data))
        } else {
            dto
        }
    }

    /**
     * Sletter et UTKAST permanent (hard delete).
     *
     * Vedlegg-blobbene slettes FØRST, synkront i transaksjonen. Feiler blob-slettingen rulles
     * transaksjonen tilbake og skjema-raden består — ingen foreldreløse blob-filer på avveie (GDPR).
     * DB-cascade fjerner tilhørende vedlegg-/innsending-/fullmakt-rader.
     *
     * @throws NoSuchElementException hvis skjema ikke finnes
     * @throws AccessDeniedException hvis bruker ikke har skrivetilgang
     * @throws SkjemaErIkkeRedigerbartException hvis skjema allerede er sendt inn
     */
    @Transactional
    fun slettUtkast(skjemaId: UUID) {
        val skjema = hentRedigerbartSkjemaUtenVersjonskontroll(skjemaId)

        vedleggService.slettBlobberForSkjema(skjemaId)
        skjemaRepository.delete(skjema)

        log.info { "Utkast slettet: $skjemaId" }
    }


    @Transactional
    fun saveArbeidsgiverensVirksomhetINorge(skjemaId: UUID, klientVersjon: String?, request: ArbeidsgiverensVirksomhetINorgeDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving virksomhet info for skjema: $skjemaId" }
        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)
        val metadata = skjema.utsendtArbeidstakerMetadataOrThrow()
        // Klassifiseringen kommer fra EREG, så et eventuelt brukersvar forkastes før lagring.
        val dataSomSkalLagres = request.copy(erArbeidsgiverenOffentligVirksomhet = null)
        skjemaDataValidator.validate(
            dataSomSkalLagres,
            metadata.erStatligArbeidsgiver,
            metadata.antallAnsatte,
            metadata.erNorskregistrertUtenlandskForetak
        )

        return updateSkjemaData(skjema) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> dto.copy(arbeidsgiverensVirksomhetINorge = dataSomSkalLagres)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(arbeidsgiversData = dto.arbeidsgiversData.copy(
                    arbeidsgiverensVirksomhetINorge = dataSomSkalLagres
                ))
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> error("Kan ikke lagre arbeidsgiverens virksomhet på arbeidstakers skjemadel")
            }
        }
    }

    @Transactional
    fun saveUtenlandsoppdraget(skjemaId: UUID, klientVersjon: String?, request: UtenlandsoppdragetDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving utenlandsoppdrag info for skjema: $skjemaId" }
        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)
        skjemaDataValidator.validate(request, skjema.flyt())

        return updateSkjemaData(skjema) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> dto.copy(utenlandsoppdraget = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(arbeidsgiversData = dto.arbeidsgiversData.copy(
                    utenlandsoppdraget = request
                ))
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> error("Kan ikke lagre utenlandsoppdraget på arbeidstakers skjemadel")
            }
        }
    }

    @Transactional
    fun saveArbeidstakerensLonn(skjemaId: UUID, klientVersjon: String?, request: ArbeidstakerensLonnDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving arbeidstaker lønn info for skjema: $skjemaId" }
        skjemaDataValidator.validate(request)

        return updateSkjemaData(skjemaId, klientVersjon) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> dto.copy(arbeidstakerensLonn = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(arbeidsgiversData = dto.arbeidsgiversData.copy(
                    arbeidstakerensLonn = request
                ))
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> error("Kan ikke lagre arbeidstakerens lønn på arbeidstakers skjemadel")
            }
        }
    }

    @Transactional
    fun saveArbeidsstedIUtlandet(skjemaId: UUID, klientVersjon: String?, request: ArbeidsstedIUtlandetDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving arbeidssted i utlandet info for skjema: $skjemaId" }
        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)
        val utsendelseLand = skjema.utsendtArbeidstakerSkjemaDataOrEmpty().utsendingsperiodeOgLand?.utsendelseLand
        skjemaDataValidator.validate(request, skjema.flyt(), utsendelseLand)

        return updateSkjemaData(skjema) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> dto.copy(arbeidsstedIUtlandet = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(arbeidsgiversData = dto.arbeidsgiversData.copy(
                    arbeidsstedIUtlandet = request
                ))
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> dto.copy(arbeidsstedIUtlandet = request)
            }
        }
    }

    @Transactional
    fun sendInnSkjema(skjemaId: UUID, klientVersjon: String?, sprak: Språk): SkjemaInnsendtKvittering {
        log.info { "Submitting arbeidsgiver skjema: $skjemaId" }
        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)

        // Valider at skjemaet er komplett utfylt med gyldige data
        val skjemaData = skjema.utsendtArbeidstakerSkjemaDataOrThrow()
        val metadata = skjema.utsendtArbeidstakerMetadataOrThrow()
        skjemaDataValidator.validateUtsendtArbeidstakerSkjemaData(
            skjemaData,
            skjema.flyt(),
            metadata.erStatligArbeidsgiver,
            metadata.antallAnsatte,
            metadata.erNorskregistrertUtenlandskForetak
        )
        validerVedleggMotValg(skjemaId, skjemaData.vedlegg)

        // 1. Generer referanseId
        val referanseId = referanseIdGenerator.generer()

        // 2. Sett skjema-status til SENDT
        skjema.status = SkjemaStatus.SENDT
        skjema.endretAv = subjectHandler.getUserID()

        // 3. Lagre skjema
        val savedSkjema = skjemaRepository.save(skjema)

        // 4. Koble med erstatter (forrige versjon) og/eller motpart
        val koblingsResultat = skjemaKoblingService.finnOgKobl(savedSkjema)
        if (koblingsResultat.erstatterSkjemaId != null) {
            log.info { "Skjema $skjemaId erstatter ${koblingsResultat.erstatterSkjemaId}" }
        }
        if (koblingsResultat.kobletSkjemaId != null) {
            log.info { "Skjema $skjemaId koblet med motpart ${koblingsResultat.kobletSkjemaId}" }
        }

        // 5. Opprett innsending-rad med versjon og språk
        innsendingService.opprettInnsending(
            skjema = savedSkjema,
            referanseId = referanseId,
            innsendtSprak = sprak,
            innsenderFnr = subjectHandler.getUserID()
        )

        // 6. Publiser event - async prosessering starter ETTER at transaksjonen er committed
        eventPublisher.publishEvent(InnsendingOpprettetEvent(skjemaId = savedSkjema.id!!))

        log.info { "Skjema $skjemaId sendt inn med versjon=${skjema.skjemaDefinisjonVersjon}, språk=${sprak.kode}, referanseId=$referanseId" }

        // 7. Returner kvittering med referanseId
        return SkjemaInnsendtKvittering(
            skjemaId = savedSkjema.id!!,
            referanseId = referanseId,
            status = savedSkjema.status
        )
    }

    /**
     * Slår opp i AAREG om arbeidstakeren har et ordinært, maritimt eller frilanserarbeidsforhold hos arbeidsgiveren i hele
     * utsendingsperioden, for alle skjemadeler. Kalles når utsendingsperioden settes, så flaggene
     * gjelder perioden som er lagret. Feil fra AAREG gjør at lagringen feiler.
     *
     * For arbeidstakers del hos statlig arbeidsgiver settes også erStatsansatt:
     * ved treff er delen komplett alene og venter ikke på arbeidsgivers del.
     */
    private fun oppdaterAaregStatus(skjema: Skjema) {
        val metadata = skjema.utsendtArbeidstakerMetadataOrThrow()
        val erArbeidstakerdelHosStatligArbeidsgiver =
            metadata.skjemadel == Skjemadel.ARBEIDSTAKERS_DEL && metadata.erStatligArbeidsgiver == true

        val periode = checkNotNull(skjema.utsendelsePeriode()) { "Skjema ${skjema.id} mangler utsendelsesperiode" }
        val harArbeidsforhold = aaregService.harArbeidsforhold(
            fnr = skjema.fnr,
            orgnr = skjema.orgnr,
            juridiskEnhetOrgnr = metadata.juridiskEnhetOrgnr,
            periode = periode
        )

        val oppdatertMetadata = metadata.medHarArbeidsforholdIAareg(harArbeidsforhold)
        skjema.metadata = if (erArbeidstakerdelHosStatligArbeidsgiver) {
            oppdatertMetadata.medErStatsansatt(harArbeidsforhold)
        } else {
            oppdatertMetadata
        }
        // MIDLERTIDIG MELOSYS-7694: oppslaget er alltid aktivt, men svaropprydding krever statsansattflyten.
        if (unleash.isEnabled(ToggleNavn.STATSANSATT_FLYT.navn)) {
            skjema.data = skjema.flyt().fjernSvarUtenforFlyten(skjema.utsendtArbeidstakerSkjemaDataOrEmpty())
        }
    }

    /**
     * Sjekker om arbeidstakeren har et arbeidsforhold i AAREG for en periode som ennå ikke er lagret,
     * så brukeren kan varsles mens perioden fylles ut. Krever samme tilgang som lagring, men lagrer ingenting.
     */
    @Transactional(readOnly = true)
    fun sjekkArbeidsforholdIAareg(skjemaId: UUID, periode: PeriodeDto): AaregSjekkResponse {
        skjemaDataValidator.validate(periode)
        val skjema = krevSkrivetilgang(findByIdOrThrow(skjemaId))
        if (skjema.status != SkjemaStatus.UTKAST) {
            throw SkjemaErIkkeRedigerbartException()
        }
        val harArbeidsforhold = aaregService.harArbeidsforhold(
            fnr = skjema.fnr,
            orgnr = skjema.orgnr,
            juridiskEnhetOrgnr = skjema.utsendtArbeidstakerMetadataOrThrow().juridiskEnhetOrgnr,
            periode = periode
        )
        return AaregSjekkResponse(harArbeidsforhold = harArbeidsforhold)
    }

    private fun Skjema.flyt(): UtsendtArbeidstakerFlyt =
        UtsendtArbeidstakerFlyt.fra(
            utsendtArbeidstakerMetadataOrThrow(),
            prefyltFraSkjemaId,
            unleash.isEnabled(ToggleNavn.STATSANSATT_FLYT.navn),
        )

    fun genererInnsendtKvittering(skjemaId: UUID): SkjemaInnsendtKvittering {
        val skjema = hentSkjemaMedLesetilgang(skjemaId)

        val innsending = innsendingRepository.findBySkjemaId(skjemaId)
            ?: throw NoSuchElementException("Innsending for skjema $skjemaId finnes ikke")

        return SkjemaInnsendtKvittering(
            skjemaId,
            innsending.referanseId,
            skjema.status
        )

    }

    /**
     * Henter en innsendt søknad med skjemadefinisjon for visning.
     *
     * @param skjemaId ID til skjemaet
     * @param sprak Ønsket språk for definisjonen (valgfritt - bruker innsendtSpråk som default)
     * @return Innsendt søknad med data og definisjon
     * @throws IllegalStateException hvis skjema ikke er innsendt
     */
    fun hentInnsendtSkjema(skjemaId: UUID, sprak: Språk?): InnsendtSkjemaResponse {
        val skjema = findByIdOrThrow(skjemaId)

        if (skjema.status != SkjemaStatus.SENDT) {
            throw IllegalStateException("Skjema $skjemaId er ikke innsendt (status: ${skjema.status})")
        }

        val fullmaktAktiv = validerLesetilgangForSendtSkjema(skjema)

        if (fullmaktAktiv == false) {
            log.warn { "Fullmakt tapt for innsendt skjema ${skjema.id}, arbeidstaker-data strippet" }
        }

        val innsending = innsendingRepository.findBySkjemaId(skjemaId)
            ?: throw NoSuchElementException("Innsending for skjema $skjemaId finnes ikke")

        val visSprak = sprak ?: innsending.innsendtSprak
        val definisjon = skjemaDefinisjonService.hent(
            type = skjema.type,
            versjon = innsending.skjemaDefinisjonVersjon,
            språk = visSprak
        )

        val skjemaData = skjema.utsendtArbeidstakerSkjemaDataOrThrow()

        return InnsendtSkjemaResponse(
            skjemaId = skjema.id!!,
            referanseId = innsending.referanseId,
            innsendtDato = skjema.endretDato,
            innsendtSprak = innsending.innsendtSprak,
            dokumentTittel = UtsendtArbeidstakerDokumentTittel.utled(skjemaData, visSprak),
            skjemaDefinisjonVersjon = innsending.skjemaDefinisjonVersjon,
            skjemaData = if (fullmaktAktiv == false) stripArbeidstakersData(skjemaData) else skjemaData,
            definisjon = definisjon,
            fullmaktAktiv = fullmaktAktiv,
            saksnummer = innsending.saksnummer,
            saksstatus = innsending.saksstatus
        )
    }

    /**
     * Henter et Utsendt Arbeidstaker skjema med tilgangskontroll.
     *
     * Validerer at innlogget bruker har tilgang til skjemaet basert på:
     * - Om bruker er arbeidstaker
     * - Om bruker er fullmektig (og har aktiv fullmakt via repr-api)
     * - Om bruker har Altinn-tilgang til arbeidsgiver
     *
     * @param skjemaId ID til skjemaet
     * @return UtsendtArbeidstakerSkjema med type-safe metadata
     * @throws NoSuchElementException hvis skjema ikke finnes
     * @throws AccessDeniedException hvis tilgang nektes
     */
    fun hentSkjemaMedLesetilgang(skjemaId: UUID): Skjema =
        krevLesetilgang(findByIdOrThrow(skjemaId))

    private fun krevLesetilgang(skjema: Skjema): Skjema =
        skjema.takeIf { harInnloggetBrukerLesetilgangTilSkjema(it) }
            ?: throw AccessDeniedException("Innlogget bruker har ikke tilgang til skjema")

    private fun findByIdOrThrow(skjemaId: UUID): Skjema =
        skjemaRepository.findById(skjemaId)
            .orElseThrow { NoSuchElementException("Skjema med id $skjemaId finnes ikke") }

    @Transactional
    fun saveUtsendingsperiodeOgLand(skjemaId: UUID, klientVersjon: String?, request: UtsendingsperiodeOgLandDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving utsendingsperiode og land info for skjema: $skjemaId" }
        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)
        skjemaDataValidator.validate(request, skjema.flyt())

        skjema.data = when (val dto = skjema.utsendtArbeidstakerSkjemaDataOrEmpty()) {
            is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> dto.copy(utsendingsperiodeOgLand = request)
            is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> dto.copy(utsendingsperiodeOgLand = request)
            is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(utsendingsperiodeOgLand = request)
        }
        oppdaterAaregStatus(skjema)
        return skjemaRepository.save(skjema).toUtsendtArbeidstakerDto()
    }

    @Transactional
    fun saveArbeidssituasjon(skjemaId: UUID, klientVersjon: String?, request: ArbeidssituasjonDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving arbeidssituasjon info for skjema: $skjemaId" }
        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)
        skjemaDataValidator.validate(request, skjema.flyt())

        return updateSkjemaData(skjema) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> dto.copy(arbeidssituasjon = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(arbeidstakersData = dto.arbeidstakersData.copy(
                    arbeidssituasjon = request
                ))
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> error("Kan ikke lagre arbeidssituasjon på arbeidsgivers skjemadel")
            }
        }
    }

    @Transactional
    fun saveSkatteforholdOgInntekt(skjemaId: UUID, klientVersjon: String?, request: SkatteforholdOgInntektDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving skatteforhold og inntekt info for skjema: $skjemaId" }
        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)
        skjemaDataValidator.validate(request, skjema.flyt())

        return updateSkjemaData(skjema) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> dto.copy(skatteforholdOgInntekt = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(arbeidstakersData = dto.arbeidstakersData.copy(
                    skatteforholdOgInntekt = request
                ))
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> error("Kan ikke lagre skatteforhold og inntekt på arbeidsgivers skjemadel")
            }
        }
    }

    @Transactional
    fun saveFamiliemedlemmer(skjemaId: UUID, klientVersjon: String?, request: FamiliemedlemmerDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving familiemedlemmer info for skjema: $skjemaId" }

        return updateSkjemaData(skjemaId, klientVersjon) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> dto.copy(familiemedlemmer = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(arbeidstakersData = dto.arbeidstakersData.copy(
                    familiemedlemmer = request
                ))
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> error("Kan ikke lagre familiemedlemmer på arbeidsgivers skjemadel")
            }
        }
    }

    @Transactional
    fun saveTilleggsopplysninger(skjemaId: UUID, klientVersjon: String?, request: TilleggsopplysningerDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving tilleggsopplysninger for skjema: $skjemaId" }
        skjemaDataValidator.validate(request)

        return updateSkjemaData(skjemaId, klientVersjon) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> dto.copy(tilleggsopplysninger = request)
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> dto.copy(tilleggsopplysninger = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(tilleggsopplysninger = request)
            }
        }
    }

    private fun validerVedleggMotValg(skjemaId: UUID, vedlegg: VedleggValgDto?) {
        if (vedlegg == null) return
        val harVedlegg = vedleggService.harVedleggForSkjema(skjemaId)
        if (vedlegg.harAnnenDokumentasjon != harVedlegg) {
            throw ValidationException(listOf(
                Violation(field = "vedlegg", translationKey = FELT_ER_PAAKREVD)
            ))
        }
    }

    @Transactional
    fun saveVedleggValg(skjemaId: UUID, klientVersjon: String?, request: VedleggValgDto): UtsendtArbeidstakerSkjemaDto {
        log.info { "Saving vedlegg-valg for skjema: $skjemaId" }
        skjemaDataValidator.validate(request)

        val skjema = hentRedigerbartSkjema(skjemaId, klientVersjon)

        if (!request.harAnnenDokumentasjon) {
            vedleggService.slettAlleForLåstSkjema(skjemaId)
        }

        return updateSkjemaData(skjema) { dto ->
            when (dto) {
                is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> dto.copy(vedlegg = request)
                is UtsendtArbeidstakerArbeidstakersSkjemaDataDto -> dto.copy(vedlegg = request)
                is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto -> dto.copy(vedlegg = request)
            }
        }
    }

    /**
     * Bygger metadata-objekt med korrekt fullmektig-logikk.
     *
     * fullmektigFnr representerer HVEM som kan fylle ut arbeidstaker-delen på vegne av arbeidstaker.
     * Dette feltet settes kun når det faktisk ER en fullmektig som kan representere arbeidstaker:
     *
     * - DEG_SELV: Ingen fullmektig (null)
     *   → Arbeidstaker er innlogget bruker og fyller selv, trenger ikke fullmakt
     *
     * - ANNEN_PERSON: Innlogget bruker er fullmektig (innloggetBrukerFnr)
     *   → Advokat/fullmektig representerer arbeidstaker, validert via repr-api
     *
     * - ARBEIDSGIVER/RADGIVER med harFullmakt=true: Innlogget bruker er fullmektig (innloggetBrukerFnr)
     *   → HR-person/konsulent har fått fullmakt fra arbeidstaker (validert via repr-api)
     *   → Kan fylle både arbeidsgiver-del OG arbeidstaker-del
     *
     * - ARBEIDSGIVER/RADGIVER med harFullmakt=false: Ingen fullmektig (null)
     *   → Arbeidsgiver/rådgiver fyller kun sin egen del
     *   → Arbeidstaker må selv fylle sin del (validert at person finnes i PDL)
     *
     * @param request Opprettelsesforespørselen
     * @param innloggetBrukerFnr FNR til innlogget bruker
     * @param organisasjonMedJuridiskEnhet Organisasjon og juridisk enhet fra EREG - juridisk enhets orgnr brukes for kobling av separate søknader
     */
    private fun byggMetadata(
        request: OpprettUtsendtArbeidstakerSoknadRequest,
        innloggetBrukerFnr: String,
        organisasjonMedJuridiskEnhet: OrganisasjonMedJuridiskEnhetDto,
        arbeidstakerNavn: String
    ): UtsendtArbeidstakerMetadata {
        val skjemadel = request.representasjonstype.tilSkjemadel()
        val juridiskEnhetOrgnr = organisasjonMedJuridiskEnhet.juridiskEnhet.orgnr
        val erStatligArbeidsgiver = organisasjonMedJuridiskEnhet.erStatligArbeidsgiver
        val antallAnsatte = organisasjonMedJuridiskEnhet.antallAnsatte
        val erNorskregistrertUtenlandskForetak = organisasjonMedJuridiskEnhet.erNorskregistrertUtenlandskForetak

        return when (request.representasjonstype) {
            Representasjonstype.DEG_SELV -> DegSelvMetadata(
                skjemadel = skjemadel,
                arbeidsgiverNavn = request.arbeidsgiver.navn,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                erStatligArbeidsgiver = erStatligArbeidsgiver,
                antallAnsatte = antallAnsatte,
                erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak,
                arbeidstakerNavn = arbeidstakerNavn
            )
            Representasjonstype.ARBEIDSGIVER -> ArbeidsgiverMetadata(
                skjemadel = skjemadel,
                arbeidsgiverNavn = request.arbeidsgiver.navn,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                erStatligArbeidsgiver = erStatligArbeidsgiver,
                antallAnsatte = antallAnsatte,
                erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak,
                arbeidstakerNavn = arbeidstakerNavn
            )
            Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT -> ArbeidsgiverMedFullmaktMetadata(
                skjemadel = skjemadel,
                arbeidsgiverNavn = request.arbeidsgiver.navn,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                erStatligArbeidsgiver = erStatligArbeidsgiver,
                antallAnsatte = antallAnsatte,
                erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak,
                fullmektigFnr = innloggetBrukerFnr,
                arbeidstakerNavn = arbeidstakerNavn
            )
            Representasjonstype.RADGIVER -> {
                val radgiverfirmaInfo = request.radgiverfirma
                    ?: throw IllegalArgumentException("radgiverfirma er påkrevd for RADGIVER")
                RadgiverMetadata(
                    skjemadel = skjemadel,
                    arbeidsgiverNavn = request.arbeidsgiver.navn,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                    erStatligArbeidsgiver = erStatligArbeidsgiver,
                    antallAnsatte = antallAnsatte,
                    erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak,
                    arbeidstakerNavn = arbeidstakerNavn,
                    radgiverfirma = RadgiverfirmaInfo(orgnr = radgiverfirmaInfo.orgnr, navn = radgiverfirmaInfo.navn)
                )
            }
            Representasjonstype.RADGIVER_MED_FULLMAKT -> {
                val radgiverfirmaInfo = request.radgiverfirma
                    ?: throw IllegalArgumentException("radgiverfirma er påkrevd for RADGIVER_MED_FULLMAKT")
                RadgiverMedFullmaktMetadata(
                    skjemadel = skjemadel,
                    arbeidsgiverNavn = request.arbeidsgiver.navn,
                    juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                    erStatligArbeidsgiver = erStatligArbeidsgiver,
                    antallAnsatte = antallAnsatte,
                    erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak,
                    fullmektigFnr = innloggetBrukerFnr,
                    arbeidstakerNavn = arbeidstakerNavn,
                    radgiverfirma = RadgiverfirmaInfo(orgnr = radgiverfirmaInfo.orgnr, navn = radgiverfirmaInfo.navn)
                )
            }
            Representasjonstype.ANNEN_PERSON -> AnnenPersonMetadata(
                skjemadel = skjemadel,
                arbeidsgiverNavn = request.arbeidsgiver.navn,
                juridiskEnhetOrgnr = juridiskEnhetOrgnr,
                erStatligArbeidsgiver = erStatligArbeidsgiver,
                antallAnsatte = antallAnsatte,
                erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak,
                fullmektigFnr = innloggetBrukerFnr,
                arbeidstakerNavn = arbeidstakerNavn
            )
        }
    }



    /**
     * Sjekker tilgang og om fullmakt er aktiv for innsendte skjemaer.
     *
     * Returverdien styrer om arbeidstakers data skal strippes hos kalleren:
     * - `null` = strippes ikke (ikke _MED_FULLMAKT, eller bruker er arbeidstakeren selv)
     * - `true` = strippes ikke (aktiv fullmakt)
     * - `false` = strippes (fullmakt tapt, men Altinn-fallback ga tilgang)
     *
     * Kaster AccessDeniedException hvis bruker ikke har tilgang i det hele tatt.
     * For ANNEN_PERSON uten fullmakt: kaster AccessDeniedException (ingen fallback).
     */
    private fun validerLesetilgangForSendtSkjema(skjema: Skjema): Boolean? {
        val currentUser = subjectHandler.getUserID()

        if (skjema.fnr == currentUser) {
            return null
        }

        val skjemaMetadata = skjema.utsendtArbeidstakerMetadataOrThrow()

        return when (skjemaMetadata.representasjonstype) {
            Representasjonstype.DEG_SELV ->
                throw AccessDeniedException("Innlogget bruker har ikke tilgang til skjema")

            Representasjonstype.ARBEIDSGIVER,
            Representasjonstype.RADGIVER -> {
                if (altinnService.harBrukerTilgang(skjema.orgnr)) null
                else throw AccessDeniedException("Innlogget bruker har ikke tilgang til skjema")
            }

            Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT,
            Representasjonstype.RADGIVER_MED_FULLMAKT -> {
                if (reprService.harLeserettigheterForMedlemskap(skjema.fnr)) {
                    true
                } else if (altinnService.harBrukerTilgang(skjema.orgnr)) {
                    false
                } else {
                    throw AccessDeniedException("Innlogget bruker har ikke tilgang til skjema")
                }
            }

            Representasjonstype.ANNEN_PERSON -> {
                val metadata = skjemaMetadata as AnnenPersonMetadata
                if (metadata.fullmektigFnr == currentUser &&
                    reprService.harLeserettigheterForMedlemskap(skjema.fnr)
                ) {
                    true
                } else {
                    throw AccessDeniedException("Innlogget bruker har ikke tilgang til skjema")
                }
            }
        }
    }

    private fun stripArbeidstakersData(skjemaData: UtsendtArbeidstakerSkjemaData): UtsendtArbeidstakerSkjemaData {
        return when (skjemaData) {
            is UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto ->
                skjemaData.copy(arbeidstakersData = UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto.ArbeidstakersData())
            is UtsendtArbeidstakerArbeidstakersSkjemaDataDto ->
                UtsendtArbeidstakerArbeidstakersSkjemaDataDto()
            is UtsendtArbeidstakerArbeidsgiversSkjemaDataDto -> skjemaData
        }
    }

    /**
     * Validerer at innlogget bruker har tilgang til skjemaet.
     *
     * For UTKAST: kun den som starta utkastet (opprettetAv-match) i tillegg til rollesjekk —
     * utkast er personlig og deles ikke mellom brukere med samme rolle.
     *
     * For andre statuser: arbeidstaker selv (fnr-match) eller rollesjekk
     * (fullmektig med aktiv fullmakt, eller Altinn-tilgang til arbeidsgiver).
     *
     * VIKTIG: Fullmakt verifiseres ALLTID mot repr-api for å sikre at den fortsatt er aktiv.
     */
    private fun harInnloggetBrukerLesetilgangTilSkjema(skjema: Skjema): Boolean {
        val currentUser = subjectHandler.getUserID()

        if (skjema.status == SkjemaStatus.UTKAST && skjema.opprettetAv != currentUser) {
            return false
        }

        if (skjema.fnr == currentUser) {
            return true
        }

        val skjemaMetadata = skjema.utsendtArbeidstakerMetadataOrThrow()

        return when(skjemaMetadata.representasjonstype){
            Representasjonstype.DEG_SELV -> false

            Representasjonstype.ARBEIDSGIVER,
            Representasjonstype.RADGIVER -> {
                altinnService.harBrukerTilgang(skjema.orgnr)
            }

            Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT -> {
                val metadata = skjemaMetadata as ArbeidsgiverMedFullmaktMetadata
                metadata.fullmektigFnr == currentUser && reprService.harSkriverettigheterForMedlemskap(skjema.fnr)
            }

            Representasjonstype.RADGIVER_MED_FULLMAKT -> {
                val metadata = skjemaMetadata as RadgiverMedFullmaktMetadata
                metadata.fullmektigFnr == currentUser && reprService.harSkriverettigheterForMedlemskap(skjema.fnr)
            }

            Representasjonstype.ANNEN_PERSON -> {
                val annenPersonMetadata = skjemaMetadata as AnnenPersonMetadata
                annenPersonMetadata.fullmektigFnr == currentUser && reprService.harSkriverettigheterForMedlemskap(skjema.fnr)
            }
        }
    }

    private fun updateSkjemaData(
        skjemaId: UUID,
        klientVersjon: String?,
        updateFunction: (UtsendtArbeidstakerSkjemaData) -> UtsendtArbeidstakerSkjemaData
    ): UtsendtArbeidstakerSkjemaDto =
        updateSkjemaData(hentRedigerbartSkjema(skjemaId, klientVersjon), updateFunction)

    private fun updateSkjemaData(
        skjema: Skjema,
        updateFunction: (UtsendtArbeidstakerSkjemaData) -> UtsendtArbeidstakerSkjemaData
    ): UtsendtArbeidstakerSkjemaDto {
        skjema.data = updateFunction(skjema.utsendtArbeidstakerSkjemaDataOrEmpty())
        return skjemaRepository.save(skjema).toUtsendtArbeidstakerDto()
    }

    /** Reinitialisering sletter svar og vedlegg, så en utdatert klient får ikke utløse den. */
    private fun krevAktivKlientVersjon(type: SkjemaType, klientVersjon: String?) {
        val aktivVersjon = skjemaDefinisjonService.hentAktivVersjon(type)
        if (klientVersjon != aktivVersjon) {
            throw UtdatertSkjemaDefinisjonVersjonException(
                klientVersjon = klientVersjon,
                aktivVersjon = aktivVersjon
            )
        }
    }

    fun hentRedigerbartSkjema(skjemaId: UUID, klientVersjon: String?): Skjema {
        val skjema = hentRedigerbartSkjemaUtenVersjonskontroll(skjemaId)
        val aktivVersjon = skjemaDefinisjonService.hentAktivVersjon(skjema.type)
        if (klientVersjon != skjema.skjemaDefinisjonVersjon || skjema.skjemaDefinisjonVersjon != aktivVersjon) {
            throw UtdatertSkjemaDefinisjonVersjonException(
                klientVersjon = klientVersjon,
                utkastVersjon = skjema.skjemaDefinisjonVersjon,
                aktivVersjon = aktivVersjon
            )
        }
        return skjema
    }

    private fun hentRedigerbartSkjemaUtenVersjonskontroll(skjemaId: UUID): Skjema {
        val skjema = krevSkrivetilgang(findByIdForUpdateOrThrow(skjemaId))
        if (skjema.status != SkjemaStatus.UTKAST) {
            throw SkjemaErIkkeRedigerbartException()
        }
        return skjema
    }

    private fun findByIdForUpdateOrThrow(skjemaId: UUID): Skjema =
        skjemaRepository.findByIdForUpdate(skjemaId)
            ?: throw NoSuchElementException("Skjema med id $skjemaId finnes ikke")

    private fun oppgraderUtdatertUtkastHvisNødvendig(skjema: Skjema): Boolean {
        val aktivVersjon = skjemaDefinisjonService.hentAktivVersjon(skjema.type)
        if (skjema.skjemaDefinisjonVersjon == aktivVersjon) return false
        // Låses først her: to faner på samme utdaterte utkast gir bare en gjentatt, identisk reinitialisering.
        findByIdForUpdateOrThrow(skjema.id!!)

        val organisasjon = eregService.hentOrganisasjonMedJuridiskEnhet(skjema.orgnr)
        val metadata = skjema.utsendtArbeidstakerMetadataOrThrow()
        // prefyltFraSkjemaId beholdes, så varselet om avvikende periode og land virker etter ny utfylling.
        skjema.data = null
        skjema.metadata = metadata.medOppdaterteRegisterdata(
            arbeidsgiverNavn = organisasjon.organisasjon.navn,
            juridiskEnhetOrgnr = organisasjon.juridiskEnhet.orgnr,
            erStatligArbeidsgiver = organisasjon.erStatligArbeidsgiver,
            antallAnsatte = organisasjon.antallAnsatte,
            erNorskregistrertUtenlandskForetak = organisasjon.erNorskregistrertUtenlandskForetak
        )
        vedleggService.slettAlleForLåstSkjema(skjema.id!!)
        skjema.prefyltFraSkjemaId
            ?.let { finnEgenInnsendtArbeidsgiversDel(it, metadata.skjemadel, skjema.orgnr, subjectHandler.getUserID()) }
            ?.let { prefyllFraMotpartsDel(skjema, it) }
        skjema.skjemaDefinisjonVersjon = aktivVersjon
        skjema.endretAv = subjectHandler.getUserID()
        skjemaRepository.save(skjema)
        log.info { "Utdatert utkast ${skjema.id} reinitialisert til skjemaversjon $aktivVersjon" }
        return true
    }

    private fun UtsendtArbeidstakerMetadata.medOppdaterteRegisterdata(
        arbeidsgiverNavn: String,
        juridiskEnhetOrgnr: String,
        erStatligArbeidsgiver: Boolean?,
        antallAnsatte: Int,
        erNorskregistrertUtenlandskForetak: Boolean
    ): UtsendtArbeidstakerMetadata = when (this) {
        is DegSelvMetadata -> copy(
            arbeidsgiverNavn = arbeidsgiverNavn,
            juridiskEnhetOrgnr = juridiskEnhetOrgnr,
            erStatligArbeidsgiver = erStatligArbeidsgiver,
            erStatsansatt = null,
            harArbeidsforholdIAareg = null,
            antallAnsatte = antallAnsatte,
            erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak
        )
        is ArbeidsgiverMetadata -> copy(
            arbeidsgiverNavn = arbeidsgiverNavn,
            juridiskEnhetOrgnr = juridiskEnhetOrgnr,
            erStatligArbeidsgiver = erStatligArbeidsgiver,
            erStatsansatt = null,
            harArbeidsforholdIAareg = null,
            antallAnsatte = antallAnsatte,
            erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak
        )
        is ArbeidsgiverMedFullmaktMetadata -> copy(
            arbeidsgiverNavn = arbeidsgiverNavn,
            juridiskEnhetOrgnr = juridiskEnhetOrgnr,
            erStatligArbeidsgiver = erStatligArbeidsgiver,
            erStatsansatt = null,
            harArbeidsforholdIAareg = null,
            antallAnsatte = antallAnsatte,
            erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak
        )
        is RadgiverMetadata -> copy(
            arbeidsgiverNavn = arbeidsgiverNavn,
            juridiskEnhetOrgnr = juridiskEnhetOrgnr,
            erStatligArbeidsgiver = erStatligArbeidsgiver,
            erStatsansatt = null,
            harArbeidsforholdIAareg = null,
            antallAnsatte = antallAnsatte,
            erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak
        )
        is RadgiverMedFullmaktMetadata -> copy(
            arbeidsgiverNavn = arbeidsgiverNavn,
            juridiskEnhetOrgnr = juridiskEnhetOrgnr,
            erStatligArbeidsgiver = erStatligArbeidsgiver,
            erStatsansatt = null,
            harArbeidsforholdIAareg = null,
            antallAnsatte = antallAnsatte,
            erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak
        )
        is AnnenPersonMetadata -> copy(
            arbeidsgiverNavn = arbeidsgiverNavn,
            juridiskEnhetOrgnr = juridiskEnhetOrgnr,
            erStatligArbeidsgiver = erStatligArbeidsgiver,
            erStatsansatt = null,
            harArbeidsforholdIAareg = null,
            antallAnsatte = antallAnsatte,
            erNorskregistrertUtenlandskForetak = erNorskregistrertUtenlandskForetak
        )
    }

    /**
     * Verifiserer at innlogget bruker har skrivetilgang til skjemaet.
     *
     * Krever at brukeren har riktig rolle:
     * - DEG_SELV: Kun arbeidstaker selv (fnr-match)
     * - ARBEIDSGIVER/RADGIVER: Kun via Altinn-tilgang til organisasjonen
     * - *_MED_FULLMAKT/ANNEN_PERSON: Kun fullmektig med aktiv fullmakt
     *
     * I tillegg for UTKAST: kun den som starta utkastet kan redigere — utkast er personlig
     * og kan ikke overtas av andre brukere selv om de har samme rolle.
     */
    private fun krevSkrivetilgang(skjema: Skjema): Skjema {
        val currentUser = subjectHandler.getUserID()

        if (skjema.status == SkjemaStatus.UTKAST && skjema.opprettetAv != currentUser) {
            throw AccessDeniedException("Innlogget bruker har ikke skrivetilgang til skjema")
        }

        val skjemaMetadata = skjema.utsendtArbeidstakerMetadataOrThrow()
        val harRolle = when (skjemaMetadata.representasjonstype) {
            Representasjonstype.DEG_SELV -> skjema.fnr == currentUser

            Representasjonstype.ARBEIDSGIVER,
            Representasjonstype.RADGIVER -> altinnService.harBrukerTilgang(skjema.orgnr)

            Representasjonstype.ARBEIDSGIVER_MED_FULLMAKT -> {
                val metadata = skjemaMetadata as ArbeidsgiverMedFullmaktMetadata
                metadata.fullmektigFnr == currentUser && reprService.harSkriverettigheterForMedlemskap(skjema.fnr)
            }

            Representasjonstype.RADGIVER_MED_FULLMAKT -> {
                val metadata = skjemaMetadata as RadgiverMedFullmaktMetadata
                metadata.fullmektigFnr == currentUser && reprService.harSkriverettigheterForMedlemskap(skjema.fnr)
            }

            Representasjonstype.ANNEN_PERSON -> {
                val metadata = skjemaMetadata as AnnenPersonMetadata
                metadata.fullmektigFnr == currentUser && reprService.harSkriverettigheterForMedlemskap(skjema.fnr)
            }
        }

        if (!harRolle) {
            throw AccessDeniedException("Innlogget bruker har ikke skrivetilgang til skjema")
        }

        return skjema
    }



}

