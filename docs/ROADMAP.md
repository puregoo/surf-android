# Surf roadmap

## 0.1.3 baseline
Single WebView, serial local scenarios, Promise timeout and simulated renderer recovery. CI run 51448984015 passed; physical phone validation pending.

## 0.1.4 diagnostics-first event core
Bounded in-memory diagnostic log, raw observation / parsed / normalized event stages, category filters, copy and clear. No persistent event database yet. Recognized message text always visible in diagnostics; no cookies, credentials or tokens in logs. No additional WebView or permanent worker. Notification policy and native channels independent of event acquisition; connect after capture validation.

## 0.2.0 UI
Collapsible diagnostic panel, profiles, notification settings and resource diagnostics.

## 0.3.0 Messaging
Validate permitted Avito message acquisition and normalized events on real device.

## 0.4.0 Appointments
Online service appointments and hourly rental, not accommodation booking. Use appointments module and appointment.created/updated/cancelled events. Validate capture on real device before database design. APK delivery at functional milestones; retain CI compile and tests.

## 0.5.0 Persistence
SQLite durable outbox and deduplication only after capture validation.

## 0.6.0 Synchronization
Authenticated HTTPS, idempotency, retries, independent notification delivery.

## 0.7.0 Control plane and agents
Stable HTTPS bootstrap domain, authenticated account/device assignment, versioned endpoint discovery, cached assignment with expiry, HTTPS endpoint validation, scoped device credentials, migration and retry. Initially one data server; later per-tenant assignment. Separate control plane from data plane. Remote execution remains local-only until authenticated transport, explicit domain allowlist and audit controls exist.
Server-authoritative conversation ownership: automatic, manual, approval, temporary takeover. Atomic checks before send, idempotency and audit.
Optional FCM for server-originated events, not a substitute for platform acquisition.

## 0.9.0 Optimization
Physical device stress tests, RAM, CPU, battery, long-running recovery.

## Adapter definitions (cross-cutting)
Separate site-specific rules from APK in versioned declarative JSON packages. Local fixture and generic runtime first; authenticated signed server distribution, cached last-known-good and rollback during server integration. No end-user selector editing. See ADAPTER_DEFINITIONS.md.
