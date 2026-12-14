package no.nav.dagpenger.pdf.generator

import com.sun.net.httpserver.HttpServer
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import no.nav.dagpenger.pdf.html.lagHtml
import no.nav.dagpenger.pdf.les
import no.nav.dagpenger.pdf.skrivTilFil
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.junit.jupiter.api.Test
import org.verapdf.gf.foundry.VeraGreenfieldFoundryProvider
import org.verapdf.pdfa.Foundries
import org.verapdf.pdfa.flavours.PDFAFlavour
import org.verapdf.pdfa.results.TestAssertion
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO

internal class PdfBuilderTest {
    @Test
    fun `Skal håntere HTML med spesialtegn`() {
        val html = "/html/spesialtegn.html".les()
        shouldNotThrowAny {
            val pdf = PdfBuilder.lagPdf(html)
            pdf.skrivTilFil("build/spesialtegn.pdf")
        }
    }

    @Test
    fun `Kan lage PDF som møter PdfA og UA-standardene fra enkel HTML`() {
        val htmlBody = "/html/enkel.html".les()
        val html =
            lagHtml(sakId = "149520214", htmlBody = htmlBody).also {
                it.skrivTilFil("build/test.html")
            }
        VeraGreenfieldFoundryProvider.initialise()
        Foundries.defaultInstance().use { foundry ->
            val pdf = PdfBuilder.lagPdf(html)
            val pdfInputStream =
                ByteArrayInputStream(
                    pdf,
                )
            val validator = foundry.createValidator(PDFAFlavour.PDFA_2_U, true)
            foundry.createParser(pdfInputStream, PDFAFlavour.PDFA_2_U).also { parser ->
                val result =
                    validator
                        .validate(parser)
                        .testAssertions
                        .filter {
                            it.status == TestAssertion.Status.FAILED
                        }.distinctBy { it.ruleId }
                withClue(
                    "PDF-A verifisering feiler på :\n ${result.map { it.ruleId }}," +
                        " se https://github.com/veraPDF/veraPDF-validation-profiles/wiki/PDFA-Parts-2-and-3-rules/",
                ) {
                    result.isEmpty().shouldBeTrue()
                }
            }

            pdf.skrivTilFil("build/test.pdf")
        }
    }

    @Test
    fun `Henter ikke ressurser over http`() {
        val antallKall = AtomicInteger(0)
        val server =
            HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
                createContext("/") { exchange ->
                    antallKall.incrementAndGet()
                    exchange.sendResponseHeaders(404, -1)
                    exchange.close()
                }
                start()
            }
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val html =
                """
                <html><head><link rel="stylesheet" href="$base/stil.css"/></head>
                <body>
                <img src="$base/bilde.png" alt="bilde"/>
                <div style="background-image: url('$base/bakgrunn.png')">tekst</div>
                </body></html>
                """.trimIndent()

            PdfBuilder.lagPdf(html)

            antallKall.get() shouldBe 0
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `Henter ikke ressurser fra filsystemet`() {
        val bildefil = Files.createTempFile("bilde", ".png").toFile().apply { deleteOnExit() }
        ImageIO.write(BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", bildefil)
        val html = """<html><body><img src="${bildefil.toURI()}" alt="bilde"/></body></html>"""

        val pdf = PdfBuilder.lagPdf(html)

        bilderI(pdf).shouldBeEmpty()
    }

    private fun bilderI(pdf: ByteArray): List<PDImageXObject> =
        Loader.loadPDF(pdf).use { dokument ->
            dokument.pages.flatMap { side ->
                side.resources.xObjectNames.mapNotNull { side.resources.getXObject(it) as? PDImageXObject }
            }
        }
}
