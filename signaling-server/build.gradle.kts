plugins {
    application
}

dependencies {
    implementation(project(":common"))
    implementation("org.java-websocket:Java-WebSocket:1.6.0")
}

application {
    mainClass.set("com.lejon.server.ServerMain")
}