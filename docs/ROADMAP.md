# Surf roadmap

## 0.1.3 baseline
Single WebView, local serial scenarios, Promise handling, timeout and renderer recovery. CI run 51448984015 passed. Physical device and actual renderer termination remain unverified.

## 0.1.4 universal event routing
- Separate event acquisition, durable SQLite outbox, server delivery and optional Android notification delivery.
- Event identity: platform, connection, module, event ID, type and timestamp. Deduplicate before notification; retry server delivery independently.
- Notification profiles: gateway (auth and critical errors only), hybrid, full, custom including all event notifications disabled.
- Separate Android notification channels for messages, bookings, agent activity, intervention, authentication and errors. Foreground service notification remains independent.
- Respect Android notification permission; never stop event ingestion when permission is denied.
- No second WebView or dedicated notification thread. Web Push is not assumed available in WebView; use permitted platform event sources.
- Hide message content on lock screen by default.
- Remote execution remains local-only until authenticated transport, explicit domain allowlist and audit controls exist.

## 0.2.0 UI and ownership
Per-category settings, notification deep links, optional direct reply and agent handoff. Server-authoritative conversation ownership: automatic, manual, approval, temporary takeover. Atomic ownership checks before send, idempotency and audit; do not infer exclusive ownership from local UI alone.

## Later
Avito messaging and booking adapters, durable synchronization, account pairing, multi-tenant server and agent API. Optional FCM for server-originated events, not a substitute for platform event acquisition.
