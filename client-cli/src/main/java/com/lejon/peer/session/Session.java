package com.lejon.peer.session;

import java.nio.file.Path;
import java.security.cert.X509Certificate;
import java.util.Map;
import com.lejon.common.Envelope;
import com.lejon.common.Json;
import com.lejon.peer.Args;
import com.lejon.peer.crypto.KeyMaterial;
import com.lejon.peer.crypto.PemCodec;
import com.lejon.peer.crypto.Verifier;
import com.lejon.peer.signaling.SignalingClient;
import com.lejon.peer.webrtc.WebRtcObserver;

import dev.onvoid.webrtc.CreateSessionDescriptionObserver;
import dev.onvoid.webrtc.PeerConnectionFactory;
import dev.onvoid.webrtc.PeerConnectionObserver;
import dev.onvoid.webrtc.RTCAnswerOptions;
import dev.onvoid.webrtc.RTCConfiguration;
import dev.onvoid.webrtc.RTCDataChannel;
import dev.onvoid.webrtc.RTCDataChannelInit;
import dev.onvoid.webrtc.RTCIceCandidate;
import dev.onvoid.webrtc.RTCOfferOptions;
import dev.onvoid.webrtc.RTCPeerConnection;
import dev.onvoid.webrtc.RTCSdpType;
import dev.onvoid.webrtc.RTCSessionDescription;
import dev.onvoid.webrtc.SetSessionDescriptionObserver;

public class Session {

    private boolean isOfferer = false;

    private SignalingClient signaling;
    private PeerConnectionFactory factory;
    private RTCConfiguration rtcConfig;
    private String room;
    private String id;

    private KeyMaterial key;

    private Chat chat; 
    private Verifier verifier;

    private RTCPeerConnection peer;

    public Session(Args args, SignalingClient signaling, PeerConnectionFactory factory, RTCConfiguration cfg, KeyMaterial key) {
        this.signaling = signaling;
        this.factory = factory;
        this.rtcConfig = cfg;
        this.room = args.room();
        this.id = args.id();
        this.key = key;

        this.verifier = new Verifier(Verifier.loadPemCert(Path.of(args.caCert())));
        this.chat = new Chat(_v -> sendIdentity(), _text -> onDChannelText(_text), _g -> close(), this.id, this.room);
    }

    public void start() throws Exception {
        // Register handler and connect
        signaling.onEnvelope(env -> onSignal(env));
        signaling.connect();

        // Create PeerConnection
        WebRtcObserver webRtcObserver = new WebRtcObserver(
            this::sendIce,
            this::onDataChannel,
            state -> System.out.println("[PeerConnection]" + state)
        );

        PeerConnectionObserver observer = webRtcObserver.observer();
        this.peer = factory.createPeerConnection(this.rtcConfig, observer);

        // Try to join room
        signaling.send(new Envelope("JOIN", this.room, this.id, Map.of()));
    }

    public void close(){
        signaling.close();
        factory.dispose();
        peer.close();
    }

    public void sendChat(String data){
        signaling.send(new Envelope("MESSAGE", this.room, this.id, Map.of()));
    }

    private void onSignal(Envelope env){
        switch (env.type()) {
            case "JOINED" -> handleJoined(env);
            case "WAITING" -> handleWaiting(env);
            case "READY" -> handleReady(env);
            case "OFFER" -> handleOffer(env);
            case "ANSWER" -> handleAnswer(env);
            case "PEER_LEFT" -> handlePeerLeft(env);
            case "ICE" -> handleIce(env);
            default -> handleDefaultEnv();
        }
    }

    private void printEnvelope(Envelope env){
        System.out.println("[env] " + env);
    }

    private void handleDefaultEnv() {
        System.out.println("[env] Unknown env type received");
    }

    private void handleIce(Envelope env) {
        RTCIceCandidate candidate = SignalParser.parseIceCandidate(env);
        peer.addIceCandidate(candidate);
    }

    private void handlePeerLeft(Envelope env) {
        printEnvelope(env);
        System.out.println("[client] peer Disconnected...");
        close();
    }

    private void handleAnswer(Envelope env) {
        RTCSessionDescription remoteDescription = SignalParser.parseAnswer(env);
        peer.setRemoteDescription(remoteDescription, new SetSessionDescriptionObserver() {
            @Override
            public void onSuccess() {
                System.out.println("[client] remote description set successfully");
            }
            
            @Override
            public void onFailure(String error) {
                System.err.println("[client] setRemoteDescription(offer) failed: " + error);
            }
        });
    }

    private void handleWaiting(Envelope env) {
        printEnvelope(env);
        isOfferer = true;
        System.out.println("[client] waiting for peer to join...");
    }

    private void handleJoined(Envelope env) {
        printEnvelope(env);
    }

    private void sendIce(RTCIceCandidate candidate){
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("candidate", candidate.sdp);              
        payload.put("sdpMLineIndex", candidate.sdpMLineIndex);
        if (candidate.sdpMid != null) payload.put("sdpMid", candidate.sdpMid);

        signaling.send(new Envelope("ICE", room, id, payload));
    }

    private void onDataChannel(RTCDataChannel dataChannel){
        chat.attatch(dataChannel);
    }

    private void handleReady(Envelope env) {
        printEnvelope(env);
        if (isOfferer){
            System.out.println("[client] sending ICE offer to client.");
            startOffer();
        } 
        else {
            System.out.println("[client] waiting for peer to send ICE offer...");
        }
    }

    // Receive offer path
    private void handleOffer(Envelope env) {
        printEnvelope(env);
        String sdp = SignalParser.parseSdp(env);
        
        peer.setRemoteDescription(new RTCSessionDescription(RTCSdpType.OFFER, sdp), new SetSessionDescriptionObserver() {

            @Override
            public void onSuccess() {
                System.out.println("[client] remote description set successfully");
                peer.createAnswer(new RTCAnswerOptions(), new CreateSessionDescriptionObserver() {
                    @Override
                    public void onSuccess(RTCSessionDescription answer) {
                        peer.setLocalDescription(answer, new SetSessionDescriptionObserver() {
                            @Override
                            public void onSuccess() {
                                System.out.println("[client] local description (answer) set");

                                signaling.send(new Envelope(
                                    "ANSWER",
                                    room,
                                    id,
                                    java.util.Map.of("sdp", answer.sdp)
                                ));
                            }

                            @Override
                            public void onFailure(String error) {
                                System.out.println("[client] setLocalDescription(answer) failed: " + error);
                            }
                        });
                    }

                    @Override
                    public void onFailure(String error) {
                        System.out.println("[client] createAnswer failed: " + error);
                    }
                });
            }

            @Override
            public void onFailure(String error) {
                System.out.println("[client] setRemoteDescription(offer) failed: " + error);
            }
            
        });
    }

    // Make offer path
    private void startOffer(){
        RTCDataChannel dChannel = peer.createDataChannel("chat", new RTCDataChannelInit());

        chat.attatch(dChannel);

        RTCOfferOptions options = new RTCOfferOptions();
        peer.createOffer(options, new CreateSessionDescriptionObserver() {
            @Override
            public void onSuccess(RTCSessionDescription offer){
                peer.setLocalDescription(offer, new SetSessionDescriptionObserver() {
                    @Override
                    public void onSuccess() {
                        signaling.send(new Envelope("OFFER", room, id, Map.of("sdp", offer.sdp)));
                    }

                    @Override
                    public void onFailure(String error) {
                        System.out.println("[client] setLocalDescription(offer) failed: " + error);
                    } 
                });
            }
            
            @Override
            public void onFailure(String error) {
                System.out.println("[client] createOffer failed: " + error);
            } 
        });
    }

    private void sendIdentity()  {
        String certPem = PemCodec.toCertPem(key.certificate());
        if (certPem == null){
            System.out.println("[cert] failed to encode cert");
            return;
        }
        Envelope env = new Envelope("IDENTITY", room, id, Map.of("certPem", certPem));
        String msg = Json.toJson(env);
        try {
            chat.sendRaw(msg);
        } catch (Exception e) {
            System.out.println("[cert] failed to send identity message over rtc");
            e.printStackTrace();
        }
    }

    private void onDChannelText(String text) {
        Envelope env = Json.fromJson(text, Envelope.class);
        
        switch (env.type()) {
            case "IDENTITY" -> {
                String certPem = (String) env.payload().get("certPem");
                String peerId = env.from();
                X509Certificate cert = PemCodec.parseCertPem(certPem);
                if (!verifier.verifyPeer(cert, peerId)){
                    System.out.println("[cert] peer cert rejected for id=" + peerId);
                    close();
                    return;
                }
                System.out.println("[cert] peer verified: " + peerId);

                chat.allowAndStart();
            }
            case "MSG" -> {
                String body = (String) env.payload().get("body");
                System.out.println("["+room+"] " + id + "> " + body);
                return;
            }
        }
    }

}
