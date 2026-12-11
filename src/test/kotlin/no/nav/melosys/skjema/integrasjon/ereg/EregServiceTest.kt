package no.nav.melosys.skjema.integrasjon.ereg

import io.mockk.every
import io.mockk.mockk
import no.nav.melosys.skjema.inngaarIJuridiskEnhetMedDefaultVerdier
import java.time.LocalDate
import no.nav.melosys.skjema.integrasjon.ereg.dto.Ansatte
import no.nav.melosys.skjema.integrasjon.ereg.dto.BestaarAvOrganisasjonsledd
import no.nav.melosys.skjema.integrasjon.ereg.dto.Bruksperiode
import no.nav.melosys.skjema.integrasjon.ereg.dto.DriverVirksomhet
import no.nav.melosys.skjema.integrasjon.ereg.dto.Gyldighetsperiode
import no.nav.melosys.skjema.integrasjon.ereg.dto.JuridiskEnhetDetaljer
import no.nav.melosys.skjema.integrasjon.ereg.dto.Navn
import no.nav.melosys.skjema.integrasjon.ereg.dto.OrganisasjonDetaljer
import no.nav.melosys.skjema.integrasjon.ereg.dto.toSimpleOrganisasjonDto
import no.nav.melosys.skjema.integrasjon.ereg.exception.OrganisasjonEksistererIkkeException
import no.nav.melosys.skjema.juridiskEnhetMedDefaultVerdier
import no.nav.melosys.skjema.korrektSyntetiskOrgnr
import no.nav.melosys.skjema.organisasjonsleddMedDefaultVerdier
import no.nav.melosys.skjema.types.felles.OrganisasjonMedJuridiskEnhetDto
import no.nav.melosys.skjema.types.felles.SimpleOrganisasjonDto
import no.nav.melosys.skjema.virksomhetMedDefaultVerdier
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class EregServiceTest {

    private val eregClient = mockk<EregClient>()
    private val eregService = EregService(eregClient)

    @Test
    fun `hentOrganisasjonMedJuridiskEnhet henter organisasjon og beriker med juridisk enhet`() {
        val juridiskEnhet = juridiskEnhetMedDefaultVerdier().copy(
            organisasjonDetaljer = OrganisasjonDetaljer(ansatte = listOf(Ansatte(antall = 12)))
        )
        val virksomhet = virksomhetMedDefaultVerdier().copy(
            inngaarIJuridiskEnheter = listOf(inngaarIJuridiskEnhetMedDefaultVerdier()
                .copy(organisasjonsnummer = juridiskEnhet.organisasjonsnummer
                )
            )
        )

        every { eregClient.hentOrganisasjon(virksomhet.organisasjonsnummer, inkluderHierarki = true) } returns virksomhet
        every { eregClient.hentOrganisasjon(juridiskEnhet.organisasjonsnummer) } returns juridiskEnhet

        val result = eregService.hentOrganisasjonMedJuridiskEnhet(virksomhet.organisasjonsnummer)

        assertThat(result).isEqualTo(
            OrganisasjonMedJuridiskEnhetDto(
                organisasjon = virksomhet.toSimpleOrganisasjonDto(),
                juridiskEnhet = juridiskEnhet.toSimpleOrganisasjonDto(),
                erUnderenhet = true,
                erStatligArbeidsgiver = false,
                erNorskregistrertUtenlandskForetak = false,
                antallAnsatte = 12
            )
        )
    }

    @Test
    fun `ansattopplysning uten gyldighetsperiode er gjeldende`() {
        val juridiskEnhet = juridiskEnhetMedDefaultVerdier().copy(
            organisasjonDetaljer = OrganisasjonDetaljer(ansatte = listOf(Ansatte(antall = 19)))
        )

        assertThat(juridiskEnhet.antallAnsatte()).isEqualTo(19)
    }

    @Test
    fun `antall ansatte leses fra periode som omfatter dagens dato`() {
        val iDag = LocalDate.now()
        val juridiskEnhet = juridiskEnhetMedDefaultVerdier().copy(
            organisasjonDetaljer = OrganisasjonDetaljer(
                ansatte = listOf(
                    Ansatte(antall = 4, gyldighetsperiode = Gyldighetsperiode(tom = iDag.minusDays(1))),
                    Ansatte(
                        antall = 25,
                        gyldighetsperiode = Gyldighetsperiode(fom = iDag.minusDays(1), tom = iDag.plusDays(1))
                    ),
                    Ansatte(antall = 3, gyldighetsperiode = Gyldighetsperiode(fom = iDag.plusDays(1)))
                )
            )
        )

        assertThat(juridiskEnhet.antallAnsatte()).isEqualTo(25)
    }

    @Test
    fun `juridisk enhet uten registrerte ansatte har 0 ansatte`() {
        assertThat(juridiskEnhetMedDefaultVerdier().antallAnsatte()).isEqualTo(0)
        assertThat(
            juridiskEnhetMedDefaultVerdier().copy(organisasjonDetaljer = OrganisasjonDetaljer(ansatte = emptyList())).antallAnsatte()
        ).isEqualTo(0)
    }

    @Test
    fun `flere gjeldende ansattopplysninger er tvetydig og gir feil`() {
        val juridiskEnhet = juridiskEnhetMedDefaultVerdier().copy(
            organisasjonDetaljer = OrganisasjonDetaljer(ansatte = listOf(Ansatte(antall = 3), Ansatte(antall = 30)))
        )

        assertThrows<IllegalStateException> { juridiskEnhet.antallAnsatte() }
    }

    @Test
    fun `gjeldende ansattopplysning uten antall gir feil`() {
        val juridiskEnhet = juridiskEnhetMedDefaultVerdier().copy(
            organisasjonDetaljer = OrganisasjonDetaljer(ansatte = listOf(Ansatte(antall = null)))
        )

        assertThrows<IllegalStateException> { juridiskEnhet.antallAnsatte() }
    }

    @Test
    fun `klassifiserer juridisk enhet som statlig bare for STAT og sektorkode 6100`() {
        val statlig = juridiskEnhetMedDefaultVerdier().copy(
            juridiskEnhetDetaljer = JuridiskEnhetDetaljer(enhetstype = "STAT", sektorkode = "6100")
        )
        val feilSektor = statlig.copy(
            juridiskEnhetDetaljer = JuridiskEnhetDetaljer(enhetstype = "STAT", sektorkode = "6500")
        )
        val feilEnhetstype = statlig.copy(
            juridiskEnhetDetaljer = JuridiskEnhetDetaljer(enhetstype = "AS", sektorkode = "6100")
        )
        val kommunal = statlig.copy(
            juridiskEnhetDetaljer = JuridiskEnhetDetaljer(enhetstype = "KOMM", sektorkode = "6500")
        )

        assertThat(statlig.erStatligArbeidsgiver()).isTrue()
        assertThat(feilSektor.erStatligArbeidsgiver()).isFalse()
        assertThat(feilEnhetstype.erStatligArbeidsgiver()).isFalse()
        assertThat(kommunal.erStatligArbeidsgiver()).isFalse()
        assertThat(juridiskEnhetMedDefaultVerdier().erStatligArbeidsgiver()).isFalse()
    }

    @Test
    fun `klassifiserer juridisk enhet som NUF bare for enhetstype NUF`() {
        val nuf = juridiskEnhetMedDefaultVerdier().copy(
            juridiskEnhetDetaljer = JuridiskEnhetDetaljer(enhetstype = "NUF")
        )
        val feilEnhetstype = nuf.copy(
            juridiskEnhetDetaljer = JuridiskEnhetDetaljer(enhetstype = "AS")
        )

        assertThat(nuf.erNorskregistrertUtenlandskForetak()).isTrue()
        assertThat(feilEnhetstype.erNorskregistrertUtenlandskForetak()).isFalse()
        assertThat(juridiskEnhetMedDefaultVerdier().erNorskregistrertUtenlandskForetak()).isFalse()
    }

    @Test
    fun `organisasjonsnummerEksisterer returnerer true når organisasjon eksisterer`() {
        val organisasjon = juridiskEnhetMedDefaultVerdier()

        every { eregClient.hentOrganisasjon(organisasjon.organisasjonsnummer) } returns organisasjon

        val result = eregService.organisasjonsnummerEksisterer(organisasjon.organisasjonsnummer)

        assertThat(result).isTrue()
    }

    @Test
    fun `organisasjonsnummerEksisterer returnerer false når organisasjon ikke eksisterer`() {
        val orgnr = "999999999"

        every { eregClient.hentOrganisasjon(orgnr) } throws OrganisasjonEksistererIkkeException(orgnr)

        val result = eregService.organisasjonsnummerEksisterer(orgnr)

        assertThat(result).isFalse()
    }

    private fun driverVirksomhet(
        orgnr: String,
        navn: String,
        bruksperiode: Bruksperiode? = null,
        gyldighetsperiode: Gyldighetsperiode? = null
    ) = DriverVirksomhet(
        organisasjonsnummer = orgnr,
        navn = Navn(sammensattnavn = navn),
        bruksperiode = bruksperiode,
        gyldighetsperiode = gyldighetsperiode
    )

    @Test
    fun `hentUnderenheter returnerer gjeldende underenheter til juridisk enhet sortert på navn`() {
        val juridiskEnhet = juridiskEnhetMedDefaultVerdier().copy(
            organisasjonsnummer = "111111111",
            driverVirksomheter = listOf(
                driverVirksomhet("333333333", "Tromsø"),
                driverVirksomhet("222222222", "Bergen"),
                driverVirksomhet("444444444", "Nedlagt", gyldighetsperiode = Gyldighetsperiode(tom = LocalDate.now().minusDays(1))),
                driverVirksomhet("555555555", "Historisk", bruksperiode = Bruksperiode(tom = "2021-01-01"))
            )
        )
        every { eregClient.hentOrganisasjon("111111111", inkluderHierarki = true) } returns juridiskEnhet

        assertThat(eregService.hentUnderenheter("111111111")).containsExactly(
            SimpleOrganisasjonDto(orgnr = "222222222", navn = "Bergen"),
            SimpleOrganisasjonDto(orgnr = "333333333", navn = "Tromsø")
        )
    }

    @Test
    fun `hentUnderenheter følger organisasjonsledd ned til underenhetene`() {
        val departement = juridiskEnhetMedDefaultVerdier().copy(
            organisasjonsnummer = "111111111",
            bestaarAvOrganisasjonsledd = listOf(
                BestaarAvOrganisasjonsledd(organisasjonsledd = organisasjonsleddMedDefaultVerdier().copy(organisasjonsnummer = "222222222"))
            )
        )
        val direktorat = organisasjonsleddMedDefaultVerdier().copy(
            organisasjonsnummer = "222222222",
            driverVirksomheter = listOf(driverVirksomhet("333333333", "Direktoratet avd. Bergen")),
            organisasjonsleddUnder = listOf(
                BestaarAvOrganisasjonsledd(organisasjonsledd = organisasjonsleddMedDefaultVerdier().copy(organisasjonsnummer = "444444444"))
            )
        )
        val etat = organisasjonsleddMedDefaultVerdier().copy(
            organisasjonsnummer = "444444444",
            driverVirksomheter = listOf(driverVirksomhet("555555555", "Etaten avd. Tromsø"))
        )
        every { eregClient.hentOrganisasjon("111111111", inkluderHierarki = true) } returns departement
        every { eregClient.hentOrganisasjon("222222222", inkluderHierarki = true) } returns direktorat
        every { eregClient.hentOrganisasjon("444444444", inkluderHierarki = true) } returns etat

        assertThat(eregService.hentUnderenheter("111111111").map { it.orgnr })
            .containsExactly("333333333", "555555555")
    }

    @Test
    fun `hentUnderenheter returnerer tom liste for en underenhet`() {
        every { eregClient.hentOrganisasjon(korrektSyntetiskOrgnr, inkluderHierarki = true) } returns virksomhetMedDefaultVerdier()

        assertThat(eregService.hentUnderenheter(korrektSyntetiskOrgnr)).isEmpty()
    }

    @Test
    fun `erUnderenhet er bare sann for virksomheter`() {
        every { eregClient.hentOrganisasjon("111111111") } returns virksomhetMedDefaultVerdier()
        every { eregClient.hentOrganisasjon("222222222") } returns juridiskEnhetMedDefaultVerdier()
        every { eregClient.hentOrganisasjon("333333333") } returns organisasjonsleddMedDefaultVerdier()

        assertThat(eregService.erUnderenhet("111111111")).isTrue()
        assertThat(eregService.erUnderenhet("222222222")).isFalse()
        assertThat(eregService.erUnderenhet("333333333")).isFalse()
    }
}
