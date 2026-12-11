package no.nav.dagpenger.pdf.generator

import io.kotest.matchers.shouldBe
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.toByteArray
import no.nav.dagpenger.pdf.html.lagHtml
import no.nav.dagpenger.pdf.les
import no.nav.security.mock.oauth2.MockOAuth2Server
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.io.File

class PdfGeneratorApiKtTest {
    companion object {
        private const val CLIENT_ID = "dp-behov-pdf-generator"
        private const val ISSUER_ID = "azuread"
        private val mockOAuth2Server = MockOAuth2Server()

        @JvmStatic
        @BeforeAll
        fun start() {
            mockOAuth2Server.start()
            System.setProperty("AZURE_APP_CLIENT_ID", CLIENT_ID)
            System.setProperty("AZURE_OPENID_CONFIG_ISSUER", "${mockOAuth2Server.issuerUrl(ISSUER_ID)}")
            System.setProperty("AZURE_OPENID_CONFIG_JWKS_URI", "${mockOAuth2Server.jwksUrl(ISSUER_ID)}")
        }

        @JvmStatic
        @AfterAll
        fun stop() = mockOAuth2Server.shutdown()

        private fun token(
            claims: Map<String, Any>,
            audience: String = CLIENT_ID,
        ) = mockOAuth2Server.issueToken(issuerId = ISSUER_ID, audience = audience, claims = claims).serialize()

        private val maskinToken get() = token(mapOf("idtyp" to "app"))
    }

    @Test
    fun `lage pdf via api`() {
        testApplication {
            application {
                pdfGeneratorApi()
            }

            client
                .post {
                    url(urlString = "/convert-html-to-pdf/saksnummer")
                    setBody("/html/enkel.html".les())
                }.let { httpResponse ->
                    httpResponse.status.value shouldBe 200
                    httpResponse.bodyAsChannel().toByteArray().let {
                        File("build/testApi.pdf").writeBytes(it)
                    }
                }
        }
    }

    @Test
    fun `v2 lager pdf med maskintoken`() {
        testApplication {
            application { pdfGeneratorApi() }

            val fragment = "/html/enkel.html".les()
            mapOf(
                "/v2/convert-html-to-pdf/saksnummer" to fragment,
                "/v2/convert-html-to-pdf" to lagHtml(sakId = "saksnummer", htmlBody = fragment),
            ).forEach { (path, html) ->
                client
                    .post(path) {
                        bearerAuth(maskinToken)
                        setBody(html)
                    }.status shouldBe HttpStatusCode.OK
            }
        }
    }

    @Test
    fun `v2 avviser kall uten gyldig maskintoken`() {
        testApplication {
            application { pdfGeneratorApi() }

            val ugyldigeTokens =
                listOf(
                    null,
                    token(mapOf("NAVident" to "Z999999")),
                    token(mapOf("idtyp" to "app"), audience = "en-annen-app"),
                )

            listOf("/v2/convert-html-to-pdf/saksnummer", "/v2/convert-html-to-pdf").forEach { path ->
                ugyldigeTokens.forEach { token ->
                    client
                        .post(path) {
                            token?.let { bearerAuth(it) }
                            setBody("/html/enkel.html".les())
                        }.status shouldBe HttpStatusCode.Unauthorized
                }
            }
        }
    }
}
