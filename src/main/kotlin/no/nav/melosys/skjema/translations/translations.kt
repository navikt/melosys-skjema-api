package no.nav.melosys.skjema.translations

import no.nav.melosys.skjema.translations.dto.ArbeidsgiverensVirksomhetINorgeTranslation
import no.nav.melosys.skjema.translations.dto.ArbeidssituasjonTranslation
import no.nav.melosys.skjema.translations.dto.ArbeidsstedIUtlandetTranslation
import no.nav.melosys.skjema.translations.dto.ArbeidstakerensLonnTranslation
import no.nav.melosys.skjema.translations.dto.ErrorMessageTranslation
import no.nav.melosys.skjema.translations.dto.ErrorMessageTranslations
import no.nav.melosys.skjema.translations.dto.FellesTranslation
import no.nav.melosys.skjema.translations.dto.OmBordPaFlyTranslation
import no.nav.melosys.skjema.translations.dto.PaLandTranslation
import no.nav.melosys.skjema.translations.dto.PaSkipTranslation
import no.nav.melosys.skjema.translations.dto.PeriodeTranslation
import no.nav.melosys.skjema.translations.dto.SkatteforholdOgInntektTranslation
import no.nav.melosys.skjema.translations.dto.TilleggsopplysningerTranslation
import no.nav.melosys.skjema.translations.dto.UtenlandsoppdragetArbeidstakerTranslation
import no.nav.melosys.skjema.translations.dto.UtsendingsperiodeOgLandTranslation
import no.nav.melosys.skjema.translations.dto.UtenlandsoppdragetTranslation

val TRANSLATIONS = ErrorMessageTranslations(
    no = ErrorMessageTranslation(
        arbeidsgiverensVirksomhetINorgeTranslation = ArbeidsgiverensVirksomhetINorgeTranslation(
            statligVirksomhetSkalIkkeOppgiBemanningsbyraa = "Statlige virksomheter skal ikke oppgi om de er bemannings- eller vikarbyrå",
            statligVirksomhetSkalIkkeOppgiVanligDrift = "Statlige virksomheter skal ikke oppgi vanlig drift",
            maaOppgiOmBemanningsbyraa = "Du må oppgi om arbeidsgiver er bemannings- eller vikarbyrå",
            maaOppgiOmVanligDrift = "Du må oppgi om arbeidsgiver opprettholder vanlig drift",
            skalIkkeOppgiVanligDrift = "Vanlig drift skal ikke oppgis når foretakets samlede virksomhet oppgis",
            skalIkkeOppgiSamletVirksomhet = "Opplysninger om foretakets samlede virksomhet skal bare oppgis når arbeidsgiver har færre enn 20 ansatte eller er bemannings- eller vikarbyrå",
            antallMaaVaereNullEllerMer = "Antallet må være 0 eller høyere",
            andelMaaVaereMellom0Og100 = "Andelen må være mellom 0 og 100 prosent"
        ),
        arbeidssituasjonTranslation = ArbeidssituasjonTranslation(
            maaOppgiAktivitetFoerUtsending = "Du må oppgi aktivitet i måneden før utsendingen",
            maaOppgiMinstEnVirksomhet = "Du må oppgi minst én virksomhet",
            lonnetArbeidFoerUtsendingSkalIkkeOppgis = "Lønnet arbeid før utsendingen skal ikke oppgis for statsansatt",
            aktivitetFoerUtsendingSkalIkkeOppgis = "Aktivitet i måneden før utsendingen skal ikke oppgis for statsansatt"
        ),
        arbeidsstedIUtlandetTranslation = ArbeidsstedIUtlandetTranslation(
            maaOppgiArbeidsstedPaLand = "Du må oppgi arbeidssted på land",
            maaOppgiOffshoreArbeidssted = "Du må oppgi offshore arbeidssted",
            maaOppgiArbeidsstedPaSkip = "Du må oppgi arbeidssted på skip",
            maaOppgiArbeidsstedOmBordPaFly = "Du må oppgi arbeidssted om bord på fly",
            arbeidsstedSkalIkkeOppgis = "Arbeidssted i utlandet skal ikke oppgis i denne delen av søknaden"
        ),
        omBordPaFlyTranslation = OmBordPaFlyTranslation(
            vanligHjemmebaseLandSkalIkkeOppgis = "Vanlig hjemmebase land skal ikke oppgis",
            vanligHjemmebaseNavnSkalIkkeOppgis = "Vanlig hjemmebase navn skal ikke oppgis",
            maaOppgiVanligHjemmebaseLand = "Du må oppgi vanlig hjemmebase land",
            maaOppgiVanligHjemmebaseNavn = "Du må oppgi vanlig hjemmebase navn"
        ),
        paLandTranslation = PaLandTranslation(
            maaOppgiFastArbeidssted = "Du må oppgi fast arbeidssted",
            fastArbeidsstedSkalIkkeOppgis = "Fast arbeidssted skal ikke oppgis",
            hjemmekontorSkalIkkeOppgis = "Hjemmekontor skal ikke oppgis for statlig arbeidsgiver",
            maaOppgiEttArbeidsstedPerLand = "Du må oppgi arbeidssted for hvert land arbeidet skal utføres i"
        ),
        paSkipTranslation = PaSkipTranslation(
            duMaOppgiFlaggland = "Du må oppgi flaggland for skip i internasjonalt farvann",
            territorialfarvannLandSkalIkkeOppgis = "Territorialfarvann land skal ikke oppgis for internasjonalt farvann",
            duMaOppgiTerritorialfarvannLand = "Du må oppgi territorialfarvann land",
            flagglandSkalIkkeOppgis = "Flaggland skal ikke oppgis for territorialfarvann"
        ),
        arbeidstakerensLonnTranslation = ArbeidstakerensLonnTranslation(
            virksomheterSkalIkkeOppgis = "Virksomheter som utbetaler lønn skal ikke oppgis når arbeidsgiver betaler alt",
            maaOppgiVirksomheter = "Du må oppgi virksomheter som utbetaler lønn og naturalytelser"
        ),
        periodeTranslation = PeriodeTranslation(
            fraDatoMaaVaereFoerTilDato = "Fra-dato må være før eller lik til-dato"
        ),
        skatteforholdOgInntektTranslation = SkatteforholdOgInntektTranslation(
            maaOppgiLandSomUtbetalerPengestotte = "Du må oppgi land som utbetaler pengestøtte",
            maaOppgiBelopPengestotte = "Du må oppgi beløp for pengestøtte fra andre land",
            maaOppgiBeskrivelsePengestotte = "Du må oppgi beskrivelse av pengestøtte fra andre land",
            duMaOppgiEtGyldigBelopSomErStorreEnn0 = "Du må oppgi et gyldig beløp som er større enn 0",
            maaVelgeMinstEnInntektKilde = "Du må velge minst en arbeidsinntektkilde",
            maaVelgeMinstEnInntektType = "Du må velge minst en inntekttype",
            maaOppgiInntekt = "Du må oppgi inntekt",
            maaOppgiInntektFraEgenVirksomhet = "Du må oppgi inntekter fra egen virksomhet",
            inntektSkalIkkeOppgis = "Inntekt skal ikke oppgis",
            inntektFraEgenVirksomhetSkalIkkeOppgis = "Inntekter fra egen virksomhet skal ikke oppgis",
            inntektskildeSkalIkkeOppgis = "Inntektskilde skal ikke oppgis for statsansatt",
            inntektstypeSkalIkkeOppgis = "Inntekttype skal ikke oppgis for statsansatt",
            lonnSkalIkkeOppgis = "Lønn og naturalytelser skal ikke oppgis i denne delen av søknaden",
        ),
        tilleggsopplysningerTranslation = TilleggsopplysningerTranslation(
            maaOppgiTilleggsopplysninger = "Du må oppgi tilleggsopplysninger",
            tilleggsopplysningerSkalIkkeOppgis = "Tilleggsopplysninger skal ikke oppgis"
        ),
        utsendingsperiodeOgLandTranslation = UtsendingsperiodeOgLandTranslation(
            norgeErIkkeGyldigSomUtsendelsesland = "Norge kan ikke velges som utsendelsesland",
            maaVelgeMinstEttLand = "Du må velge minst ett land",
            sammeLandErValgtFlereGanger = "Samme land kan ikke velges flere ganger",
            bareEttLandKanVelges = "Du kan bare velge ett land"
        ),
        utenlandsoppdragetTranslation = UtenlandsoppdragetTranslation(
            duMaOppgiBegrunnelse = "Du må oppgi begrunnelse for utenlandsoppholdet",
            duMaOppgiOmArbeidstakerVilJobbeEtterOppdraget = "Du må oppgi om arbeidstaker vil jobbe for virksomhet i Norge etter oppdraget",
            duMaOppgiBeskrivelseAvAnsettelsesforhold = "Du må oppgi beskrivelse av ansettelsesforholdet",
            duMaOppgiForrigeArbeidstakerUtsendelsePeriode = "Du må oppgi forrige arbeidstakers utsendelseperiode",
            utenlandsoppdragetSkalIkkeOppgis = "Opplysninger om utenlandsoppdraget skal ikke oppgis i denne søknaden"
        ),
        utenlandsoppdragetArbeidstakerTranslation = UtenlandsoppdragetArbeidstakerTranslation(
            duMaOppgiUtsendelsesland = "Du må oppgi utsendelsesland"
        ),
        fellesTranslation = FellesTranslation(
            organisasjonsnummerHarUgyldigFormat = "Organisasjonsnummer har ugyldig format",
            organisasjonsnummerFinnesIkke = "Organisasjonsnummer finnes ikke i Enhetsregisteret",
            utenlandskOrganisasjonsnummerErForLangt = "Organisasjonsnummer eller registreringsnummer kan ikke være lengre enn 25 tegn",
            postkodeErForLang = "Postkode kan ikke være lengre enn 25 tegn. Skriv by eller sted i eget felt.",
            ugyldigFodselsellerDNummer = "Ugyldig fødsels- eller D-nummer",
            feltErPaakrevd = "Feltet er påkrevd"
        )
    ),
    en = ErrorMessageTranslation(
        arbeidsgiverensVirksomhetINorgeTranslation = ArbeidsgiverensVirksomhetINorgeTranslation(
            statligVirksomhetSkalIkkeOppgiBemanningsbyraa = "State employers should not specify whether they are staffing or temporary employment agencies",
            statligVirksomhetSkalIkkeOppgiVanligDrift = "State employers should not specify normal operations",
            maaOppgiOmBemanningsbyraa = "You must specify whether the employer is a staffing or temporary employment agency",
            maaOppgiOmVanligDrift = "You must specify whether the employer maintains normal operations",
            skalIkkeOppgiVanligDrift = "Normal operations must not be specified when information about the company's overall business is provided",
            skalIkkeOppgiSamletVirksomhet = "Information about the company's overall business should only be provided when the employer has fewer than 20 employees or is a staffing or temporary employment agency",
            antallMaaVaereNullEllerMer = "The number must be 0 or higher",
            andelMaaVaereMellom0Og100 = "The share must be between 0 and 100 percent"
        ),
        arbeidssituasjonTranslation = ArbeidssituasjonTranslation(
            maaOppgiAktivitetFoerUtsending = "You must specify activity in the month before posting",
            maaOppgiMinstEnVirksomhet = "You must specify at least one company",
            lonnetArbeidFoerUtsendingSkalIkkeOppgis = "Paid work before the posting should not be specified for state employees",
            aktivitetFoerUtsendingSkalIkkeOppgis = "Activity in the month before the posting should not be specified for state employees"
        ),
        arbeidsstedIUtlandetTranslation = ArbeidsstedIUtlandetTranslation(
            maaOppgiArbeidsstedPaLand = "You must specify workplace on land",
            maaOppgiOffshoreArbeidssted = "You must specify offshore workplace",
            maaOppgiArbeidsstedPaSkip = "You must specify workplace on ship",
            maaOppgiArbeidsstedOmBordPaFly = "You must specify workplace on board aircraft",
            arbeidsstedSkalIkkeOppgis = "Workplace abroad should not be specified in this part of the application"
        ),
        omBordPaFlyTranslation = OmBordPaFlyTranslation(
            vanligHjemmebaseLandSkalIkkeOppgis = "Regular home base country should not be specified",
            vanligHjemmebaseNavnSkalIkkeOppgis = "Regular home base name should not be specified",
            maaOppgiVanligHjemmebaseLand = "You must specify regular home base country",
            maaOppgiVanligHjemmebaseNavn = "You must specify regular home base name"
        ),
        paLandTranslation = PaLandTranslation(
            maaOppgiFastArbeidssted = "You must specify fixed workplace",
            fastArbeidsstedSkalIkkeOppgis = "Fixed workplace should not be specified",
            hjemmekontorSkalIkkeOppgis = "Home office should not be specified for state employers",
            maaOppgiEttArbeidsstedPerLand = "You must specify a workplace for each country where the work will be carried out"
        ),
        paSkipTranslation = PaSkipTranslation(
            duMaOppgiFlaggland = "You must specify flag country for ship in international waters",
            territorialfarvannLandSkalIkkeOppgis = "Territorial waters country should not be specified for international waters",
            duMaOppgiTerritorialfarvannLand = "You must specify territorial waters country",
            flagglandSkalIkkeOppgis = "Flag country should not be specified for territorial waters"
        ),
        arbeidstakerensLonnTranslation = ArbeidstakerensLonnTranslation(
            virksomheterSkalIkkeOppgis = "Companies that pay salary should not be specified when employer pays all",
            maaOppgiVirksomheter = "You must specify companies that pay salary and benefits in kind"
        ),
        periodeTranslation = PeriodeTranslation(
            fraDatoMaaVaereFoerTilDato = "From date must be before or equal to to date"
        ),
        skatteforholdOgInntektTranslation = SkatteforholdOgInntektTranslation(
            maaOppgiLandSomUtbetalerPengestotte = "You must specify country that pays financial support",
            maaOppgiBelopPengestotte = "You must specify amount for financial support from other countries",
            maaOppgiBeskrivelsePengestotte = "You must specify description of financial support from other countries",
            duMaOppgiEtGyldigBelopSomErStorreEnn0 = "You must specify a valid amount greater than 0",
            maaVelgeMinstEnInntektKilde = "You must select at least one work income source",
            maaVelgeMinstEnInntektType = "You must select at least one income type",
            maaOppgiInntekt = "You must specify income",
            maaOppgiInntektFraEgenVirksomhet = "You must specify income from own business",
            inntektSkalIkkeOppgis = "Income should not be specified",
            inntektFraEgenVirksomhetSkalIkkeOppgis = "Income from own business should not be specified",
            inntektskildeSkalIkkeOppgis = "Work income source should not be specified for state employees",
            inntektstypeSkalIkkeOppgis = "Income type should not be specified for state employees",
            lonnSkalIkkeOppgis = "Salary and benefits in kind should not be specified in this part of the application",
        ),
        tilleggsopplysningerTranslation = TilleggsopplysningerTranslation(
            maaOppgiTilleggsopplysninger = "You must provide additional information",
            tilleggsopplysningerSkalIkkeOppgis = "Additional information should not be provided"
        ),
        utsendingsperiodeOgLandTranslation = UtsendingsperiodeOgLandTranslation(
            norgeErIkkeGyldigSomUtsendelsesland = "Norway cannot be selected as posting country",
            maaVelgeMinstEttLand = "You must select at least one country",
            sammeLandErValgtFlereGanger = "The same country cannot be selected more than once",
            bareEttLandKanVelges = "You can only select one country"
        ),
        utenlandsoppdragetTranslation = UtenlandsoppdragetTranslation(
            duMaOppgiBegrunnelse = "You must provide justification for the stay abroad",
            duMaOppgiOmArbeidstakerVilJobbeEtterOppdraget = "You must specify whether employee will work for company in Norway after assignment",
            duMaOppgiBeskrivelseAvAnsettelsesforhold = "You must provide description of employment relationship",
            duMaOppgiForrigeArbeidstakerUtsendelsePeriode = "You must specify previous employee's posting period",
            utenlandsoppdragetSkalIkkeOppgis = "Information about the foreign assignment should not be provided in this application"
        ),
        utenlandsoppdragetArbeidstakerTranslation = UtenlandsoppdragetArbeidstakerTranslation(
            duMaOppgiUtsendelsesland = "You must specify posting country"
        ),
        fellesTranslation = FellesTranslation(
            organisasjonsnummerHarUgyldigFormat = "Organization number has invalid format",
            organisasjonsnummerFinnesIkke = "Organization number does not exist in the Business Register",
            utenlandskOrganisasjonsnummerErForLangt = "Organization number or registration number cannot be longer than 25 characters",
            postkodeErForLang = "Postal code cannot be longer than 25 characters. Enter the city or place in its own field.",
            ugyldigFodselsellerDNummer = "Invalid birth or D-number",
            feltErPaakrevd = "Field is required"
        )
    )
)