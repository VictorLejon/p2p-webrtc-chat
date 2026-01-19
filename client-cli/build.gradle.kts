plugins {
    application
}

dependencies {
    implementation(project(":common"))
    
    implementation("dev.onvoid.webrtc:webrtc-java:0.14.0")
    runtimeOnly("dev.onvoid.webrtc:webrtc-java:0.14.0:windows-x86_64")

    implementation("org.java-websocket:Java-WebSocket:1.6.0")
}

application {
    mainClass.set("com.lejon.peer.ClientMain")
}