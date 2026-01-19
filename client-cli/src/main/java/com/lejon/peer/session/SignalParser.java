package com.lejon.peer.session;

import com.lejon.common.Envelope;

import dev.onvoid.webrtc.RTCIceCandidate;
import dev.onvoid.webrtc.RTCSdpType;
import dev.onvoid.webrtc.RTCSessionDescription;

public class SignalParser {
    private SignalParser() {}
    
    public static String parseSdp(Envelope env){
        if (env == null || env.payload() == null) {
            System.out.println("[parser] env is null");
            return null;
        }

        Object v = env.payload().get("sdp");
        if (v == null) {
            System.out.println("[parser] payload is null");
            return null;
        }
        if (!(v instanceof String sdp) || sdp.isBlank()) {
            System.out.println("[parser] payload.sdp must be a non-empty string");
            return null;
        }
        return sdp;
    }

    public static RTCIceCandidate parseIceCandidate(Envelope env) {
        if (env == null || env.payload() == null) {
            System.out.println("[parser] env is null");
            return null;
        }

        if (env.payload() == null) {
            System.out.println("[parser] payload is null");
            return null;
        }

        Object candObj = env.payload().get("candidate");
        if (!(candObj instanceof String cand) || cand.isBlank()) {
            System.out.println("[parser] payload.candidate must be a non-empty string");
            return null;
        }

        Object midObj = env.payload().get("sdpMid");
        String mid = (midObj instanceof String s) ? s : null; // some cases can be null

        Object idxObj = env.payload().get("sdpMLineIndex");
        if (!(idxObj instanceof Number n)) {
            System.out.println("[parser] payload.sdpMLineIndex must be a number");
            return null;
        }
        int mLineIndex = n.intValue();

        return new RTCIceCandidate(mid, mLineIndex, cand);
    }

    public static RTCSessionDescription parseAnswer(Envelope env) {
        String sdp = parseSdp(env);
        if (sdp == null) {
            System.out.println("[parser] cannot parse ANSWER: missing/invalid sdp");
            return null;
        }
        return new RTCSessionDescription(RTCSdpType.ANSWER, sdp);
    }
}
