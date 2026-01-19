package com.lejon.peer;

import java.nio.file.Path;

import com.lejon.peer.crypto.KeyMaterial;
import com.lejon.peer.session.Session;
import com.lejon.peer.signaling.SignalingClient;
import com.lejon.peer.webrtc.WebRtcPeer;

import dev.onvoid.webrtc.PeerConnectionFactory;
import dev.onvoid.webrtc.RTCConfiguration;


public class ClientMain{

    public static void main(String[] argv) throws Exception {
        Args args = Args.parse(argv);
    
        SignalingClient signaling = new SignalingClient(args.wsUrl());

        PeerConnectionFactory factory = new PeerConnectionFactory();
        RTCConfiguration cfg = WebRtcPeer.iceConfigure(args.stunUrl());

        KeyMaterial key = KeyMaterial.loadPkcs12(Path.of(args.cert()), args.pass().toCharArray());

        Session session = new Session(args, signaling, factory, cfg, key);
        session.start();
    }
}

