package no.nav.melosys.skjema.integrasjon.ereg

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.melosys.skjema.integrasjon.ereg.dto.BestaarAvOrganisasjonsledd
import no.nav.melosys.skjema.integrasjon.ereg.dto.DriverVirksomhet
import no.nav.melosys.skjema.integrasjon.ereg.dto.Gyldighetsperiode
import no.nav.melosys.skjema.integrasjon.ereg.dto.JuridiskEnhet
import no.nav.melosys.skjema.integrasjon.ereg.dto.Organisasjon
import no.nav.melosys.skjema.integrasjon.ereg.dto.Organisasjonsledd
import no.nav.melosys.skjema.integrasjon.ereg.dto.Virksomhet
import no.nav.melosys.skjema.integrasjon.ereg.dto.finnJuridiskEnhetOrganisasjonsnummer
import no.nav.melosys.skjema.integrasjon.ereg.dto.toSimpleOrganisasjonDto
import no.nav.melosys.skjema.integrasjon.ereg.exception.OrganisasjonEksistererIkkeException
import no.nav.melosys.skjema.types.felles.OrganisasjonMedJuridiskEnhetDto
import no.nav.melosys.skjema.types.felles.SimpleOrganisasjonDto
import java.time.LocalDate
import org.springframework.stereotype.Service

private val log = KotlinLogging.logger { }

@Service
class EregService(
    private val eregClient: EregClient
) {

    /**
     * Henter organisasjon fra EREG uten hierarki.
     *
     * @param orgnummer 9-sifret organisasjonsnummer
     * @return Organisasjon
     */
    fun hentOrganisasjon(orgnummer: String): SimpleOrganisasjonDto {
        log.info { "Henter organisasjon fra EREG (uten hierarki): ${orgnummer.take(3)}***" }
        return eregClient.hentOrganisasjon(orgnummer, inkluderHierarki = false).toSimpleOrganisasjonDto()
    }

    /**
     * Henter organisasjon med juridisk enhet fra EREG.
     *
     * @param orgnummer 9-sifret organisasjonsnummer
     * @return Organisasjon med juridisk enhet
     */
    fun hentOrganisasjonMedJuridiskEnhet(orgnummer: String): OrganisasjonMedJuridiskEnhetDto {
        log.info { "Henter organisasjon fra EREG: ${orgnummer.take(3)}***" }

        val organisasjon = eregClient.hentOrganisasjon(orgnummer, inkluderHierarki = true)
        val juridiskEnhet = hentJuridiskEnhetForOrganisasjon(organisasjon)

        return OrganisasjonMedJuridiskEnhetDto(
            organisasjon = organisasjon.toSimpleOrganisasjonDto(),
            juridiskEnhet = juridiskEnhet.toSimpleOrganisasjonDto(),
            erUnderenhet = organisasjon is Virksomhet,
            erStatligArbeidsgiver = juridiskEnhet.erStatligArbeidsgiver(),
            erNorskregistrertUtenlandskForetak = juridiskEnhet.erNorskregistrertUtenlandskForetak(),
            antallAnsatte = juridiskEnhet.antallAnsatte()
        )
    }

    /**
     * Henter de gjeldende underenhetene (virksomhetene) som ligger under en juridisk enhet eller et
     * organisasjonsledd, også via organisasjonsledd lenger ned i hierarkiet. En underenhet har ingen
     * underenheter, så da er listen tom.
     *
     * @param orgnummer 9-sifret organisasjonsnummer
     * @return Underenhetene sortert på navn
     */
    fun hentUnderenheter(orgnummer: String): List<SimpleOrganisasjonDto> {
        log.info { "Henter underenheter fra EREG: ${orgnummer.take(3)}***" }
        return finnUnderenheter(orgnummer).distinctBy { it.orgnr }.sortedBy { it.navn }
    }

    private fun finnUnderenheter(orgnummer: String): List<SimpleOrganisasjonDto> =
        when (val organisasjon = eregClient.hentOrganisasjon(orgnummer, inkluderHierarki = true)) {
            is Virksomhet -> emptyList()
            is JuridiskEnhet -> organisasjon.driverVirksomheter.gjeldendeVirksomheter() +
                organisasjon.bestaarAvOrganisasjonsledd.gjeldendeOrganisasjonsledd().flatMap { finnUnderenheter(it) }
            is Organisasjonsledd -> organisasjon.driverVirksomheter.gjeldendeVirksomheter() +
                organisasjon.organisasjonsleddUnder.gjeldendeOrganisasjonsledd().flatMap { finnUnderenheter(it) }
        }

    /**
     * @throws OrganisasjonEksistererIkkeException hvis organisasjonen ikke finnes i EREG
     */
    fun erUnderenhet(organisasjonsnummer: String): Boolean =
        eregClient.hentOrganisasjon(organisasjonsnummer) is Virksomhet

    fun organisasjonsnummerEksisterer(organisasjonsnummer: String): Boolean {
        return try {
            eregClient.hentOrganisasjon(organisasjonsnummer)
            true
        } catch (_: OrganisasjonEksistererIkkeException) {
            false
        }
    }

    private fun hentJuridiskEnhetForOrganisasjon(organisasjon: Organisasjon): JuridiskEnhet {
        if (organisasjon is JuridiskEnhet) {
            return organisasjon
        }

        val juridiskEnhetOrganisasjonsnummer = organisasjon.finnJuridiskEnhetOrganisasjonsnummer()
            ?: error("Fant ikke juridisk enhet for organisasjon ${organisasjon.organisasjonsnummer}")

        return eregClient.hentOrganisasjon(juridiskEnhetOrganisasjonsnummer) as JuridiskEnhet
    }
}

private fun Gyldighetsperiode?.erGjeldende(): Boolean {
    val tom = this?.tom ?: return true
    return !tom.isBefore(LocalDate.now())
}

private fun List<DriverVirksomhet>?.gjeldendeVirksomheter(): List<SimpleOrganisasjonDto> =
    orEmpty()
        .filter { it.bruksperiode?.tom == null && it.gyldighetsperiode.erGjeldende() }
        .mapNotNull { virksomhet ->
            virksomhet.organisasjonsnummer?.let {
                SimpleOrganisasjonDto(orgnr = it, navn = virksomhet.navn?.sammensattnavn ?: "Ukjent navn")
            }
        }

private fun List<BestaarAvOrganisasjonsledd>?.gjeldendeOrganisasjonsledd(): List<String> =
    orEmpty()
        .filter { it.bruksperiode?.tom == null && it.gyldighetsperiode.erGjeldende() }
        .mapNotNull { it.organisasjonsledd?.organisasjonsnummer }

private const val ENHETSTYPE_STATEN = "STAT"
private const val SEKTORKODE_STATS_OG_TRYGDEFORVALTNINGEN = "6100"

internal fun JuridiskEnhet.erStatligArbeidsgiver(): Boolean =
    juridiskEnhetDetaljer?.enhetstype == ENHETSTYPE_STATEN &&
        juridiskEnhetDetaljer.sektorkode == SEKTORKODE_STATS_OG_TRYGDEFORVALTNINGEN

private const val ENHETSTYPE_NORSKREGISTRERT_UTENLANDSK_FORETAK = "NUF"

internal fun JuridiskEnhet.erNorskregistrertUtenlandskForetak(): Boolean =
    juridiskEnhetDetaljer?.enhetstype == ENHETSTYPE_NORSKREGISTRERT_UTENLANDSK_FORETAK

/**
 * «Antall ansatte i A-registeret» slik Enhetsregisteret viser det. Mangler opplysningen,
 * har enheten ingen registrerte ansatte. Flere gjeldende opplysninger er tvetydige og gir feil.
 */
internal fun JuridiskEnhet.antallAnsatte(): Int {
    val iDag = LocalDate.now()
    val gjeldende = organisasjonDetaljer?.ansatte.orEmpty().filter {
        val periode = it.gyldighetsperiode
        (periode?.fom == null || !periode.fom.isAfter(iDag)) &&
            (periode?.tom == null || !periode.tom.isBefore(iDag))
    }
    check(gjeldende.size <= 1) { "Juridisk enhet $organisasjonsnummer har flere gjeldende ansattopplysninger i EREG" }
    val ansatte = gjeldende.singleOrNull() ?: return 0
    return checkNotNull(ansatte.antall) { "Juridisk enhet $organisasjonsnummer mangler antall i gjeldende ansattopplysning i EREG" }
}
