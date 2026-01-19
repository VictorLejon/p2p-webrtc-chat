package com.lejon.server;

import java.net.InetSocketAddress;
import java.util.Map;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import com.lejon.common.Envelope;
import com.lejon.common.Json;
import com.lejon.server.RoomHub.JoinResult;
import com.lejon.server.RoomHub.LeaveResult;

public class ServerMain {

    private static final int PORT = 8080;
    private static final String SERVER_NAME = "server";
    
    public static void main(String[] args) throws Exception {
        
        RoomHub hub = new RoomHub();

        WebSocketServer server = new SignalingServer(new InetSocketAddress(PORT), hub); 

        server.start();
    }

    private static final class SignalingServer extends WebSocketServer {

        private final RoomHub hub;

        private SignalingServer(InetSocketAddress address, RoomHub hub){
            super(address);
            this.hub = hub;
        }

        @Override
        public void onOpen(WebSocket conn, ClientHandshake handshake) {
            handleOpen(conn);
        }

        @Override
        public void onClose(WebSocket conn, int code, String reason, boolean remote) {
            handleClose(conn, code, reason, remote);
        }

        @Override
        public void onMessage(WebSocket conn, String message) {
            handleMessage(conn, message);
        }

        @Override
        public void onError(WebSocket conn, Exception err) {
            handleError(conn, err);
        }

        @Override
        public void onStart() {
            handleStart();
        }
        
        // Helpers

        // Main handlers
        private void handleClose(WebSocket conn, int code, String reason, boolean remote){
            LeaveResult lr = hub.leave(conn);

            if (lr != null && lr.remainingPeer() != null) {
                String roomName = null;
                try{ roomName = lr.roomName(); } catch (Throwable ignored) {} // Room name doesn't exist
                sendEnvelope(lr.remainingPeer(), new Envelope("PEER_LEFT", roomName, SERVER_NAME, Map.of()));
            }

            System.out.println("[close] " + safeConn(conn) + " code=" + code + " reason=" + reason + " remote=" + remote);
        }

        private void handleMessage(WebSocket conn, String raw){
            Envelope env = parseEnvelope(conn, raw);
            if (env == null) return;

            String type = env.type();
            if (type == null || type.isBlank()) {
                sendError(conn, env.room(), "Missing type");
                return;
            }

            if (type.equals("JOIN")){
                handleJoin(conn, env);
                return;
            }

            String room = hub.roomOf(conn);
            if (room == null){
                sendError(conn, null, "Must join room first");
                return;
            }

            // Normal message with already joined client -> relay
            relayToOtherPeer(conn, raw, room);
        }

        private void handleError(WebSocket conn, Exception err){
            System.out.println("[error] " + safeConn(conn) + " " + (err != null ? err.toString() : ""));
        }

        private void handleOpen(WebSocket conn){
            System.out.println("[open] " + safeConn(conn));
        }

        private void handleStart(){
            System.out.println("[start] listening on port " + getPort());
        }

        private void handleJoin(WebSocket conn, Envelope env){
            String room = env.room();
            if (room == null || room.isBlank()) {
                sendError(conn, null, "JOIN requires room");
                return;
            }

            JoinResult jr = hub.join(conn, room);
            if (!jr.ok()) {
                sendError(conn, room, "Room full");
                safeClose(conn, 1000, "Room full");
                return;
            }

            // Ack the join
            sendEnvelope(conn, new Envelope("JOINED", room, SERVER_NAME, Map.of()));

            // If peer already exists, notify both sides they can proceed to message
            if (jr.otherPeer() != null) {
                sendEnvelope(conn, new Envelope("READY", room, SERVER_NAME, Map.of()));
                sendEnvelope(jr.otherPeer(), new Envelope("READY", room, SERVER_NAME, Map.of()));
            } else {
                // Tell first peer it's waiting for other person
                sendEnvelope(conn, new Envelope("WAITING", room, SERVER_NAME, Map.of()));
            }
        }

        // Helper-helpers
        private void sendEnvelope(WebSocket conn, Envelope env) {
            if (conn == null || !conn.isOpen()) return;
            conn.send(Json.toJson(env));
        }

        private void sendError(WebSocket conn, String room, String message) {
            sendEnvelope(conn, new Envelope("ERROR", room, SERVER_NAME, Map.of("message", message)));
        }

        private void sendInfo(WebSocket conn, String room, String message) {
            sendEnvelope(conn, new Envelope("INFO", room, SERVER_NAME, Map.of("message", message)));
        }

        private Envelope parseEnvelope(WebSocket conn, String raw){
            try {
                return Json.fromJson(raw, Envelope.class);
            } catch (Exception e) {
                sendError(conn, null, "Invalid JSON message");
                return null;
            }
        }

        private void relayToOtherPeer(WebSocket conn, String raw, String room) {
            WebSocket other = hub.otherPeer(conn);
            if (other == null) {
                sendInfo(conn, room, "Waiting for peer");
                return;
            }
            other.send(raw);
        }

        private String safeConn(WebSocket conn) {
            if (conn == null) return "(null)";
            try {
                return String.valueOf(conn.getRemoteSocketAddress());
            } catch (Exception e) {
                return conn.toString();
            }
        }

        private void safeClose(WebSocket conn, int code, String reason) {
            try {
                if (conn != null) conn.close(code, reason);
            } catch (Exception ignored) {}
        }
    }
}
