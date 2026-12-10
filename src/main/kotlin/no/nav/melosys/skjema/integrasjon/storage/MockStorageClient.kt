package no.nav.melosys.skjema.integrasjon.storage

import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

private val log = KotlinLogging.logger { }

/**
 * Storage-klient som lagrer vedlegg via melosys-mock (lokal utvikling).
 * Brukes i `local`-profil — sender ingen trafikk ut av PC-en.
 */
@Service
@Profile("local")
class MockStorageClient(
    @param:Value("\${vedlegg.mock-storage-url}") private val baseUrl: String,
    restClientBuilder: RestClient.Builder
) : VedleggStorageClient {

    private val restClient: RestClient = restClientBuilder.baseUrl(baseUrl).build()

    override fun lastOpp(storageReferanse: String, data: ByteArray, contentType: String) {
        log.info { "Mock-storage: laster opp vedlegg (${data.size} bytes)" }
        restClient.put()
            .uri { it.queryParam("ref", storageReferanse).build() }
            .contentType(MediaType.parseMediaType(contentType))
            .body(data)
            .retrieve()
            .toBodilessEntity()
    }

    override fun slett(storageReferanse: String) {
        log.info { "Mock-storage: sletter vedlegg" }
        restClient.delete()
            .uri { it.queryParam("ref", storageReferanse).build() }
            .retrieve()
            .toBodilessEntity()
    }

    override fun hent(storageReferanse: String): ByteArray {
        log.info { "Mock-storage: henter vedlegg" }
        return restClient.get()
            .uri { it.queryParam("ref", storageReferanse).build() }
            .retrieve()
            .body(ByteArray::class.java) ?: error("Vedlegg ikke funnet i mock-storage")
    }
}
