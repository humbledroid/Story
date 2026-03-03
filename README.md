# Story

A privacy-first, end-to-end encrypted, append-only shared daily journal for exactly two people.

No accounts. No email. No phone number. Just two cryptographic identities and a shared memory that cannot be altered once written.

---

## What It Is

Story gives two people — and only two — a shared space to write daily entries together. Every day opens a new page. Once written, nothing can be edited or deleted. At midnight UTC the day locks forever.

The server cannot read your entries. It stores only ciphertext and verifies that signatures are valid. The encryption keys exist only on your devices.

---

## How It Works

### Pairing

One person opens the app and taps **Create Board**. The app generates a cryptographic identity (two P-256 keypairs — one for signing, one for key exchange) and displays a QR code containing the board ID and the creator's public keys.

The second person taps **Join Board**, scans the QR code, and the app sends a join request to the server — signed with their own private key. The server verifies the signature, confirms the board has exactly one existing participant, and registers the second user's public keys.

The board is now permanently sealed: no third participant can ever join.

### Writing an Entry

When you write an entry:

1. The app derives a shared AES-256 key using ECDH (your exchange private key × partner's exchange public key, hashed with SHA-256).
2. The entry text is encrypted with AES-GCM-256 (random 12-byte IV per entry).
3. The encrypted payload is signed with your ECDSA P-256 signing key.
4. The signed, encrypted entry is sent to the server.

The server verifies the signature, checks the board is still open for today's date, and appends the entry. No update or delete endpoint exists.

### Reading Entries

Your app fetches entries from the server. Because you hold the ECDH exchange key, you can derive the same shared AES key and decrypt every entry — your own and your partner's. The server sees only ciphertext.

### Sync

A background sync engine runs three concurrent coroutine loops:

- **Pending queue**: flushes locally queued entries to the server every 10 seconds (supports offline writing).
- **Remote poll**: fetches new entries from the server every 30 seconds.
- **WebSocket**: maintains a persistent connection. The server pushes a `NEW_ENTRY` frame on every new append, triggering an immediate sync without waiting for the poll interval.

---

## Architecture

```
Story/
├── shared/          # KMP library — all business logic
├── composeApp/      # Compose Multiplatform — shared UI (Android + iOS)
├── server/          # Ktor server — REST API + WebSocket
└── iosApp/          # Xcode project entry point
```

### `shared/` — Kotlin Multiplatform Library

Contains everything that is not platform UI or platform lifecycle. Targets `commonMain`, `androidMain`, `iosMain`, and `jvmMain`.

```
shared/src/
├── commonMain/
│   ├── domain/
│   │   ├── model/          Board, Entry, DailyLog, Identity, PairingQrData
│   │   └── repository/     BoardRepository, EntryRepository (interfaces)
│   ├── crypto/
│   │   ├── CryptoOperations.kt   sign, verify, encrypt, decrypt (orchestration)
│   │   ├── CryptoService.kt      expect — keygen, ECDSA sign/verify
│   │   ├── EcdhSupport.kt        expect — ECDH shared secret derivation
│   │   ├── AesGcmSupport.kt      expect — AES-GCM-256 encrypt/decrypt
│   │   └── SecureKeyStorage.kt   expect — read/write private keys
│   ├── data/
│   │   ├── remote/         StoryApiService (Ktor client), DTOs
│   │   ├── local/          DatabaseFactory, DatabaseDriverFactory (expect)
│   │   └── repository/     BoardRepositoryImpl, EntryRepositoryImpl
│   ├── sync/
│   │   └── SyncEngine.kt   pending queue + remote poll + WebSocket loop
│   ├── presentation/
│   │   ├── onboarding/     OnboardingViewModel
│   │   ├── timeline/       TimelineViewModel
│   │   └── board/          BoardViewModel, BoardState
│   ├── di/
│   │   └── AppModule.kt    Koin module (single + factoryOf bindings)
│   └── sqldelight/         Story.sq — local DB schema
├── androidMain/
│   └── crypto/             CryptoService, EcdhSupport, AesGcmSupport (cryptography-kotlin)
│                           SecureKeyStorage (EncryptedSharedPreferences)
│   └── data/local/         DatabaseDriverFactory (Android SQLite driver)
├── iosMain/
│   └── crypto/             CryptoService, EcdhSupport (Security framework via cinterop)
│                           AesGcmSupport (CommonCrypto via cinterop — story_aes_gcm.h)
│                           SecureKeyStorage (iOS Keychain via CF APIs)
│   └── data/local/         DatabaseDriverFactory (iOS SQLite driver)
├── jvmMain/
│   └── crypto/             CryptoService, EcdhSupport, AesGcmSupport (Java Security / JVM)
│                           SecureKeyStorage (JVM file-based, for server-side use)
│   └── data/local/         DatabaseDriverFactory (JVM JDBC driver)
└── nativeInterop/
    └── cinterop/
        ├── CommonCrypto.def      forward-declares CCCryptorGCMOneshotEncrypt/Decrypt
        └── story_aes_gcm.h       thin C wrapper exposed to Kotlin/Native
```

**Crypto design details**

Each user generates two P-256 keypairs on first launch:
- **Signing keypair** (ECDSA P-256) — used to prove authorship of every entry. Private key never leaves the device.
- **Exchange keypair** (ECDH P-256) — used to derive the shared AES key. Both public exchange keys are published to the server at pairing time so each device can compute the same secret independently.

Entry signing payload: `"$id|$boardId|$encryptedContent|$createdAt"`

Shared symmetric key: `SHA-256(ECDH(myExchangePrivate, partnerExchangePublic))`

Private keys are stored in:
- **Android** — Android Keystore via `EncryptedSharedPreferences`
- **iOS** — iOS Keychain via CoreFoundation APIs (no ObjC bridging, pure CF calls)

### `composeApp/` — Compose Multiplatform UI

All screens are written once in Kotlin and rendered natively on both Android and iOS via Compose Multiplatform.

```
composeApp/src/
├── commonMain/
│   ├── App.kt                    Root composable — SharedTransitionLayout + NavDisplay
│   ├── navigation/AppNavigation  Route definitions + LocalSharedTransitionScope
│   └── presentation/
│       ├── theme/AppTheme        Material3, dynamic color (Android 12+), light/dark
│       ├── splash/SplashScreen   Resolves identity, routes to onboarding or timeline
│       ├── onboarding/           Create-board (QR display) + Join-board (QR scan) flows
│       ├── timeline/             Scrollable list of day cards; tap to expand
│       └── board/                Entry cards, input field, header with presence indicator
├── androidMain/
│   ├── MainActivity              Edge-to-edge Compose window
│   ├── StoryApplication          Koin init + SyncEngine.start()
│   └── qr/AndroidQrScanner       CameraX + ML Kit barcode scanning
└── iosMain/
    ├── MainViewController         Koin init + SyncEngine.start() + ComposeUIViewController
    └── IosQrScannerView           AVFoundation QR scanner via UIKitView interop
```

**Navigation**

Uses Compose Navigation 3 (`navigation3-ui:1.0.0-alpha05`) with a `mutableStateListOf<Any>` back stack. Routes are standalone `data object` / `data class` values — no sealed interface required.

```
SplashRoute  →  OnboardingRoute   (first launch)
SplashRoute  →  TimelineRoute     (returning user)
TimelineRoute  →  DayRoute(date, dayNumber)
```

System back and Android predictive back are handled natively by `NavDisplay`.

**Shared element transition**

Tapping a day card in the timeline expands accordion-style into the board screen. The day card and the board root share the same `sharedBounds` key (`"day-card-$dayNumber"`). A `tween(450ms, FastOutSlowInEasing)` `boundsTransform` gives the motion a calm, intentional feel. The `SharedTransitionLayout` background is filled with `MaterialTheme.colorScheme.background` to prevent a white flash in dark mode.

**Presence indicator**

A green dot and "Partner online" label appear in the board header when the partner's WebSocket is connected. This is driven by `SyncEngine.isPartnerOnline: StateFlow<Boolean>` collected in `BoardViewModel`.

### `server/` — Ktor Server

```
server/src/main/kotlin/
├── Application.kt              Ktor + Netty entry point
├── plugins/
│   ├── Database.kt             Exposed + HikariCP → PostgreSQL
│   ├── Serialization.kt        kotlinx.serialization (JSON)
│   ├── Routing.kt              Mounts all route groups
│   └── BoardSessionManager.kt  WebSocket session registry + presence broadcasts
├── model/
│   └── ServerModels.kt         Exposed table objects: Boards, Entries
├── repository/
│   ├── ServerBoardRepository.kt
│   └── ServerEntryRepository.kt
├── routes/
│   ├── BoardRoutes.kt          POST /board/create, POST /board/join, GET /board/{id}
│   ├── EntryRoutes.kt          POST /entry/append, GET /board/{id}/entries
│   └── WebSocketRoutes.kt      WS /board/{boardId}/ws
└── security/
    └── SignatureVerifier.kt     Java Security ECDSA P-256 verification
```

**What the server does**

The server is a thin, append-only ledger. It has no user accounts, no sessions, no passwords.

| Endpoint | Purpose |
|---|---|
| `POST /board/create` | Registers a new board and the creator's signing + exchange public keys |
| `POST /board/join` | Registers the joiner's public keys after verifying their signature over the boardId |
| `GET /board/{id}` | Returns board metadata and the peer's exchange public key (needed to derive the shared AES key) |
| `POST /entry/append` | Verifies the ECDSA signature, checks the board is open for today's UTC date, then inserts the entry |
| `GET /board/{id}/entries?date=YYYY-MM-DD` | Returns all entries for a given day (ciphertext only — server cannot decrypt) |
| `WS /board/{boardId}/ws` | Client sends `HELLO:{publicKey}` to register; server pushes `NEW_ENTRY` on each append, `PARTNER_ONLINE`/`PARTNER_OFFLINE` as presence changes |

**Append-only guarantee**

No `UPDATE` or `DELETE` endpoints exist. PostgreSQL row-level security rules can be added at the DB layer to enforce this at the storage level as well.

**Day locking**

The server uses `kotlinx.datetime` to determine the current UTC date. An entry is rejected if its date does not match the server's current UTC date. Once midnight passes, that day's board accepts no further writes.

**Presence**

`BoardSessionManager` maintains a `ConcurrentHashMap<boardId, Set<SessionEntry>>`. When a client connects and sends `HELLO:{publicKey}`, it is registered. If the partner is already connected, the arriving client immediately receives `PARTNER_ONLINE`. When a client disconnects, remaining sessions receive `PARTNER_OFFLINE`.

**What the server cannot do**

- Decrypt any entry (it never holds private keys)
- Add, remove, or modify entries
- Impersonate either participant (signatures are verified against stored public keys)
- Accept a third participant (board locks after two join requests)

---

## Crypto Summary

| Operation | Algorithm |
|---|---|
| Identity signing | ECDSA P-256 |
| Key exchange | ECDH P-256 |
| Symmetric key derivation | SHA-256 of ECDH output |
| Entry encryption | AES-GCM-256, random 96-bit IV per entry |
| Private key storage | Android Keystore / iOS Keychain |

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.3.0 |
| Shared UI | Compose Multiplatform 1.10.0 |
| Navigation | Navigation3 1.0.0-alpha05 |
| Networking | Ktor 3.3.3 (client + server) |
| Local DB | SQLDelight 2.1.0 |
| Crypto | cryptography-kotlin 0.4.0 + CommonCrypto (iOS) |
| DI | Koin 4.1.1 |
| Server DB | PostgreSQL 16 via Exposed |
| QR display | qrose 1.0.1 |
| Android QR scan | CameraX + ML Kit |
| iOS QR scan | AVFoundation |

---

## Running Locally

### 1. Start PostgreSQL

```shell
docker compose up -d
```

This starts a PostgreSQL 16 container on port 5432 (`DB=story`, user=`story`, pass=`story`).

### 2. Start the server

```shell
./gradlew :server:run
```

Server listens on `http://0.0.0.0:8080`.

### 3. Run the Android app

```shell
./gradlew :composeApp:assembleDebug
```

The emulator base URL is pre-configured as `http://10.0.2.2:8080`. For a physical device, update `BASE_URL` in `shared/src/commonMain/kotlin/.../di/AppModule.kt` to your machine's local IP.

### 4. Run the iOS app

Open `iosApp/iosApp.xcodeproj` in Xcode and run on a simulator or device.

---

## Module Dependencies

```
composeApp  ──────────►  shared  ◄──────  server
   │                       │
   ▼                       ▼
Android/iOS UI         domain, crypto,
platform code          sync, viewmodels,
                       local DB, API client
```

`shared` is a pure KMP library with no Android or iOS framework dependencies in `commonMain`. Platform-specific implementations are isolated to their respective source sets and injected via Koin at runtime.
