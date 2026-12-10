package no.nav.melosys.skjema.integrasjon.clamav

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.containing
import com.github.tomakehurst.wiremock.client.WireMock.notContaining
import com.github.tomakehurst.wiremock.client.WireMock.put
import com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.string.shouldNotContain
import no.nav.melosys.skjema.ApiTestBase
import no.nav.melosys.skjema.exception.VedleggVirusFunnetException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.mock.web.MockMultipartFile

class ClamAvClientNaisTest : ApiTestBase() {

    @Autowired
    private lateinit var clamAvClientNais: ClamAvClientNais

    @Autowired
    private lateinit var wireMockServer: WireMockServer

    private lateinit var listAppender: ListAppender<ILoggingEvent>
    private lateinit var clamAvLogger: Logger

    @BeforeEach
    fun setup() {
        clamAvLogger = LoggerFactory.getLogger("no.nav.melosys.skjema.integrasjon.clamav") as Logger
        listAppender = ListAppender<ILoggingEvent>().apply { start() }
        clamAvLogger.addAppender(listAppender)
    }

    @AfterEach
    fun teardown() {
        clamAvLogger.detachAppender(listAppender)
        wireMockServer.resetAll()
    }

    private fun testFil(filnavn: String = "ola-nordmann-01019012345.pdf") = MockMultipartFile(
        "fil",
        filnavn,
        "application/pdf",
        "%PDF-1.4 test content".toByteArray()
    )

    private fun verifiserIngenFilnavnILogg(filnavn: String) {
        listAppender.list.shouldNotBeEmpty()
        listAppender.list.forEach { event ->
            event.formattedMessage shouldNotContain filnavn
        }
    }

    @Test
    fun `scan sender fil som multipart-request uten originalt filnavn og godtar OK-respons`() {
        val sensitivtFilnavn = "ola-nordmann-01019012345.pdf"
        wireMockServer.stubFor(
            put(urlPathEqualTo("/api/v2/scan"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""[{"filename":"file","result":"OK"}]""")
                )
        )

        shouldNotThrowAny { clamAvClientNais.scan(testFil(sensitivtFilnavn)) }

        // Verifiserer at requesten faktisk bygges som multipart/form-data med fil-delen,
        // uten å sende brukerens originale filnavn til ClamAV.
        wireMockServer.verify(
            putRequestedFor(urlPathEqualTo("/api/v2/scan"))
                .withHeader("Content-Type", containing("multipart/form-data"))
                .withRequestBody(containing("file1"))
                .withRequestBody(containing("""filename="file""""))
                .withRequestBody(notContaining(sensitivtFilnavn))
        )

        verifiserIngenFilnavnILogg(sensitivtFilnavn)
    }

    @Test
    fun `scan kaster VedleggVirusFunnetException naar ClamAV melder FOUND uten aa logge filnavn`() {
        val sensitivtFilnavn = "ola-nordmann-01019012345.pdf"
        wireMockServer.stubFor(
            put(urlPathEqualTo("/api/v2/scan"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""[{"filename":"$sensitivtFilnavn","result":"FOUND"}]""")
                )
        )

        shouldThrow<VedleggVirusFunnetException> { clamAvClientNais.scan(testFil(sensitivtFilnavn)) }
        verifiserIngenFilnavnILogg(sensitivtFilnavn)
    }

    @Test
    fun `scan kaster VedleggVirusFunnetException naar ClamAV melder ERROR uten aa logge filnavn`() {
        val sensitivtFilnavn = "ola-nordmann-01019012345.pdf"
        wireMockServer.stubFor(
            put(urlPathEqualTo("/api/v2/scan"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""[{"filename":"$sensitivtFilnavn","result":"ERROR"}]""")
                )
        )

        shouldThrow<VedleggVirusFunnetException> { clamAvClientNais.scan(testFil(sensitivtFilnavn)) }
        verifiserIngenFilnavnILogg(sensitivtFilnavn)
    }

    @Test
    fun `scan kaster VedleggVirusFunnetException ved tomt svar uten aa logge filnavn`() {
        val sensitivtFilnavn = "ola-nordmann-01019012345.pdf"
        wireMockServer.stubFor(
            put(urlPathEqualTo("/api/v2/scan"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("[]")
                )
        )

        shouldThrow<VedleggVirusFunnetException> { clamAvClientNais.scan(testFil(sensitivtFilnavn)) }
        verifiserIngenFilnavnILogg(sensitivtFilnavn)
    }
}

