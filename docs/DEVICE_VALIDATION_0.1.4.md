# Surf 0.1.4 physical device validation

Use a consenting test account and synthetic conversations. Do not publish customer data, cookies, credentials or screenshots containing personal information.

| Scenario | Acceptance |
|---|---|
| Fresh install, login, reopen | Mobile site renders; login remains valid when expected |
| Portrait, landscape, keyboard, split screen | Record CSS innerWidth, visualViewport.width, devicePixelRatio and native WebView dimensions; no desktop layout or clipped controls |
| Messaging, dialogs, appointments | Compare visible fixture objects and identifiers with diagnostic events; record missing fields and duplicates |
| Scroll virtual lists | Compare each visible row with extraction; no automatic scrolling |
| Account A logout, account B login | No previous account links, unread counters or diagnostic content after identity boundary |
| Network loss and recovery | Bundled/last validated dictionaries remain usable |
| Renderer loss | Restore permitted page or HOME, no second live WebView; distinguish simulated from actual renderer death |
| Active screen off, passive mode | Check foreground service, notification, recovery and battery restrictions |
| Resource measurements | Measure app and renderer PSS and CPU separately; compare with same WebView baseline, idle and busy, logs open/closed |
| Long run | 1h initial, 24h follow-up, 168h final; no unbounded growth or crash loop |

ADB: adb shell dumpsys meminfo org.surfandroid.app; adb shell dumpsys cpuinfo; adb shell dumpsys batterystats. Identify renderer processes separately. Capture repeated samples after warmup. Preliminary targets: incremental PSS <=30 MiB, idle app CPU <=1% of one core; not measured or guaranteed. Never clear real user data for a test without consent.

Release gate: full Android CI green on exact candidate commit; physical viewport, authorization, extraction and recovery verified. No server sync or SQLite until capture validation.
