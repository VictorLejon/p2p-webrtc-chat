package com.lejon.peer.session;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import com.lejon.common.Envelope;
import com.lejon.common.Json;

import dev.onvoid.webrtc.RTCDataChannel;
import dev.onvoid.webrtc.RTCDataChannelBuffer;
import dev.onvoid.webrtc.RTCDataChannelObserver;
import dev.onvoid.webrtc.RTCDataChannelState;

public class Chat {
    
    private volatile RTCDataChannel dChannel;
    private final AtomicBoolean stdinStarted = new AtomicBoolean(false);
    private final AtomicBoolean running = new AtomicBoolean(true);

    private volatile boolean verifiedCert = false;

    private final Consumer<Void> onOpen;
    private final Consumer<String> onTextInbound;
    private final Consumer<Void> onClose;
    
    private final String id, room;

    private final Map<String, Consumer<String[]>> commands = Map.of(
        "/quit", _args -> quitAction(_args),
        "/help", _args -> helpAction(_args) 
    );

    public Chat(Consumer<Void> onOpen, Consumer<String> onTextInbound, Consumer<Void> onClose, String id, String room){
        this.onOpen = onOpen != null ? onOpen : _v -> {};
        this.onClose = onClose != null ? onClose : _g -> {};
        this.onTextInbound = onTextInbound != null ? onTextInbound : _t -> {};
        this.id = id;
        this.room = room;
    }

    public void allowAndStart(){
        this.verifiedCert = true;
        startStdinLoop();
    }

    // Data channel handling
    public void attatch(RTCDataChannel dc) {
        this.dChannel = dc;
        dChannel.registerObserver(new RTCDataChannelObserver() {

            @Override
            public void onBufferedAmountChange(long previousAmount) {
                long currentAmount = dChannel.getBufferedAmount();
                System.out.println("[DataChannel] buffered amount " + previousAmount + 
                " -> " + currentAmount + " bytes");
            }

            @Override
            public void onStateChange() {
                RTCDataChannelState state = dChannel.getState();
                System.out.println("[DataChannel] state -> " + state);
                switch (state) {
                    case CONNECTING -> System.out.println("[DataChannel] is being established");
                    case OPEN -> {
                        System.out.println("[DataChannel] is open and ready to use, verifying certificates...");
                        onOpen.accept(null); // Send identity
                    }
                    case CLOSING ->System.out.println("[DataChannel] is being closed");
                    case CLOSED -> System.out.println("[DataChannel] is closed");
                }
            }

            @Override
            public void onMessage(RTCDataChannelBuffer buffer) {
                //System.out.println("[DataChannel] message received -> ");
                ByteBuffer data = buffer.data;
                byte[] bytes = new byte[data.remaining()];
                data.get(bytes);

                String text = new String(bytes, StandardCharsets.UTF_8);

                onTextInbound.accept(text);
            }
        });
    }

    public void sendRaw(String text) throws Exception {
        RTCDataChannel channel = this.dChannel;
        if (channel == null || channel.getState() != RTCDataChannelState.OPEN) return;

        ByteBuffer bb = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
        channel.send(new RTCDataChannelBuffer(bb, false)); // false = text
    }

    public void close(){
        running.set(false);
        RTCDataChannel channel = this.dChannel;
        if (channel != null){
            channel.close();
        }
        onClose.accept(null);
    }

    private void startStdinLoop(){
        if (!stdinStarted.compareAndSet(false, true)) return;

        new Thread(() -> {
            System.out.println("[client] type messages, /help for all commands, /quit to exit");
            try (Scanner sc = new Scanner(System.in)) {
                while (running.get()) {

                    if (!sc.hasNextLine()){
                        System.out.println("[client] stdin EOF");
                        return;
                    }

                    String line = sc.nextLine();
                    if (line.isEmpty()) continue;
                    
                    if (commands.containsKey(line)) {
                        commands.get(line).accept(null);
                        continue;
                    }

                    sendChat(line);
                }
            } catch (Exception e) {
                System.out.println("[client] stdin loop ended: " + e.getMessage());
            }
        }, "stdin-loop").start();
    }

    private void quitAction(String[] _args){
        dChannel.close();
        System.exit(0);
    }

    private void helpAction(String[] _args) {
        System.out.println(commands.keySet());
    }

    private void sendChat(String text) throws Exception{
        if (!verifiedCert) {
            System.out.println("[chat] certs are not verified; no chatting allowed.");
            return;
        }
        sendRaw(Json.toJson(new Envelope("MSG", room, id, Map.of("body", text))));
    }
}
