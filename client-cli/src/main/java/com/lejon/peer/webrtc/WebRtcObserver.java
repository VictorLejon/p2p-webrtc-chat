package com.lejon.peer.webrtc;

import java.util.function.Consumer;
import dev.onvoid.webrtc.PeerConnectionObserver;
import dev.onvoid.webrtc.RTCDataChannel;
import dev.onvoid.webrtc.RTCIceCandidate;
import dev.onvoid.webrtc.RTCIceConnectionState;
import dev.onvoid.webrtc.RTCPeerConnectionState;

public class WebRtcObserver {
    
    private final PeerConnectionObserver observer;
    
    public WebRtcObserver(Consumer<RTCIceCandidate> iceOut, Consumer<RTCDataChannel> onDataChannel, Consumer<String> onState){
        this.observer = new PeerConnectionObserver() {
            @Override
            public void onIceCandidate(RTCIceCandidate candidate){
                iceOut.accept(candidate);
            }

            @Override
            public void onDataChannel(RTCDataChannel dataChannel){
                onDataChannel.accept(dataChannel);
            }

            @Override
            public void onConnectionChange(RTCPeerConnectionState state){
                onState.accept("[rtc] state -> " + state);
            }

            @Override
            public void onIceConnectionChange(RTCIceConnectionState state) {
                onState.accept("[ice] state -> " + state);
            }
        };
    }

    public PeerConnectionObserver observer() {
        return observer;
    }

}
