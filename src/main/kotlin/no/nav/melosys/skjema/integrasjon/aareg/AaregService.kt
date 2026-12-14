package no.nav.melosys.skjema.integrasjon.aareg

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.melosys.skjema.integrasjon.aareg.dto.Arbeidsforhold
import no.nav.melosys.skjema.types.felles.PeriodeDto
import java.time.LocalDate
import org.springframework.stereotype.Service

private val log = KotlinLogging.logger { }

@Service
class AaregService(
    private val aaregClient: AaregClient
) {

    /**
     * Om arbeidstakeren har et ordinært, maritimt eller frilanserarbeidsforhold hos arbeidsgiveren som er, eller
     * har vært, aktivt gjennom hele [periode]. Arbeidsforholdet matcher når arbeidsgiveren er [orgnr] (oppgitt i søknaden)
     * eller når opplysningspliktig er [juridiskEnhetOrgnr]. Et arbeidsforhold uten sluttdato er aktivt.
     */
    fun harArbeidsforhold(fnr: String, orgnr: String, juridiskEnhetOrgnr: String, periode: PeriodeDto): Boolean {
        val arbeidsforhold = aaregClient.hentArbeidsforhold(fnr)
        val treff = arbeidsforhold.filter {
            it.erAnsettelse() && it.gjelder(orgnr, juridiskEnhetOrgnr) && it.dekker(periode)
        }
        log.info {
            "AAREG: ${arbeidsforhold.size} arbeidsforhold (${arbeidsforhold.typer()}), " +
                "treff hos arbeidsgiver i perioden: ${treff.isNotEmpty()} (${treff.typer()})"
        }
        return treff.isNotEmpty()
    }

    /**
     * Organisasjonsnummeret til arbeidsstedet (underenheten) for hvert ordinære, maritime eller
     * frilanserarbeidsforhold som er aktivt i dag eller starter i fremtiden, uten duplikater.
     * Avsluttede arbeidsforhold, arbeidsforhold uten ansettelsesperiode og arbeidssteder som er personer er ikke med.
     */
    fun hentArbeidsstederForAktiveOgFremtidigeArbeidsforhold(fnr: String): List<String> {
        val iDag = LocalDate.now()
        val orgnumre = aaregClient.hentArbeidsforhold(fnr)
            .filter { it.erAktivEllerFremtidigAnsettelse(iDag) }
            .mapNotNull { it.arbeidssted?.organisasjonsnummer() }
            .distinct()
        log.info { "AAREG: ${orgnumre.size} arbeidssteder med aktive eller fremtidige arbeidsforhold" }
        return orgnumre
    }

    private fun Arbeidsforhold.erAnsettelse(): Boolean = type?.kode in ANSATTE_ARBEIDSFORHOLDTYPER

    private fun Arbeidsforhold.erAktivEllerFremtidigAnsettelse(iDag: LocalDate): Boolean {
        if (!erAnsettelse()) return false

        val periode = ansettelsesperiode ?: return false
        val sluttdato = periode.sluttdato ?: return true
        return !sluttdato.isBefore(iDag)
    }

    private fun List<Arbeidsforhold>.typer(): Map<String?, Int> = groupingBy { it.type?.kode }.eachCount()

    private fun Arbeidsforhold.gjelder(orgnr: String, juridiskEnhetOrgnr: String): Boolean =
        arbeidssted?.organisasjonsnummer() == orgnr || opplysningspliktig?.organisasjonsnummer() == juridiskEnhetOrgnr

    private fun Arbeidsforhold.dekker(periode: PeriodeDto): Boolean {
        val ansatt = ansettelsesperiode ?: return false
        return (ansatt.startdato == null || !ansatt.startdato.isAfter(periode.fraDato)) &&
            (ansatt.sluttdato == null || !ansatt.sluttdato.isBefore(periode.tilDato))
    }
}
