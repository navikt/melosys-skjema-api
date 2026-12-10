package no.nav.melosys.skjema.integrasjon.ereg.exception

class OrganisasjonEksistererIkkeException(
    @Suppress("UNUSED_PARAMETER") organisasjonsnummer: String
) : RuntimeException("Organisasjon eksisterer ikke")