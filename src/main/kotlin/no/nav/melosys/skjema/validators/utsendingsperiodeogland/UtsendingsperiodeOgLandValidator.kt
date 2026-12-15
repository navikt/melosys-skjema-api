package no.nav.melosys.skjema.validators.utsendingsperiodeogland

import no.nav.melosys.skjema.translations.dto.ErrorMessageTranslation
import no.nav.melosys.skjema.translations.dto.UtsendingsperiodeOgLandTranslation
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendingsperiodeOgLandDto
import no.nav.melosys.skjema.validators.FELT_ER_PAAKREVD
import no.nav.melosys.skjema.validators.Violation
import no.nav.melosys.skjema.validators.felles.PeriodeValidator
import org.springframework.stereotype.Component

@Component
class UtsendingsperiodeOgLandValidator {

    /** @param flereLandTillatt Tillater mer enn ett utsendelsesland (statlig arbeidsgiver). */
    fun validate(dto: UtsendingsperiodeOgLandDto?, flereLandTillatt: Boolean): List<Violation> {
        if (dto == null) return listOf(Violation(
            field = "utsendingsperiodeOgLand",
            translationKey = FELT_ER_PAAKREVD
        ))

        validerUtsendelseLand(dto.utsendelseLand, flereLandTillatt)?.let { return listOf(it) }

        PeriodeValidator.validate(
            dto.utsendelsePeriode,
            fieldName = UtsendingsperiodeOgLandDto::utsendelsePeriode.name
        )
            .takeIf { it.isNotEmpty() }?.let { return it }

        return emptyList()
    }

    private fun validerUtsendelseLand(utsendelseLand: List<LandKode>, flereLandTillatt: Boolean): Violation? {
        val feilmelding = when {
            utsendelseLand.isEmpty() -> UtsendingsperiodeOgLandTranslation::maaVelgeMinstEttLand
            LandKode.NO in utsendelseLand -> UtsendingsperiodeOgLandTranslation::norgeErIkkeGyldigSomUtsendelsesland
            utsendelseLand.toSet().size != utsendelseLand.size -> UtsendingsperiodeOgLandTranslation::sammeLandErValgtFlereGanger
            utsendelseLand.size > 1 && !flereLandTillatt -> UtsendingsperiodeOgLandTranslation::bareEttLandKanVelges
            else -> return null
        }
        return Violation(
            field = UtsendingsperiodeOgLandDto::utsendelseLand.name,
            translationKey = translationFieldName(feilmelding.name)
        )
    }

    companion object {
        private fun translationFieldName(fieldName: String): String {
            return "${ErrorMessageTranslation::utsendingsperiodeOgLandTranslation.name}.$fieldName"
        }
    }
}
