package no.nav.melosys.skjema.validators.arbeidsstediutlandet

import no.nav.melosys.skjema.translations.dto.ErrorMessageTranslation
import no.nav.melosys.skjema.translations.dto.PaLandTranslation
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.utsendtarbeidstaker.FastEllerVekslendeArbeidssted
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandArbeidsstedDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandFastArbeidsstedDto
import no.nav.melosys.skjema.validators.FELT_ER_PAAKREVD
import no.nav.melosys.skjema.validators.Violation
import no.nav.melosys.skjema.validators.felles.PostkodeValidator
import no.nav.melosys.skjema.validators.validerPaakrevdeTekstfelter
import org.springframework.stereotype.Component

@Component
class PaLandValidator {

    /**
     * @param statsansattFlyt Krever at hjemmekontorsvaret mangler, i stedet for at det er besvart.
     * @param utsendelseLand Landene i utsendingsperioden. Hvert land skal ha nøyaktig ett arbeidssted.
     *   Når landene ikke er oppgitt ennå, kreves bare minst ett arbeidssted og ingen land to ganger.
     */
    fun validate(dto: PaLandDto?, statsansattFlyt: Boolean = false, utsendelseLand: List<LandKode>? = null): List<Violation> {
        if (dto == null) return listOf(Violation(
            field = "paLand",
            translationKey = FELT_ER_PAAKREVD
        ))

        val navnViolations = validerPaakrevdeTekstfelter(PaLandDto::navnPaVirksomhet.name to dto.navnPaVirksomhet)
        if (navnViolations.isNotEmpty()) return navnViolations

        if (statsansattFlyt && dto.erHjemmekontor != null) {
            return listOf(Violation(
                field = PaLandDto::erHjemmekontor.name,
                translationKey = translationFieldName(PaLandTranslation::hjemmekontorSkalIkkeOppgis.name)
            ))
        }

        if (!statsansattFlyt && dto.erHjemmekontor == null) {
            return listOf(Violation(
                field = PaLandDto::erHjemmekontor.name,
                translationKey = FELT_ER_PAAKREVD
            ))
        }

        if (!harEttArbeidsstedPerLand(dto.arbeidssteder, utsendelseLand)) {
            return listOf(Violation(
                field = PaLandDto::arbeidssteder.name,
                translationKey = translationFieldName(PaLandTranslation::maaOppgiEttArbeidsstedPerLand.name)
            ))
        }

        return dto.arbeidssteder.flatMap(::validerArbeidssted)
    }

    private fun harEttArbeidsstedPerLand(arbeidssteder: List<PaLandArbeidsstedDto>, utsendelseLand: List<LandKode>?): Boolean {
        val land = arbeidssteder.map { it.land }
        if (land.isEmpty() || land.toSet().size != land.size) return false
        return utsendelseLand == null || land.toSet() == utsendelseLand.toSet()
    }

    private fun validerArbeidssted(arbeidssted: PaLandArbeidsstedDto): List<Violation> {
        when (arbeidssted.fastEllerVekslendeArbeidssted) {
            FastEllerVekslendeArbeidssted.FAST -> {
                val fastArbeidssted = arbeidssted.fastArbeidssted ?: return listOf(Violation(
                    field = PaLandArbeidsstedDto::fastArbeidssted.name,
                    translationKey = translationFieldName(PaLandTranslation::maaOppgiFastArbeidssted.name)
                ))
                return validerPaakrevdeTekstfelter(
                    PaLandFastArbeidsstedDto::vegadresse.name to fastArbeidssted.vegadresse,
                    PaLandFastArbeidsstedDto::nummer.name to fastArbeidssted.nummer,
                    PaLandFastArbeidsstedDto::postkode.name to fastArbeidssted.postkode,
                    PaLandFastArbeidsstedDto::bySted.name to fastArbeidssted.bySted,
                ).ifEmpty {
                    PostkodeValidator.validate(PaLandFastArbeidsstedDto::postkode.name, fastArbeidssted.postkode)
                }
            }

            FastEllerVekslendeArbeidssted.VEKSLENDE -> {
                if (arbeidssted.fastArbeidssted != null) {
                    return listOf(Violation(
                        field = PaLandArbeidsstedDto::fastArbeidssted.name,
                        translationKey = translationFieldName(PaLandTranslation::fastArbeidsstedSkalIkkeOppgis.name)
                    ))
                }
            }
        }

        return emptyList()
    }

    companion object {
        private fun translationFieldName(fieldName: String): String {
            return  "${ErrorMessageTranslation::paLandTranslation.name}.$fieldName"
        }
    }
}
