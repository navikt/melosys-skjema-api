package no.nav.melosys.skjema.validators.arbeidsstediutlandet

import io.kotest.matchers.shouldBe
import no.nav.melosys.skjema.validators.FELT_ER_PAAKREVD
import no.nav.melosys.skjema.validators.Violation
import org.junit.jupiter.api.Test
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import java.util.stream.Stream
import no.nav.melosys.skjema.paLandArbeidsstedDtoMedDefaultVerdier
import no.nav.melosys.skjema.paLandDtoMedDefaultVerdier
import no.nav.melosys.skjema.paLandFastArbeidsstedDtoMedDefaultVerdier
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.utsendtarbeidstaker.FastEllerVekslendeArbeidssted
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandArbeidsstedDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandDto
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PaLandValidatorTest {

    private val validator = PaLandValidator()

    private fun paLandMed(vararg arbeidssteder: PaLandArbeidsstedDto) =
        paLandDtoMedDefaultVerdier().copy(arbeidssteder = arbeidssteder.toList())

    private val maaOppgiEttArbeidsstedPerLand = listOf(
        Violation(field = "arbeidssteder", translationKey = "paLandTranslation.maaOppgiEttArbeidsstedPerLand")
    )

    @ParameterizedTest
    @MethodSource("validCombinations")
    fun `should be valid for valid combinations`(dto: PaLandDto) {
        val violations = validator.validate(dto)
        violations.shouldBeEmpty()
    }

    @ParameterizedTest
    @MethodSource("invalidCombinations")
    fun `should be invalid for invalid combinations`(dto: PaLandDto) {
        val violations = validator.validate(dto)
        violations.shouldHaveSize(1)
    }


    fun validCombinations(): Stream<Arguments> = listOf(
        paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier().copy(
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.FAST,
                fastArbeidssted = paLandFastArbeidsstedDtoMedDefaultVerdier()
            )
        ),
        paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier().copy(
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.VEKSLENDE,
                fastArbeidssted = null
            )
        )
    ).map { Arguments.of(it) }.stream()


    fun invalidCombinations(): Stream<Arguments> = listOf(
        paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier().copy(
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.FAST,
                fastArbeidssted = null
            )
        ),
        paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier().copy(
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.VEKSLENDE,
                fastArbeidssted = paLandFastArbeidsstedDtoMedDefaultVerdier()
            )
        )
    ).map { Arguments.of(it) }.stream()

    @Test
    fun `hjemmekontor skal ikke oppgis i arbeidssted for statsansatt`() {
        validator.validate(paLandDtoMedDefaultVerdier().copy(erHjemmekontor = null), statsansattFlyt = true).shouldBeEmpty()
        validator.validate(paLandDtoMedDefaultVerdier().copy(erHjemmekontor = false), statsansattFlyt = true) shouldBe listOf(
            Violation(field = "erHjemmekontor", translationKey = "paLandTranslation.hjemmekontorSkalIkkeOppgis")
        )
    }

    @Test
    fun `hjemmekontor er påkrevd i vanlig arbeidssted`() {
        validator.validate(paLandDtoMedDefaultVerdier().copy(erHjemmekontor = null)) shouldBe listOf(
            Violation(field = "erHjemmekontor", translationKey = FELT_ER_PAAKREVD)
        )
    }

    @Test
    fun `navn på virksomhet kan ikke være blankt`() {
        validator.validate(paLandDtoMedDefaultVerdier().copy(navnPaVirksomhet = "   ")) shouldBe listOf(
            Violation(field = "navnPaVirksomhet", translationKey = FELT_ER_PAAKREVD)
        )
    }

    @Test
    fun `adressefeltene i fast arbeidssted kan ikke være blanke`() {
        val dto = paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier().copy(
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.FAST,
                fastArbeidssted = paLandFastArbeidsstedDtoMedDefaultVerdier().copy(bySted = " ")
            )
        )

        validator.validate(dto) shouldBe listOf(Violation(field = "bySted", translationKey = FELT_ER_PAAKREVD))
    }

    @Test
    fun `postkode i fast arbeidssted kan ikke være lengre enn 25 tegn`() {
        fun dtoMedPostkode(postkode: String) = paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier().copy(
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.FAST,
                fastArbeidssted = paLandFastArbeidsstedDtoMedDefaultVerdier().copy(postkode = postkode)
            )
        )

        validator.validate(dtoMedPostkode("A".repeat(25))).shouldBeEmpty()
        validator.validate(dtoMedPostkode("A".repeat(26))) shouldBe listOf(
            Violation(field = "postkode", translationKey = "fellesTranslation.postkodeErForLang")
        )
    }

    @Test
    fun `ett arbeidssted per utsendelsesland er gyldig`() {
        val dto = paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier(LandKode.SE),
            paLandArbeidsstedDtoMedDefaultVerdier(LandKode.DK).copy(
                fastEllerVekslendeArbeidssted = FastEllerVekslendeArbeidssted.VEKSLENDE,
                fastArbeidssted = null
            ),
        )

        validator.validate(dto, utsendelseLand = listOf(LandKode.DK, LandKode.SE)).shouldBeEmpty()
    }

    @Test
    fun `arbeidssted mangler for et av utsendelseslandene`() {
        val dto = paLandMed(paLandArbeidsstedDtoMedDefaultVerdier(LandKode.SE))

        validator.validate(dto, utsendelseLand = listOf(LandKode.SE, LandKode.DK)) shouldBe maaOppgiEttArbeidsstedPerLand
    }

    @Test
    fun `arbeidssted for land som ikke er utsendelsesland er ugyldig`() {
        val dto = paLandMed(paLandArbeidsstedDtoMedDefaultVerdier(LandKode.DK))

        validator.validate(dto, utsendelseLand = listOf(LandKode.SE)) shouldBe maaOppgiEttArbeidsstedPerLand
    }

    @Test
    fun `samme land kan ikke ha flere arbeidssteder`() {
        val dto = paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier(LandKode.SE),
            paLandArbeidsstedDtoMedDefaultVerdier(LandKode.SE),
        )

        validator.validate(dto) shouldBe maaOppgiEttArbeidsstedPerLand
    }

    @Test
    fun `minst ett arbeidssted må oppgis`() {
        validator.validate(paLandMed()) shouldBe maaOppgiEttArbeidsstedPerLand
    }

    @Test
    fun `hvert arbeidssted valideres for seg`() {
        val dto = paLandMed(
            paLandArbeidsstedDtoMedDefaultVerdier(LandKode.SE),
            paLandArbeidsstedDtoMedDefaultVerdier(LandKode.DK).copy(fastArbeidssted = null),
        )

        validator.validate(dto, utsendelseLand = listOf(LandKode.SE, LandKode.DK)) shouldBe listOf(
            Violation(field = "fastArbeidssted", translationKey = "paLandTranslation.maaOppgiFastArbeidssted")
        )
    }
}
