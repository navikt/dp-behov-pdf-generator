plugins {
    id("common")
    application
    alias(libs.plugins.shadow.jar)
}

dependencies {
    implementation(libs.rapids.and.rivers)
    implementation(libs.konfig)
    implementation(libs.kotlin.logging)
    implementation(libs.bundles.ktor.server)
    implementation(libs.bundles.ktor.client)
    implementation("no.nav.dagpenger:oauth2-klient:2026.11.12-12.16.6c115ef19241")
    implementation("io.prometheus:prometheus-metrics-core:1.10.0")

    implementation("io.github.openhtmltopdf:openhtmltopdf-pdfbox:1.2.5")
    implementation("io.github.openhtmltopdf:openhtmltopdf-svg-support:1.2.4")
    implementation("commons-io:commons-io:2.22.0") // For å fikse CVE-2024-47554 i openhtmltopdf-svg-support:1.1.22
    implementation("org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0")
    implementation("org.jsoup:jsoup:1.24.1")

    testImplementation("de.redsix:pdfcompare:1.2.13")
    testImplementation("org.verapdf:validation-model:1.30.4")
    testImplementation("io.ktor:ktor-server-test-host-jvm:${libs.versions.ktor.get()}")
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.mockk)
    testImplementation(libs.mock.oauth2.server)
    testImplementation(libs.bundles.kotest.assertions)
    testImplementation(libs.bundles.naisful.rapid.and.rivers.test)
}

application {
    mainClass.set("no.nav.dagpenger.pdf.AppKt")
}
