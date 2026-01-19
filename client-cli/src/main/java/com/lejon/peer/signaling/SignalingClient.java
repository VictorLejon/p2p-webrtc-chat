package com.lejon.peer.signaling;

import com.lejon.common.Envelope;
import com.lejon.common.Json;

import java.net.URI;
import java.util.Objects;
import java.util.function.Consumer;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;


public class SignalingClient implements AutoCloseable {

    private final WebSocketClient ws;
    private volatile Consumer<Envelope> envelopeConsumer = _env -> {};
    private volatile Consumer<String> rawConsumer = _msg -> {};

    public SignalingClient(String wsUrl){
        this(URI.create(Objects.requireNonNull(wsUrl, "wsurl cannot be null")));
    }
    
    public SignalingClient(URI uri) {
        
        this.ws = new WebSocketClient(uri) {

            @Override
            public void onOpen(ServerHandshake handshake) {
                System.out.println("[client] -> Socket opened");
            }

            @Override
            public void onMessage(String message) {
                rawConsumer.accept(message);

                try {
                    Envelope env = Json.fromJson(message, Envelope.class);
                    envelopeConsumer.accept(env);
                } catch (Exception e) {

                }
            }

            @Override
            public void onClose(int code, String reason, boolean remote){
                System.out.println("[client] -> Socket closed X");
            }

            @Override
            public void onError(Exception err) {
                System.out.println("[client] -> Socket error: " + err.toString());
            }  
        };
    }

    public void connect() throws Exception{
        ws.connectBlocking();
    }

    public boolean isOpen(){
        return ws.isOpen();
    }

    public void send(Envelope envelope){
        Objects.requireNonNull(envelope, "envelope must not be null");
        if (!ws.isOpen()) throw new IllegalStateException("WebSocket is not open");
        ws.send(Json.toJson(envelope));
    }

    public void onEnvelope(Consumer<Envelope> handler){
        this.envelopeConsumer = (handler != null) ? handler : (_env -> {});
    }

    public void onRawMessage(Consumer<String> handler) {
        this.rawConsumer = (handler != null) ? handler : (_raw -> {});
    }

    @Override
    public void close(){
        try{
            ws.closeBlocking();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            ws.close();
        }
    }
}
