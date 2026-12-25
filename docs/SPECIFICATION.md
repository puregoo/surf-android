# Surf Protocol v1 — нормативная спецификация серверной инфраструктуры

Единственный источник контракта: данный файл в surf-android. Серверные репозитории ссылаются на него, не копируют. Изменения несовместимых контрактов требуют новой версии API и согласования.

## 1. Архитектура
surf-android собирает и нормализует данные авторизованного аккаунта Avito, хранит outbox и исполняет разрешённые команды. surf-bootstrap авторизует устройства и назначает receiver. surf-receiver хранит события, проекции и команды, предоставляет API агентам. Сервер не авторизуется в Avito. SQLite с миграциями и изолированным DAL для будущего PostgreSQL.

## 2. Общие правила
HTTPS:443, JSON UTF-8, /api/v1/, Authorization: Bearer TOKEN. Идентификаторы строковые; бизнес-время ISO 8601 UTC, *_ms Unix milliseconds. account_id соответствует подтверждённому аккаунту Avito, regex [A-Za-z0-9_-]{1,128}. device_id определяется credential, agent_id отдельный субъект. Изоляция аккаунтов, несколько устройств на аккаунт. Не передавать cookies, пароли, браузерные токены. Отсутствующее поле не удаляет известное значение; неизвестные поля сохраняются. Бизнес-данные и команды только при подтверждённой идентичности.

## 3. Bootstrap (существующий Android-контракт)
Административная регистрация устройств, разрешённых аккаунтов, выдача/отзыв отдельных bootstrap и receiver credentials; защищённый provisioning, без публичной саморегистрации.
POST /api/v1/device/assignment
```json
{"account_id":"123456789","nonce":"BASE64_RANDOM_32_BYTES"}
```
HTTP 200:
```json
{"payload":"SIGNED_JSON_STRING","signature":"BASE64_RSA_SIGNATURE"}
```
payload — строка JSON:
```json
{"schema_version":1,"account_id":"123456789","nonce":"BASE64_RANDOM_32_BYTES","assignment_version":1,"endpoint":"https://receiver.example.org/api/v1/events/batch","expires_at_ms":1800000000000}
```
SHA256withRSA (PKCS#1 v1.5) над точными UTF-8 байтами payload; RSA 3072 рекомендован. Публичный DER ключ на Android, приватный только bootstrap. nonce совпадает; версия положительная, монотонная по аккаунту, при смене endpoint увеличивается; TTL <=24h; HTTPS:443, точный путь, без query/fragment/userinfo/redirect. Ответ <=32KiB, payload <=16384 символов. Хранить devices/accounts/receivers/assignments. Перенос receiver требует переноса данных, дедупликации и команд или reconciliation; исключить двойное исполнение.

## 4. Receiver ingestion (существующий Android-контракт)
POST /api/v1/events/batch
```json
{"schema_version":1,"account_id":"123456789","events":[{"event_key":"opaque-key","payload":{"platform":"avito","type":"message.observed","id":"message-001","conversation_id":"u2i-example","text":"Пример"}}]}
```
До 100 событий, запрос <=1048576 bytes, payload <=262144 bytes, event_key <=256 символов, ответ <=262144 bytes.
HTTP 200:
```json
{"accepted":["key1"],"duplicates":["key2"],"rejected":[{"event_key":"key3","code":"invalid_payload","retryable":false}]}
```
Все три массива обязательны, непересекающиеся; ACK только после durable commit. Уникальность account_id+event_key; одинаковый ключ с другим payload — конфликт, не duplicate. At-least-once. Android удаляет только accepted/duplicates, остальные повторяет; permanent rejection DLQ требует доработки Android.
HTTP 400 malformed, 401 invalid credentials, 403 forbidden account, 413 too large, 429 rate limit, 500/503 transient; Retry-After для 429/503.

## 5. События и объекты
Общие обязательные поля platform=avito,type,id; опциональные observation_revision (локальная, не глобальная), timestamp, observed_at_ms. Сервер добавляет device_id,received_at_ms. Ниже целевые модели, дополнительные поля опциональны.
### dialog.observed
```json
{"platform":"avito","type":"dialog.observed","id":"u2i-example","conversation_id":"u2i-example","participant_id":"456789","participant_name":"Клиент","listing_id":"987654","listing_title":"Услуга","last_message_id":"message-001","last_message":"Добрый день","unread_count":1,"sorting_timestamp":1800000000,"is_read":false}
```
id=conversation_id обязательны; ключ account_id+conversation_id. Дополнительно listing_price,timestamp. sorting_timestamp хранить исходным числом до подтверждения единиц.
### message.observed
```json
{"platform":"avito","type":"message.observed","id":"message-001","conversation_id":"u2i-example","sender_id":"456789","sender_name":"Клиент","direction":"incoming","text":"Добрый день","timestamp":"2026-12-25T09:00:00Z","listing_id":"987654","image_id":"image-001"}
```
id и conversation_id обязательны; ключ account_id+conversation_id+id. direction incoming/outgoing только если известно; text опционален. Сообщения могут поступать раньше диалогов.
### appointment.observed
```json
{"platform":"avito","type":"appointment.observed","id":"123456","conversation_id":"u2i-example","listing_id":"987654","client_id":"456789","client_name":"Клиент","provider_id":"123456789","provider_name":"Исполнитель","status":"confirmed","start":"2026-12-26T10:00:00Z","end":"2026-12-26T11:00:00Z","duration_seconds":3600,"total_price":"2500.00","currency":"RUB","services":[{"id":"service-001","name":"Услуга","price":"2500.00","currency":"RUB","quantity":1,"duration_seconds":3600}]}
```
Обязателен стабильный id; ключ account_id+id. Целевые статусы pending,confirmed,cancelled,completed,rejected,unknown; неизвестные исходные статусы сохранять. Отмена — изменение статуса, не удаление. Деньги decimal strings или integer minor units с масштабом, не float.
### Целевые расширения (Android ещё не завершён)
profile.observed: id,display_name,profile_url,verified_at_ms.
listing.observed: id,title,description,price,currency,status,url,category_id,updated_at_ms.
dialog.unread_changed: id,conversation_id,unread_count,previous_unread_count.
account.unread_changed: id,unread_count,previous_unread_count,source.
device.health: id,service_running,webview_healthy,interactive,device_idle,wake_lock,pss_kb,app_version,uptime_ms,observed_at_ms.
Не передавать полный исследовательский журнал в production.

## 6. Хранилище
devices,accounts,device_accounts,agents,agent_permissions,events,dialogs,messages,appointments,listings,profiles,device_health,commands,command_attempts,audit_log.
events — неизменяемый журнал с payload, hash, type, entity id, device_id, received_at_ms; unique(account_id,event_key). Проекции обновлять транзакционно или durable queue. Не стирать поля при неполном наблюдении. Не считать received_at порядком изменений Avito; сохранять историю и отмечать конфликты.

## 7. Команды (новый контракт, требует Android-интеграции)
Только appointments.confirm, appointments.cancel, messages.send.
POST /api/v1/commands (agent):
```json
{"schema_version":1,"command_id":"cmd-001","account_id":"123456789","kind":"appointments.confirm","target":"123456","body":"","expires_at_ms":1800000000000}
```
command_id regex [A-Za-z0-9_-]{1,128}; booking target [0-9]{1,32}, body пустой; messages.send target (u2i|u2u)-[A-Za-z0-9_-]{1,128}, body непустой <=16384 символов. Durable insert; повтор идентичной команды идемпотентен, конфликт HTTP409.
POST /api/v1/device/commands/poll:
```json
{"schema_version":1,"account_id":"123456789","limit":10}
```
Ответ:
```json
{"commands":[{"command_id":"cmd-001","kind":"appointments.confirm","target":"123456","body":"","expires_at_ms":1800000000000,"lease_id":"lease-001","lease_expires_at_ms":1799999900000}]}
```
Атомарная эксклюзивная аренда; пустая очередь commands:[].
POST /api/v1/device/commands/start: account_id,command_id,lease_id. Атомарный leased→executing; Android сначала сохраняет локально, получает подтверждение start, затем действует. Проверять срок и владельца аренды.
POST /api/v1/device/commands/result:
```json
{"schema_version":1,"account_id":"123456789","command_id":"cmd-001","lease_id":"lease-001","state":"succeeded","finished_at_ms":1799999800000,"result":{"entity_id":"123456","observed_status":"confirmed"}}
```
Результат durable и идемпотентен. pending→leased→executing→succeeded/failed/uncertain; expired/cancelled до исполнения. Просроченный leased можно выдать повторно; просроченный executing→uncertain. uncertain не повторять автоматически, сверять состояние Avito. failed только при достоверном отсутствии эффекта. Совпадение текста не доказательство отправки. Exactly-once внешнего действия не гарантируется.
auto_confirm_bookings — явная политика владельца аккаунта, уникальный ключ бизнес-операции на booking; только достоверно новые pending, не отменённые/просроченные/неоднозначные. Отмена и отправка по разрешённой команде агента.

## 8. Agent API
GET /api/v1/accounts
GET /api/v1/accounts/{account_id}/dialogs
GET /api/v1/accounts/{account_id}/dialogs/{conversation_id}/messages
GET /api/v1/accounts/{account_id}/appointments
GET /api/v1/accounts/{account_id}/appointments/{id}
GET /api/v1/accounts/{account_id}/listings
GET /api/v1/accounts/{account_id}/profile
GET /api/v1/accounts/{account_id}/devices
GET /api/v1/accounts/{account_id}/events
POST /api/v1/commands
GET /api/v1/commands/{command_id}
Списки: limit, фильтры, непрозрачный cursor, ответ {"items":[],"next_cursor":null}. Инкрементальное чтение событий. Нет прямого доступа агентов к SQLite или credentials.

## 9. Безопасность и эксплуатация
TLS verification, отдельные device/agent/admin credentials, account ACL на каждый запрос, хеши bearer tokens, отзыв/ротация, rate/size limits, параметризованный SQL, аудит, без секретов и клиентских PII в технических логах. Запрет произвольного JS/URL/shell в командах. Шифрованные резервные копии, политика retention/deletion.
SQLite WAL, foreign keys, busy timeout, транзакции, миграции, индексы, проверяемый backup/restore. /healthz, /readyz. Метрики устройств и last seen, accepted/duplicates/rejected, latency, очередь команд, uncertain, auth errors, DB size, backup status.

## 10. Тесты и этапы
Обязательны: Java RSA compatibility, nonce/account/TTL/version, duplicate/conflict/partial ACK, потеря ответа после commit, restart, account isolation, неполные/неизвестные поля, messages before dialogs, duplicate commands, concurrent leases, lease expiry before/after start, repeated results, credential revocation, receiver migration, backup restore.
P0: bootstrap, auth, batch ingestion, idempotency, SQLite migrations, dialogs/messages/appointments.
P1: commands, leases/start/results/reconciliation, agent API, auto-confirm policy.
P2: health, дополнительные сущности, backups, receiver migration, scaling.
Для интеграции предоставить HTTPS bootstrap/receiver URLs, DER public key, secure credentials provisioning, OpenAPI 3.1, JSON fixtures, deployment instructions, test report.
Вести локальный ROADMAP.md в каждом репозитории. Не изменять Android из серверного контура. Форматы bootstrap и batch сверены с Android BootstrapClient/ServerAssignment/SyncEngine; модели объектов частично реализованы, account verification и booking normalization не завершены; команды и дополнительные события — целевой контракт.


## Profile availability (planned agent contract)

One calendar per verified account_id. Collect seller availability using the first available 900-second service in response order, every four hours and on explicit agent refresh. Editing availability is booking-specific and MUST NOT replace the profile calendar.

Event type `availability.observed`: account_id, observed_at_ms, slot_seconds=900, from, to (Unix seconds), intervals (sorted disjoint half-open [start,end] Unix-second pairs), slot_count. A successful complete snapshot replaces the previous snapshot atomically; failed or truncated responses never replace it. Missing or stale coverage is unknown, not unavailable. No reservation or guarantee is implied.

Agent methods (target contract, not yet deployed):
- availability.get(account_id, from, to, duration_minutes): candidate starts on the 900-second grid whose entire duration fits within a free interval and requested range.
- availability.check(account_id, start, duration_minutes): available/unavailable/unknown with observed_at_ms.
- availability.next(account_id, from, to, duration_minutes): first candidate or null with coverage status.
- availability.refresh(account_id, command_id): authenticated asynchronous refresh, coalesced per account, result reports snapshot timestamp or failure. No booking mutation.
All timestamps are Unix seconds except observed_at_ms. Responses include coverage and freshness; snapshots older than four hours are stale. Booking rescheduling must revalidate using the booking-specific edit form before submission. Agent authorization is account-scoped.

### Service catalog snapshot
Event `services.observed`: account_id, observed_at_ms, services (complete array of objects: id, title, duration_seconds, price_raw, i). IDs are strings; price_raw preserves the upstream integer without assuming currency units; i preserves the upstream boolean. Catalog and calendar share observed_at_ms when collected together. Receiver must scope snapshots by authenticated account, reject malformed snapshots and prevent older observations replacing newer ones. Agent method `services.get(account_id)` returns latest catalog with freshness metadata (target contract).
