package com.lejon.peer.webrtc;

import dev.onvoid.webrtc.PeerConnectionFactory;
import dev.onvoid.webrtc.PeerConnectionObserver;
import dev.onvoid.webrtc.RTCConfiguration;
import dev.onvoid.webrtc.RTCIceServer;
import dev.onvoid.webrtc.RTCPeerConnection;

public class WebRtcPeer {

    private final RTCPeerConnection peerConnection;

    public WebRtcPeer(PeerConnectionFactory factory, RTCConfiguration config, PeerConnectionObserver observer){
        this.peerConnection = factory.createPeerConnection(config, observer);

        // Fail state
        if (this.peerConnection == null) throw new IllegalStateException("CreatePeerConnection returned null");
    }

    public static RTCConfiguration iceConfigure(String stunUrl){
        RTCConfiguration config = new RTCConfiguration();
        RTCIceServer iceServer = new RTCIceServer();
        iceServer.urls.add(stunUrl);
        config.iceServers.add(iceServer);
        return config;
    }

    public RTCPeerConnection connection(){
        return peerConnection;
    }

    public void close(){
        this.peerConnection.close();
    }
}
