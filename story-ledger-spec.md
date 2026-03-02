# Two-Party Immutable Daily Ledger

## Privacy-First Shared Daily Storyboard (KMM + Compose Multiplatform)

------------------------------------------------------------------------

# OBJECTIVE

Build a privacy-first, end-to-end encrypted, append-only daily shared
storyboard app for exactly two users.

The app must:

-   Have no email, phone, or account identifiers.
-   Use cryptographic identity (public/private keypair).
-   Allow exactly two participants per board.
-   Open a new board daily.
-   Allow append-only text entries.
-   Prevent editing or deleting entries once saved.
-   Lock each day at midnight (server canonical time).
-   Use Kotlin Multiplatform (KMM) + Compose Multiplatform.
-   Share both domain logic and UI across iOS and Android.
-   Be production-grade, clean architecture, and testable.

This is a text-only MVP (no images or GIFs yet).

------------------------------------------------------------------------

# TECH STACK

## Core

-   Kotlin Multiplatform (latest stable)
-   Compose Multiplatform (shared UI for Android + iOS)
-   SQLDelight (local storage)
-   Ktor (networking)
-   kotlinx.serialization
-   kotlinx.datetime

## Security

-   Ed25519 for signing
-   ECDH for shared secret derivation
-   AES-GCM for content encryption
-   Secure random generation
-   Android Keystore
-   iOS Keychain

## Backend (MVP)

-   Ktor server
-   PostgreSQL
-   Append-only entry storage
-   Signature verification
-   No authentication system
-   No user table
-   No password reset

------------------------------------------------------------------------

# SYSTEM ARCHITECTURE

shared/ domain/ data/ crypto/ sync/ database/ presentation/

androidApp/ iosApp/ server/

Shared module must contain: - Domain models - Crypto logic - Sync
engine - Local persistence - ViewModels - Compose UI

Platform modules must only handle: - Secure key storage - QR scanning -
App lifecycle - Platform permissions

------------------------------------------------------------------------

# IDENTITY & CRYPTO DESIGN

## On First Launch

Generate: - boardId (256-bit random, Base64 encoded) - userPrivateKey
(Ed25519) - userPublicKey - deviceId (random UUID)

Store private key securely: - Android → Keystore - iOS → Keychain

Never store private key on server.

------------------------------------------------------------------------

## Pairing Flow

### Creator

-   Generates boardId
-   Registers own publicKey on server
-   Shows QR containing:
    -   boardId
    -   creatorPublicKey

### Joiner

-   Scans QR
-   Generates own keypair
-   Sends join request signed with privateKey
-   Server verifies:
    -   board exists
    -   only 1 participant exists
-   Registers second publicKey

After 2 participants → board is permanently locked from additional
joins.

------------------------------------------------------------------------

# DOMAIN MODEL (SHARED)

data class Board( val id: String, val participants:
List`<String>`{=html}, val createdAt: Instant )

data class DailyLog( val boardId: String, val date: LocalDate, val
entries: List`<Entry>`{=html}, val locked: Boolean )

data class Entry( val id: String, val boardId: String, val
authorPublicKey: String, val encryptedContent: String, val createdAt:
Instant, val signature: String )

------------------------------------------------------------------------

# ENTRY FLOW

When user writes an entry:

1.  Serialize content.
2.  Encrypt using shared symmetric key (derived via ECDH).
3.  Sign encrypted payload using Ed25519 private key.
4.  Send to server.

Server must: - Verify signature using stored public key. - Validate
board is not locked. - Validate date matches canonical server date. -
Append entry (never update). - Reject any modification attempts.

No update API. No delete API. Append-only only.

------------------------------------------------------------------------

# DAILY LOCK RULE

-   Server enforces canonical UTC day.
-   Entries must match server date.
-   At midnight UTC:
    -   Board for that date becomes locked.
-   Locked days cannot accept new entries.

------------------------------------------------------------------------

# SYNC ENGINE

Requirements: - Offline-first architecture - Local SQLDelight DB -
PendingEntryQueue - Background sync worker - Deterministic merge
(append-only simplifies this)

Conflict resolution: - If duplicate ID → ignore - If invalid signature →
reject - If locked → mark as failed - Never overwrite existing data

------------------------------------------------------------------------

# UI REQUIREMENTS (Compose Multiplatform)

All UI must be shared across Android and iOS.

## Onboarding Screen

-   "Create Board"
-   "Join Board"
-   Explain immutability clearly
-   Show QR code
-   Secure key backup reminder

## Daily Board Screen

-   Large date header
-   Timeline layout
-   Clear separation between "You" and "Partner"
-   Subtle immutable warning text
-   Input box at bottom
-   Disable input if locked

## Locked Day UI

-   Show entries in read-only mode
-   Show "Locked" badge

Design Principles: - Minimalist - Calm typography - Neutral color
scheme - No social reactions - No likes - No comments - No emoji
reactions - No editing UI

------------------------------------------------------------------------

# SECURITY CONSTRAINTS

-   Server never stores private keys.
-   Server cannot decrypt entries.
-   TLS required.
-   All entries signed.
-   Validate signatures server-side.
-   Prevent third participant join.
-   Prevent replay attacks.
-   Prevent signature spoofing.
-   Prevent board modification after creation.

------------------------------------------------------------------------

# SERVER API CONTRACT

POST /board/create POST /board/join POST /entry/append GET
/board/{id}/entries?date=YYYY-MM-DD

No update endpoints. No delete endpoints.

------------------------------------------------------------------------

# DATABASE DESIGN

boards - id (PK) - participant1PublicKey - participant2PublicKey
(nullable initially) - createdAt

entries - id (PK) - boardId (FK) - authorPublicKey - encryptedContent -
createdAt - signature

Database must enforce: - No updates allowed on entries - Only inserts

------------------------------------------------------------------------

# TESTING REQUIREMENTS

Unit Tests: - Signature validation - Encryption/decryption - Lock
logic - Sync conflict resolution - Join flow constraints

Integration Tests: - Two-device simulation - Offline entry then sync -
Midnight lock enforcement - Third participant rejection - Replay attack
prevention

------------------------------------------------------------------------

# MVP SCOPE LIMITS

DO NOT include: - Image upload - GIF support - Push notifications -
Multiple boards - Account recovery - Profile photos - Theming -
Analytics - Third user support

Strictly: - 2 users - Text only - Immutable - Daily

------------------------------------------------------------------------

# NON-FUNCTIONAL REQUIREMENTS

-   Clean architecture
-   Dependency injection (Koin or manual)
-   Fully shared UI via Compose Multiplatform
-   No Android-only UI
-   No iOS-only UI except platform APIs
-   Modular and production-ready
-   No technical debt shortcuts
-   Clear documentation

------------------------------------------------------------------------

# PRODUCT PHILOSOPHY

This app is: - Serious - Private - Immutable - Minimal - Emotionally
meaningful

It must feel calm, intentional, and durable.

No gamification. No social noise. No metrics.

Just shared memory.
