# p2p-webrtc-chat with signaling server and offline CA for id verification

(readme helped written by llm)

**Note**: The webrtc package used for the client is currently configured for Windows x64. To compile on other operating systems edit the runtimeOnly field in the gradle file accordingly:

```text
implementation group: "dev.onvoid.webrtc", name: "webrtc-java", version: "0.14.0", classifier: "windows-x86_64"
implementation group: "dev.onvoid.webrtc", name: "webrtc-java", version: "0.14.0", classifier: "macos-x86_64"
implementation group: "dev.onvoid.webrtc", name: "webrtc-java", version: "0.14.0", classifier: "macos-aarch64"
implementation group: "dev.onvoid.webrtc", name: "webrtc-java", version: "0.14.0", classifier: "linux-x86_64"
implementation group: "dev.onvoid.webrtc", name: "webrtc-java", version: "0.14.0", classifier: "linux-aarch64"
implementation group: "dev.onvoid.webrtc", name: "webrtc-java", version: "0.14.0", classifier: "linux-aarch32"
```

This is a small Java project that demonstrates:

- WebRTC peer-to-peer messaging via DataChannel
- WebSocket signaling (OFFER / ANSWER / ICE relay)
- Client-side PKI identity verification using an offline CA
- A CLI chat over the terminal

The signaling server is only used to connect peers. After the WebRTC connection is established, messages are sent directly peer-to-peer over the DataChannel. Identity verification is performed client-side by exchanging X.509 certificates over the DataChannel and validating them against a pinned offline CA using a SAN URI identity scheme (`lejon:<id>`). **Note:** This is a for-fun project and should not be used in any serious environment.

---

## Repository layout

```text
p2p-webrtc-chat/
  common/              Shared JSON + Envelope model
  signaling-server/    WebSocket signaling server (room relay)
  client-cli/          CLI WebRTC client (offer/answer/ice + DataChannel chat)
  pki-cli/             Offline CA + cert issuance (CA + client .p12 bundles)
  pki-cli/pki/                 Generated CA and client cert material (created by you)
```

## Notes
### Signaling vs P2P
- The signaling server never sees chat messages
- Signaling only relays WebRTC negotiation messages (SDP + ICE)
- Once the DataChannel is open, chat traffic is peer-to-peer

### STUN
The STUN server helps peers discover reachable network candidates. It does not relay chat content.

### Crypto
This project uses PKI for peer identity verification. A natural next step is to derive an application-layer session key (ECDH + HKDF) and encrypt DataChannel payloads (AES-GCM), but that is not implemented here. It instead relies on the encryption which is included in the WebRTC protcol.

## High level flow

```text
OFFLINE (one-time) generate certificates
┌──────────────────────────────────────────────────────────────┐
│                        Offline CA (pki-cli)                   │
│                                                              │
│  init-ca  ->  ca.key.pem (private, keep offline)              │
│              ca.crt.pem (public, pinned by clients)           │
│                                                              │
│  issue --id alice -> alice.p12 + alice.crt.pem                │
│  issue --id bob   -> bob.p12   + bob.crt.pem                  │
└──────────────────────────────────────────────────────────────┘


RUNTIME (every chat session)
                           WebSocket signaling (relay only)
┌───────────────┐     OFFER/ANSWER/ICE       ┌───────────────────┐      ┌───────────────┐
│     Alice     │ ────────────────────────►  │ Signaling Server  │ ───► │      Bob      │
│ (client-cli)  │ ◄────────────────────────  │(signaling-server) │ ◄─── │ (client-cli)  │
└───────┬───────┘                            └───────────────────┘      └───────┬───────┘
        │                                                                       │
        │                 WebRTC P2P (DataChannel)                              │
        └───────────────────────────┬───────────────────────────────────────────┘
                                    │
                                    ▼
                             DataChannel OPEN
                                    │
                                    │  IDENTITY exchange (over DataChannel)
                                    │  - each sends certPem + id
                                    │  - each verifies peer cert:
                                    │      * chains to pinned CA (ca.crt.pem)
                                    │      * SAN URI contains lejon:<peerId>
                                    │
                                    ▼
                               Verified Certifcates (both)
                                    │
                                    ▼
                            Chat messages (P2P)

```

## Requirements
- Java 21+
- Gradle wrapper

## Running without Gradle (recommended)

The easiest way to run the built artifacts directly is to use Gradle once to generate runnable distributions, then run the produced scripts. Running the clients directly through Gradle can cause issues with the chat.

### 1) Build runnable distributions

```bash
./gradlew :signaling-server:installDist :client-cli:installDist :pki-cli:installDist
```

This produces:
```text
- signaling-server/build/install/signaling-server/
- client-cli/build/install/client-cli/
- pki-cli/build/install/pki-cli/
```

### 2) PKI (offline CA)
### Create the CA

**Windows:**
```bash
pki-cli\build\install\pki-cli\bin\pki-cli.bat init-ca --out pki-cli\pki\ca --cn LejonChatCA --days 3650
```
**macOS/Linux:**
```bash
./pki-cli/build/install/pki-cli/bin/pki-cli init-ca --out pki-cli/pki/ca --cn LejonChatCA --days 3650
```
### Issue user certificates

**Windows:**
```bash
pki-cli\build\install\pki-cli\bin\pki-cli.bat issue --ca pki-cli\pki\ca --out pki-cli\pki\clients\alice --id alice --days 365 --p12-pass test123
pki-cli\build\install\pki-cli\bin\pki-cli.bat issue --ca pki-cli\pki\ca --out pki-cli\pki\clients\bob   --id bob   --days 365 --p12-pass test234
```
**macOS/Linux:**
```bash
./pki-cli/build/install/pki-cli/bin/pki-cli issue --ca pki-cli/pki/ca --out pki-cli/pki/clients/alice --id alice --days 365 --p12-pass test123
./pki-cli/build/install/pki-cli/bin/pki-cli issue --ca pki-cli/pki/ca --out pki-cli/pki/clients/bob   --id bob   --days 365 --p12-pass test234
```

## 3) Start the signaling server
**Windows:**
```bash
signaling-server\build\install\signaling-server\bin\signaling-server.bat
```
**macOS/Linux:**
```bash
./signaling-server/build/install/signaling-server/bin/signaling-server
```

## 4) Start two clients (separate terminals)

### Terminal 1 (alice)
**Windows:**
```bash
client-cli\build\install\client-cli\bin\client-cli.bat --ws ws://localhost:8080 --room test --id alice --stun stun:stun.l.google.com:19302 --caCert pki-cli\pki\ca\ca.crt.pem --cert pki-cli\pki\clients\alice\alice.p12 --pass test123
```
**macOS/Linux:**
```bash
macOS/Linux:
./client-cli/build/install/client-cli/bin/client-cli \
  --ws ws://localhost:8080 \
  --room test \
  --id alice \
  --stun stun:stun.l.google.com:19302 \
  --caCert pki-cli/pki/ca/ca.crt.pem \
  --cert pki-cli/pki/clients/alice/alice.p12 \
  --pass test123
```
### Terminal 2 (bob)
**Windows:**
```bash
client-cli\build\install\client-cli\bin\client-cli.bat --ws ws://localhost:8080 --room test --id bob --stun stun:stun.l.google.com:19302 --caCert pki-cli\pki\ca\ca.crt.pem --cert pki-cli\pki\clients\bob\bob.p12 --pass test234
```
**macOS/Linux:**
```bash
macOS/Linux:
./client-cli/build/install/client-cli/bin/client-cli \
  --ws ws://localhost:8080 \
  --room test \
  --id bob \
  --stun stun:stun.l.google.com:19302 \
  --caCert pki-cli/pki/ca/ca.crt.pem \
  --cert pki-cli/pki/clients/bob/bob.p12 \
  --pass test234
```

After the DataChannel opens, the clients exchange IDENTITY messages over the DataChannel and verify certificates (pinned CA + SAN URI). Only after verification succeeds will the chat input loop start. You know the chat has started correctly if the following shows in terminal:
```bash
[client] type messages, /help for all commands, /quit to exit
```
Just type in the terminal and press enter to send a message.

### Chat commands
```text
/help   Print available commands
/quit   Exit
```

