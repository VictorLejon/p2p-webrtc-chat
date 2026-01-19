plugins {
    application
}

dependencies {
    implementation(project(":common"))
    implementation("org.bouncycastle:bcprov-jdk18on:1.78.1")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.78.1")
}

application {
    mainClass.set("com.lejon.pki.PkiMain")
}