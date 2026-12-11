package no.nav.dagpenger.pdf.auth

import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTCredential
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt

private val logger = KotlinLogging.logger {}

const val AZURE_AD_MASKIN = "azureAd-maskin"

fun Application.authConfig() {
    install(Authentication) {
        jwt(AZURE_AD_MASKIN) {
            verifier(AzureAd)
            validate { jwtClaims ->
                jwtClaims.måVæreApp()
                JWTPrincipal(jwtClaims.payload)
            }
        }
    }
}

private fun JWTCredential.måVæreApp() {
    val erApp = this.payload.claims["idtyp"]?.asString() == "app"
    if (!erApp) {
        val errorMessage = "Credential inneholder ikke idtyp med verdi app"
        logger.warn { errorMessage }
        throw IllegalAccessException(errorMessage)
    }
}
