package no.nav.melosys.skjema.types.utsendtarbeidstaker

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonInclude
import jakarta.validation.Valid
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.felles.PeriodeDto

@JsonInclude(JsonInclude.Include.NON_NULL)
data class UtsendingsperiodeOgLandDto(
    /** Flere land er bare tillatt når arbeidsgiver er statlig. */
    @JsonFormat(with = [JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY])
    val utsendelseLand: List<LandKode>,
    @field:Valid
    val utsendelsePeriode: PeriodeDto
)