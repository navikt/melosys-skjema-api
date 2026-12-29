package no.nav.melosys.skjema.validators.utsendingsperiodeogland

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.utsendingsperiodeOgLandDtoMedDefaultVerdier
import no.nav.melosys.skjema.validators.FELT_ER_PAAKREVD
import no.nav.melosys.skjema.validators.Violation
import org.junit.jupiter.api.Test

class UtsendingsperiodeOgLandValidatorTest {

    private val validator = UtsendingsperiodeOgLandValidator()

    private fun dtoMedLand(vararg land: LandKode) =
        utsendingsperiodeOgLandDtoMedDefaultVerdier().copy(utsendelseLand = land.toList())

    private fun feil(translationKey: String) = listOf(
        Violation(field = "utsendelseLand", translationKey = "utsendingsperiodeOgLandTranslation.$translationKey")
    )

    @Test
    fun `should be valid for non-Norway utsendelsesland`() {
        val dto = utsendingsperiodeOgLandDtoMedDefaultVerdier()
        val violations = validator.validate(dto, flereLandTillatt = false)
        violations.shouldBeEmpty()
    }

    @Test
    fun `should be invalid when dto is null`() {
        val violations = validator.validate(null, flereLandTillatt = false)
        violations.shouldHaveSize(1)
        violations.first().translationKey shouldBe FELT_ER_PAAKREVD
    }

    @Test
    fun `should be invalid when utsendelseLand is Norge`() {
        validator.validate(dtoMedLand(LandKode.NO), flereLandTillatt = false) shouldBe
            feil("norgeErIkkeGyldigSomUtsendelsesland")
        validator.validate(dtoMedLand(LandKode.SE, LandKode.NO), flereLandTillatt = true) shouldBe
            feil("norgeErIkkeGyldigSomUtsendelsesland")
    }

    @Test
    fun `minst ett land må velges`() {
        validator.validate(dtoMedLand(), flereLandTillatt = true) shouldBe feil("maaVelgeMinstEttLand")
    }

    @Test
    fun `flere land er tillatt når flyten tillater det`() {
        validator.validate(dtoMedLand(LandKode.SE, LandKode.DK, LandKode.FI), flereLandTillatt = true).shouldBeEmpty()
    }

    @Test
    fun `flere land er ikke tillatt når flyten ikke tillater det`() {
        validator.validate(dtoMedLand(LandKode.SE, LandKode.DK), flereLandTillatt = false) shouldBe
            feil("bareEttLandKanVelges")
    }

    @Test
    fun `samme land kan ikke velges flere ganger`() {
        validator.validate(dtoMedLand(LandKode.SE, LandKode.SE), flereLandTillatt = true) shouldBe
            feil("sammeLandErValgtFlereGanger")
    }
}
