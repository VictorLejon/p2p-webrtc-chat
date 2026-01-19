package com.lejon.server;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.java_websocket.WebSocket;

// Room class for websockets with enforcing only two peers can connect to same room
public final class RoomHub {

    public record JoinResult(boolean ok, WebSocket otherPeer) {}
    public record LeaveResult(String roomName, WebSocket remainingPeer) {}
    
    private static final class Room {
        WebSocket a, b;

        WebSocket other(WebSocket c) {
            if (c == a) return b;
            if (c == b) return a;
            return null;
        }

        void remove(WebSocket c) {
            if (c == a) a = null;
            else if (c == b) b = null;
        }
        
        int size() {
            return (a != null ? 1 : 0) + (b != null ? 1 : 0);
        }

        boolean empty() {
            return a == null && b == null;
        }
    }

    // Prevent race condition if two clients join at the same time
    private final ConcurrentHashMap<String, Room> rooms = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<WebSocket, String> connToRoom = new ConcurrentHashMap<>();

    public RoomHub(){
        
    }

    public JoinResult join(WebSocket connection, String roomName){
        Objects.requireNonNull(connection, "connection must not be null");
        roomName = Objects.requireNonNull(roomName, "roomName must not be null").trim();
        if (roomName.isEmpty()) throw new IllegalArgumentException("roomName must be non-empty");

        // Leave if connected to other room
        leave(connection);

        Room room = rooms.computeIfAbsent(roomName, _k -> new Room());
        // Race condition
        synchronized (room){
            if (room.size() >= 2) return new JoinResult(false, null);

            if (room.a == null) room.a = connection;
            else room.b = connection;

            connToRoom.put(connection, roomName);
            return new JoinResult(true, room.other(connection));
        }
    }

    public LeaveResult leave(WebSocket conn) {
        if (conn == null) return new LeaveResult(null, null);

        String roomName = connToRoom.remove(conn);
        if (roomName == null) return new LeaveResult(null, null);

        Room room = rooms.get(roomName);
        if (room == null) return new LeaveResult(roomName, null);

        synchronized (room) {
            room.remove(conn);

            WebSocket remaining = room.a != null ? room.a : room.b;
            if (room.empty()) rooms.remove(roomName, room);

            return new LeaveResult(roomName, remaining);
        }
    }

    public WebSocket otherPeer(WebSocket conn) {
        String roomName = connToRoom.get(conn);
        if (roomName == null) return null;

        Room room = rooms.get(roomName);
        if (room == null) return null;

        synchronized (room) {
            return room.other(conn);
        }
    }

    public String roomOf(WebSocket conn) {
        return connToRoom.get(conn);
    }
}
