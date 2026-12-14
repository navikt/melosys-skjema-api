package no.nav.melosys.skjema.types.felles

data class OrganisasjonMedJuridiskEnhetDto(
    val organisasjon: SimpleOrganisasjonDto,
    val juridiskEnhet: SimpleOrganisasjonDto,
    /** Organisasjonen er en underenhet (virksomhet) i EREG, og ikke en juridisk enhet eller et organisasjonsledd. */
    val erUnderenhet: Boolean,
    /** Juridisk enhet har enhetstype STAT og sektorkode 6100 i EREG. */
    val erStatligArbeidsgiver: Boolean,
    /** Juridisk enhet har enhetstype norskregistrert utenlandsk foretak (NUF). */
    val erNorskregistrertUtenlandskForetak: Boolean,
    /** Antall ansatte i A-registeret for juridisk enhet. 0 når EREG ikke har registrert ansatte. */
    val antallAnsatte: Int
)