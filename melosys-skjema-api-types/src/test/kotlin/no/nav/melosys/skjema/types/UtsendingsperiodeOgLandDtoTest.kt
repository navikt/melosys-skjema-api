package no.nav.melosys.skjema.types

import io.kotest.matchers.shouldBe
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendingsperiodeOgLandDto
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jsonMapper
import tools.jackson.module.kotlin.kotlinModule
import tools.jackson.module.kotlin.readValue

class UtsendingsperiodeOgLandDtoTest {

    private val mapper = jsonMapper { addModule(kotlinModule()) }

    @Test
    fun `utsendelseLand som enkeltverdi leses som liste med ett land`() {
        val json = """{"utsendelseLand":"SE","utsendelsePeriode":{"fraDato":"2026-01-01","tilDato":"2026-12-31"}}"""

        mapper.readValue<UtsendingsperiodeOgLandDto>(json).utsendelseLand shouldBe listOf(LandKode.SE)
    }

    @Test
    fun `utsendelseLand som liste leses med alle land`() {
        val json = """{"utsendelseLand":["SE","DK"],"utsendelsePeriode":{"fraDato":"2026-01-01","tilDato":"2026-12-31"}}"""

        mapper.readValue<UtsendingsperiodeOgLandDto>(json).utsendelseLand shouldBe listOf(LandKode.SE, LandKode.DK)
    }
}
