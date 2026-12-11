package no.nav.melosys.skjema.types.felles

data class OrganisasjonDto(
    val orgnr: String,
    val navn: String,
    val organisasjonsform: String,
    /** Enheten rett over i Altinn-hierarkiet, f.eks. juridisk enhet eller organisasjonsledd for en underenhet. */
    val overordnetEnhet: SimpleOrganisasjonDto? = null
)
