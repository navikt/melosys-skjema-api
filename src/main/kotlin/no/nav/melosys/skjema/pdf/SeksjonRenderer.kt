package no.nav.melosys.skjema.pdf

import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidsgiversSkjemaDataDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.ArbeidsgiverensVirksomhetINorgeDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.ArbeidsstedIUtlandetDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.ArbeidsstedType
import no.nav.melosys.skjema.types.utsendtarbeidstaker.FastEllerVekslendeArbeidssted
import no.nav.melosys.skjema.types.utsendtarbeidstaker.OffshoreDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.OmBordPaFlyDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaLandDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.PaSkipDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.ArbeidstakerensLonnDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtenlandsoppdragetDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendtArbeidstakerArbeidstakersSkjemaDataDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.ArbeidssituasjonDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.FamiliemedlemmerDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.SkatteforholdOgInntektDto
import no.nav.melosys.skjema.types.common.Språk
import no.nav.melosys.skjema.types.felles.LandKode
import no.nav.melosys.skjema.types.felles.TilleggsopplysningerDto
import no.nav.melosys.skjema.types.felles.VedleggValgDto
import no.nav.melosys.skjema.types.utsendtarbeidstaker.UtsendingsperiodeOgLandDto
import no.nav.melosys.skjema.types.vedlegg.VedleggDto
import no.nav.melosys.skjema.types.skjemadefinisjon.SeksjonDefinisjonDto
import no.nav.melosys.skjema.types.skjemadefinisjon.SkjemaDefinisjonDto

/**
 * Rendrer seksjoner til HTML med typede DTO-er.
 * Ingen Map-konvertering eller reflection - direkte tilgang til felter.
 */
class SeksjonRenderer(
    private val feltRenderer: FeltRenderer,
    private val vedlegg: List<VedleggDto> = emptyList(),
) {

    // ==================== ARBEIDSTAKER ====================

    fun byggArbeidstakerSeksjoner(
        data: UtsendtArbeidstakerArbeidstakersSkjemaDataDto,
        definisjon: SkjemaDefinisjonDto
    ): String {
        val builder = StringBuilder()

        data.utsendingsperiodeOgLand?.let { dto ->
            definisjon.seksjoner["utsendingsperiodeOgLand"]?.let { seksjon ->
                builder.append(byggUtsendingsperiodeOgLand(dto, seksjon))
            }
        }

        data.arbeidssituasjon?.let { dto ->
            definisjon.seksjoner["arbeidssituasjon"]?.let { seksjon ->
                builder.append(byggArbeidssituasjon(dto, seksjon))
            }
        }

        data.arbeidsstedIUtlandet?.let { dto ->
            builder.append(
                byggArbeidsstedIUtlandet(
                    dto,
                    definisjon,
                    data.utsendingsperiodeOgLand?.utsendelseLand,
                    paLandSeksjon = "arbeidsstedPaLandArbeidstaker"
                )
            )
        }

        data.skatteforholdOgInntekt?.let { dto ->
            definisjon.seksjoner["skatteforholdOgInntekt"]?.let { seksjon ->
                builder.append(byggSkatteforholdOgInntekt(dto, seksjon))
            }
        }

        data.familiemedlemmer?.let { dto ->
            definisjon.seksjoner["familiemedlemmer"]?.let { seksjon ->
                builder.append(byggFamiliemedlemmer(dto, seksjon))
            }
        }

        data.tilleggsopplysninger?.let { dto ->
            definisjon.seksjoner["tilleggsopplysningerArbeidstaker"]?.let { seksjon ->
                builder.append(byggTilleggsopplysninger(dto, seksjon))
            }
        }

        data.vedlegg?.let { dto ->
            definisjon.seksjoner["vedleggArbeidstaker"]?.let { seksjon ->
                builder.append(byggVedleggValg(dto, seksjon))
            }
        }

        return builder.toString()
    }

    private fun byggUtsendingsperiodeOgLand(
        data: UtsendingsperiodeOgLandDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("utsendelseLand", data.utsendelseLand)
            felt("utsendelsePeriode", data.utsendelsePeriode)
        }
    }

    private fun byggArbeidssituasjon(
        data: ArbeidssituasjonDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt(
                "harVaertEllerSkalVaereILonnetArbeidFoerUtsending",
                data.harVaertEllerSkalVaereILonnetArbeidFoerUtsending
            )
            felt("aktivitetIMaanedenFoerUtsendingen", data.aktivitetIMaanedenFoerUtsendingen)
            felt("skalJobbeForFlereVirksomheter", data.skalJobbeForFlereVirksomheter)
            felt(
                "virksomheterArbeidstakerJobberForIutsendelsesPeriode",
                data.virksomheterArbeidstakerJobberForIutsendelsesPeriode
            )
        }
    }

    private fun byggSkatteforholdOgInntekt(
        data: SkatteforholdOgInntektDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt(
                "arbeidsgiverBetalerAllLonnOgNaturaytelserIUtsendingsperioden",
                data.arbeidsgiverBetalerAllLonnOgNaturaytelserIUtsendingsperioden
            )
            felt("virksomheterSomUtbetalerLonnOgNaturalytelser", data.virksomheterSomUtbetalerLonnOgNaturalytelser)
            felt("erSkattepliktigTilNorgeIHeleutsendingsperioden", data.erSkattepliktigTilNorgeIHeleutsendingsperioden)
            felt("mottarPengestotteFraAnnetEosLandEllerSveits", data.mottarPengestotteFraAnnetEosLandEllerSveits)
            felt("landSomUtbetalerPengestotte", data.landSomUtbetalerPengestotte)
            felt("pengestotteSomMottasFraAndreLandBelop", data.pengestotteSomMottasFraAndreLandBelop?.formaterSomKroner(feltRenderer.språk))
            felt("pengestotteSomMottasFraAndreLandBeskrivelse", data.pengestotteSomMottasFraAndreLandBeskrivelse)
            felt("inntektFraNorskEllerUtenlandskVirksomhet", data.inntektFraNorskEllerUtenlandskVirksomhet)
            felt("hvilkeTyperInntektHarDu", data.hvilkeTyperInntektHarDu)
            felt("inntekt", data.inntekt?.formaterSomKroner(feltRenderer.språk))
            felt("inntektFraEgenVirksomhet", data.inntektFraEgenVirksomhet?.formaterSomKroner(feltRenderer.språk))
        }
    }

    private fun byggFamiliemedlemmer(
        data: FamiliemedlemmerDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("skalHaMedFamiliemedlemmer", data.skalHaMedFamiliemedlemmer)
        }
    }

    private fun byggTilleggsopplysninger(
        data: TilleggsopplysningerDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("harFlereOpplysningerTilSoknaden", data.harFlereOpplysningerTilSoknaden)
            felt("tilleggsopplysningerTilSoknad", data.tilleggsopplysningerTilSoknad)
        }
    }

    private fun byggVedleggValg(
        data: VedleggValgDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("harAnnenDokumentasjon", data.harAnnenDokumentasjon)
            if (data.harAnnenDokumentasjon) {
                vedlegg.forEach { v ->
                    feltDirekte(v.filnavn, v.filtype.name)
                }
            }
        }
    }

    // ==================== KOMBINERT ====================

    fun byggKombinertArbeidsgiversSeksjoner(
        data: UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto,
        definisjon: SkjemaDefinisjonDto
    ): String {
        val builder = StringBuilder()
        val ag = data.arbeidsgiversData

        data.utsendingsperiodeOgLand?.let { dto ->
            definisjon.seksjoner["utsendingsperiodeOgLand"]?.let { seksjon ->
                builder.append(byggUtsendingsperiodeOgLand(dto, seksjon))
            }
        }

        ag.arbeidsgiverensVirksomhetINorge?.let { dto ->
            definisjon.seksjoner["arbeidsgiverensVirksomhetINorge"]?.let { seksjon ->
                builder.append(byggArbeidsgiverensVirksomhetINorge(dto, seksjon))
            }
        }

        ag.utenlandsoppdraget?.let { dto ->
            definisjon.seksjoner["utenlandsoppdragetArbeidsgiver"]?.let { seksjon ->
                builder.append(byggUtenlandsoppdragetArbeidsgiver(dto, seksjon))
            }
        }

        ag.arbeidstakerensLonn?.let { dto ->
            definisjon.seksjoner["arbeidstakerensLonn"]?.let { seksjon ->
                builder.append(byggArbeidstakerensLonn(dto, seksjon))
            }
        }

        ag.arbeidsstedIUtlandet?.let { dto ->
            builder.append(byggArbeidsstedIUtlandet(dto, definisjon, data.utsendingsperiodeOgLand?.utsendelseLand))
        }

        return builder.toString()
    }

    fun byggKombinertArbeidstakersSeksjoner(
        data: UtsendtArbeidstakerArbeidsgiverOgArbeidstakerSkjemaDataDto,
        definisjon: SkjemaDefinisjonDto
    ): String {
        val builder = StringBuilder()
        val at = data.arbeidstakersData

        at.arbeidssituasjon?.let { dto ->
            definisjon.seksjoner["arbeidssituasjon"]?.let { seksjon ->
                builder.append(byggArbeidssituasjon(dto, seksjon))
            }
        }

        at.skatteforholdOgInntekt?.let { dto ->
            definisjon.seksjoner["skatteforholdOgInntekt"]?.let { seksjon ->
                builder.append(byggSkatteforholdOgInntekt(dto, seksjon))
            }
        }

        at.familiemedlemmer?.let { dto ->
            definisjon.seksjoner["familiemedlemmer"]?.let { seksjon ->
                builder.append(byggFamiliemedlemmer(dto, seksjon))
            }
        }

        data.tilleggsopplysninger?.let { dto ->
            definisjon.seksjoner["tilleggsopplysningerArbeidstaker"]?.let { seksjon ->
                builder.append(byggTilleggsopplysninger(dto, seksjon))
            }
        }

        data.vedlegg?.let { dto ->
            definisjon.seksjoner["vedleggArbeidstaker"]?.let { seksjon ->
                builder.append(byggVedleggValg(dto, seksjon))
            }
        }

        return builder.toString()
    }

    // ==================== ARBEIDSGIVER ====================

    fun byggArbeidsgiverSeksjoner(
        data: UtsendtArbeidstakerArbeidsgiversSkjemaDataDto,
        definisjon: SkjemaDefinisjonDto
    ): String {
        val builder = StringBuilder()

        data.utsendingsperiodeOgLand?.let { dto ->
            definisjon.seksjoner["utsendingsperiodeOgLand"]?.let { seksjon ->
                builder.append(byggUtsendingsperiodeOgLand(dto, seksjon))
            }
        }

        data.arbeidsgiverensVirksomhetINorge?.let { dto ->
            definisjon.seksjoner["arbeidsgiverensVirksomhetINorge"]?.let { seksjon ->
                builder.append(byggArbeidsgiverensVirksomhetINorge(dto, seksjon))
            }
        }

        data.utenlandsoppdraget?.let { dto ->
            definisjon.seksjoner["utenlandsoppdragetArbeidsgiver"]?.let { seksjon ->
                builder.append(byggUtenlandsoppdragetArbeidsgiver(dto, seksjon))
            }
        }

        data.arbeidsstedIUtlandet?.let { dto ->
            builder.append(byggArbeidsstedIUtlandet(dto, definisjon, data.utsendingsperiodeOgLand?.utsendelseLand))
        }

        data.arbeidstakerensLonn?.let { dto ->
            definisjon.seksjoner["arbeidstakerensLonn"]?.let { seksjon ->
                builder.append(byggArbeidstakerensLonn(dto, seksjon))
            }
        }

        data.tilleggsopplysninger?.let { dto ->
            definisjon.seksjoner["tilleggsopplysningerArbeidsgiver"]?.let { seksjon ->
                builder.append(byggTilleggsopplysninger(dto, seksjon))
            }
        }

        data.vedlegg?.let { dto ->
            definisjon.seksjoner["vedleggArbeidsgiver"]?.let { seksjon ->
                builder.append(byggVedleggValg(dto, seksjon))
            }
        }


        return builder.toString()
    }

    private fun byggArbeidsgiverensVirksomhetINorge(
        data: ArbeidsgiverensVirksomhetINorgeDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("erArbeidsgiverenOffentligVirksomhet", data.erArbeidsgiverenOffentligVirksomhet)
            felt("erArbeidsgiverenBemanningsEllerVikarbyraa", data.erArbeidsgiverenBemanningsEllerVikarbyraa)
            felt("opprettholderArbeidsgiverenVanligDrift", data.opprettholderArbeidsgiverenVanligDrift)
            felt("antallAdministrativtAnsatte", data.antallAdministrativtAnsatte)
            felt("antallUtsendteArbeidstakere", data.antallUtsendteArbeidstakere)
            felt("andelAnsatteRekruttertINorge", data.andelAnsatteRekruttertINorge?.let { "$it %" })
            felt("andelOmsetningINorge", data.andelOmsetningINorge?.let { "$it %" })
            felt("andelOppdragUtfortINorge", data.andelOppdragUtfortINorge?.let { "$it %" })
            felt("andelOppdragskontrakterInngattINorge", data.andelOppdragskontrakterInngattINorge?.let { "$it %" })
        }
    }

    private fun byggUtenlandsoppdragetArbeidsgiver(
        data: UtenlandsoppdragetDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("arbeidsgiverHarOppdragILandet", data.arbeidsgiverHarOppdragILandet)
            felt("arbeidstakerBleAnsattForUtenlandsoppdraget", data.arbeidstakerBleAnsattForUtenlandsoppdraget)
            felt("arbeidstakerForblirAnsattIHelePerioden", data.arbeidstakerForblirAnsattIHelePerioden)
            felt("arbeidstakerErstatterAnnenPerson", data.arbeidstakerErstatterAnnenPerson)
            felt(
                "arbeidstakerVilJobbeForVirksomhetINorgeEtterOppdraget",
                data.arbeidstakerVilJobbeForVirksomhetINorgeEtterOppdraget
            )
            felt("utenlandsoppholdetsBegrunnelse", data.utenlandsoppholdetsBegrunnelse)
            felt("ansettelsesforholdBeskrivelse", data.ansettelsesforholdBeskrivelse)
            felt("forrigeArbeidstakerUtsendelsePeriode", data.forrigeArbeidstakerUtsendelsePeriode)
        }
    }

    private fun byggArbeidstakerensLonn(
        data: ArbeidstakerensLonnDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt(
                "arbeidsgiverBetalerAllLonnOgNaturaytelserIUtsendingsperioden",
                data.arbeidsgiverBetalerAllLonnOgNaturaytelserIUtsendingsperioden
            )
            felt("virksomheterSomUtbetalerLonnOgNaturalytelser", data.virksomheterSomUtbetalerLonnOgNaturalytelser)
        }
    }

    private fun byggArbeidsstedIUtlandet(
        data: ArbeidsstedIUtlandetDto,
        definisjon: SkjemaDefinisjonDto,
        utsendelseLand: List<LandKode>? = null,
        paLandSeksjon: String = "arbeidsstedPaLand"
    ): String {
        val builder = StringBuilder()

        // På land uten hjemmekontorsvar kjennetegner flyten med skjult typevalg.
        // PDF-en skal ikke vise arbeidsstedstypen som et eget svar i denne flyten.
        val typevalgVist = data.arbeidsstedType != ArbeidsstedType.PA_LAND || data.paLand?.erHjemmekontor != null
        if (typevalgVist) {
            definisjon.seksjoner["arbeidsstedIUtlandet"]?.let { seksjon ->
                builder.append(byggSeksjon(seksjon) {
                    felt("arbeidsstedType", data.arbeidsstedType)
                })
            }
        }

        // Subtype-spesifikke seksjoner
        when (data.arbeidsstedType) {
            ArbeidsstedType.PA_LAND -> data.paLand?.let { dto ->
                definisjon.seksjoner[paLandSeksjon]?.let { seksjon ->
                    builder.append(byggArbeidsstedPaLand(dto, seksjon, utsendelseLand))
                }
            }

            ArbeidsstedType.OFFSHORE -> data.offshore?.let { dto ->
                definisjon.seksjoner["arbeidsstedOffshore"]?.let { seksjon ->
                    builder.append(byggArbeidsstedOffshore(dto, seksjon))
                }
            }

            ArbeidsstedType.PA_SKIP -> data.paSkip?.let { dto ->
                definisjon.seksjoner["arbeidsstedPaSkip"]?.let { seksjon ->
                    builder.append(byggArbeidsstedPaSkip(dto, seksjon))
                }
            }

            ArbeidsstedType.OM_BORD_PA_FLY -> data.omBordPaFly?.let { dto ->
                definisjon.seksjoner["arbeidsstedOmBordPaFly"]?.let { seksjon ->
                    builder.append(byggArbeidsstedOmBordPaFly(dto, seksjon))
                }
            }
        }

        return builder.toString()
    }

    /** Arbeidsstedene vises i samme rekkefølge som landene i utsendingsperioden. */
    private fun byggArbeidsstedPaLand(
        data: PaLandDto,
        seksjon: SeksjonDefinisjonDto,
        utsendelseLand: List<LandKode>? = null
    ): String {
        val rekkefølge = utsendelseLand.orEmpty()
        val arbeidssteder = data.arbeidssteder.sortedBy { arbeidssted ->
            rekkefølge.indexOf(arbeidssted.land).takeIf { it >= 0 } ?: rekkefølge.size
        }
        return byggSeksjon(seksjon) {
            felt("navnPaVirksomhet", data.navnPaVirksomhet)
            arbeidssteder.forEach { arbeidssted ->
                feltForLand("fastEllerVekslendeArbeidssted", arbeidssted.fastEllerVekslendeArbeidssted, arbeidssted.land)
                if (arbeidssted.fastEllerVekslendeArbeidssted == FastEllerVekslendeArbeidssted.FAST) {
                    arbeidssted.fastArbeidssted?.let { adresse ->
                        felt("vegadresse", adresse.vegadresse)
                        felt("nummer", adresse.nummer)
                        felt("postkode", adresse.postkode)
                        felt("bySted", adresse.bySted)
                    }
                    felt("land", arbeidssted.land)
                }
            }
            felt("erHjemmekontor", data.erHjemmekontor)
        }
    }

    private fun byggArbeidsstedOffshore(
        data: OffshoreDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("navnPaVirksomhet", data.navnPaVirksomhet)
            felt("navnPaInnretning", data.navnPaInnretning)
            felt("typeInnretning", data.typeInnretning)
            felt("sokkelLand", data.sokkelLand)
        }
    }

    private fun byggArbeidsstedPaSkip(
        data: PaSkipDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("navnPaVirksomhet", data.navnPaVirksomhet)
            felt("navnPaSkip", data.navnPaSkip)
            felt("yrketTilArbeidstaker", data.yrketTilArbeidstaker)
            felt("seilerI", data.seilerI)
            felt("flaggland", data.flaggland)
            felt("territorialfarvannLand", data.territorialfarvannLand)
        }
    }

    private fun byggArbeidsstedOmBordPaFly(
        data: OmBordPaFlyDto,
        seksjon: SeksjonDefinisjonDto
    ): String {
        return byggSeksjon(seksjon) {
            felt("navnPaVirksomhet", data.navnPaVirksomhet)
            felt("hjemmebaseLand", data.hjemmebaseLand)
            felt("hjemmebaseNavn", data.hjemmebaseNavn)
            felt("erVanligHjemmebase", data.erVanligHjemmebase)
            felt("vanligHjemmebaseLand", data.vanligHjemmebaseLand)
            felt("vanligHjemmebaseNavn", data.vanligHjemmebaseNavn)
        }
    }

    // ==================== HELPERS ====================

    private fun byggSeksjon(
        seksjon: SeksjonDefinisjonDto,
        block: SeksjonBuilder.() -> Unit
    ): String {
        val builder = SeksjonBuilder(seksjon, feltRenderer)
        builder.block()
        return builder.build()
    }

    /**
     * Builder for å bygge en seksjon med felter.
     */
    class SeksjonBuilder(
        private val seksjon: SeksjonDefinisjonDto,
        private val feltRenderer: FeltRenderer
    ) {
        private val svar = mutableListOf<String>()

        fun felt(feltNavn: String, verdi: Any?) {
            if (verdi == null) return

            seksjon.felter[feltNavn]?.let { feltDef ->
                val feltHtml = feltRenderer.render(feltDef, verdi)
                if (feltHtml.isNotBlank()) {
                    svar.add(feltHtml)
                }
            }
        }

        /** Som [felt], men setter inn landnavnet der ledeteksten har plassholderen {land}. */
        fun feltForLand(feltNavn: String, verdi: Any?, land: LandKode) {
            if (verdi == null) return

            seksjon.felter[feltNavn]?.let { feltDef ->
                val landnavn = land.hentNavn(feltRenderer.språk)
                val feltHtml = feltRenderer.render(feltDef.medLandILedetekst(landnavn), verdi)
                if (feltHtml.isNotBlank()) {
                    svar.add(feltHtml)
                }
            }
        }

        fun feltDirekte(label: String, verdi: String) {
            svar.add(feltRenderer.renderEnkeltFelt(label, verdi))
        }

        /**
         * Første svar grupperes med overskriften i «form-summary-start» som har
         * `page-break-inside: avoid` i CSS-en. Det sikrer at overskriften aldri
         * havner alene nederst på en side. Resten av svarene ligger i
         * «form-summary-answers» som kan brytes fritt over sider.
         */
        fun build(): String {
            val førsteSvar = svar.firstOrNull().orEmpty()
            val resterendeSvar = svar.drop(1).joinToString("")

            return """
                <div class="form-summary">
                    <div class="form-summary-start">
                        <div class="form-summary-header">
                            <h3 class="form-summary-heading">${escapeHtml(seksjon.tittel)}</h3>
                        </div>
                        $førsteSvar
                    </div>
                    <div class="form-summary-answers">$resterendeSvar</div>
                </div>
            """.trimIndent()
        }

        private fun escapeHtml(text: String): String {
            return text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")
        }
    }
}

/**
 * Formaterer en heltallsstreng som kronebeløp med språkets tusenskilletegn og " kr"-suffiks.
 * Eksempel: "1234567" → "1 234 567 kr" (nb/nn) eller "1,234,567 kr" (en)
 */
private fun String.formaterSomKroner(språk: Språk): String {
    val tall = trim().toLongOrNull() ?: return this
    val locale = when (språk) {
        Språk.NORSK_BOKMAL, Språk.NYNORSK -> java.util.Locale.forLanguageTag("no-NO")
        Språk.ENGELSK -> java.util.Locale.forLanguageTag("en-GB")
    }
    val formatert = java.text.NumberFormat.getNumberInstance(locale).format(tall)
    return "$formatert kr"
}
