package no.nav.melosys.skjema.repository

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.util.UUID
import no.nav.melosys.skjema.ApiTestBase
import no.nav.melosys.skjema.skjemaMedDefaultVerdier
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.utsendtarbeidstaker.FastEllerVekslendeArbeidssted
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandArbeidsstedDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandFastArbeidsstedDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidsgiversSkjemaDataDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidstakersSkjemaDataDto
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate

/**
 * Kjører V23 på nytt mot skjemadata i gammelt format, der paLand hadde ett arbeidssted og
 * utsendelseLand var ett enkelt land.
 */
class ArbeidsstedPaLandMigreringIntegrationTest : ApiTestBase() {

    @Autowired
    private lateinit var skjemaRepository: SkjemaRepository

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    private val migrering = ClassPathResource("db/migration/V23__Arbeidssted_pa_land_per_utsendelsesland.sql")
        .inputStream.readAllBytes().toString(Charsets.UTF_8)

    private val periode = """"utsendelsePeriode": {"fraDato": "2026-01-01", "tilDato": "2026-12-31"}"""

    private val fastPaLand = """
        {
          "navnPaVirksomhet": "Virksomhet",
          "fastEllerVekslendeArbeidssted": "FAST",
          "fastArbeidssted": {"vegadresse": "Storgatan", "nummer": "1", "postkode": "11122", "bySted": "Stockholm"},
          "erHjemmekontor": true
        }
    """

    private val forventetFastPaLand = PaLandDto(
        navnPaVirksomhet = "Virksomhet",
        arbeidssteder = listOf(
            PaLandArbeidsstedDto(
                land = LandKode.SE,
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.FAST,
                fastArbeidssted = PaLandFastArbeidsstedDto(
                    vegadresse = "Storgatan",
                    nummer = "1",
                    postkode = "11122",
                    bySted = "Stockholm"
                )
            )
        ),
        erHjemmekontor = true
    )

    @BeforeEach
    fun setUp() {
        jdbcTemplate.update("DELETE FROM skjema")
    }

    private fun lagreMedGammelData(json: String): UUID {
        val id = skjemaRepository.save(skjemaMedDefaultVerdier()).id!!
        jdbcTemplate.update("UPDATE skjema SET data = ?::jsonb WHERE id = ?", json, id)
        return id
    }

    private fun migrer() {
        jdbcTemplate.execute(migrering)
    }

    private fun hentData(id: UUID) = skjemaRepository.findById(id).orElseThrow().data

    @Test
    fun `flytter fast arbeidssted på land i arbeidsgivers del til arbeidssteder med utsendelseslandet`() {
        val id = lagreMedGammelData(
            """
            {
              "type": "UTSENDT_ARBEIDSTAKER_ARBEIDSGIVERS_DEL",
              "utsendingsperiodeOgLand": {"utsendelseLand": "SE", $periode},
              "arbeidsstedIUtlandet": {"arbeidsstedType": "PA_LAND", "paLand": $fastPaLand}
            }
            """
        )

        migrer()
        migrer()

        val data = hentData(id) as UtsendtArbeidstakerArbeidsgiversSkjemaDataDto
        data.utsendingsperiodeOgLand!!.utsendelseLand shouldBe listOf(LandKode.SE)
        data.arbeidsstedIUtlandet!!.paLand shouldBe forventetFastPaLand
    }

    @Test
    fun `flytter vekslende arbeidssted på land i kombinert skjema`() {
        val id = lagreMedGammelData(
            """
            {
              "type": "UTSENDT_ARBEIDSTAKER_ARBEIDSGIVER_OG_ARBEIDSTAKERS_DEL",
              "arbeidsgiversData": {
                "arbeidsstedIUtlandet": {
                  "arbeidsstedType": "PA_LAND",
                  "paLand": {"navnPaVirksomhet": "Virksomhet", "fastEllerVekslendeArbeidssted": "VEKSLENDE", "erHjemmekontor": false}
                }
              },
              "arbeidstakersData": {},
              "utsendingsperiodeOgLand": {"utsendelseLand": "DK", $periode}
            }
            """
        )

        migrer()

        val data = hentData(id) as UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto
        data.utsendingsperiodeOgLand!!.utsendelseLand shouldBe listOf(LandKode.DK)
        data.arbeidsgiversData.arbeidsstedIUtlandet!!.paLand shouldBe PaLandDto(
            navnPaVirksomhet = "Virksomhet",
            arbeidssteder = listOf(
                PaLandArbeidsstedDto(
                    land = LandKode.DK,
                    fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.VEKSLENDE,
                    fastArbeidssted = null
                )
            ),
            erHjemmekontor = false
        )
    }

    @Test
    fun `arbeidssted på land uten utsendelsesland får ingen arbeidssteder`() {
        val id = lagreMedGammelData(
            """
            {
              "type": "UTSENDT_ARBEIDSTAKER_ARBEIDSTAKERS_DEL",
              "arbeidsstedIUtlandet": {"arbeidsstedType": "PA_LAND", "paLand": $fastPaLand}
            }
            """
        )

        migrer()

        val data = hentData(id) as UtsendtArbeidstakerArbeidstakersSkjemaDataDto
        data.utsendingsperiodeOgLand shouldBe null
        data.arbeidsstedIUtlandet!!.paLand!!.arbeidssteder.shouldBeEmpty()
        data.arbeidsstedIUtlandet!!.paLand!!.navnPaVirksomhet shouldBe "Virksomhet"
    }
}
