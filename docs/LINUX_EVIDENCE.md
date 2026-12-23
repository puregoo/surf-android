# Linux evidence migration
Sources: avito_interfaces_developer_spec.md §1.3, §1.4, UC-2/3/6; Surf Avito Bridge 0.50 and 0.51.1 testing reports (2026-12-20). No customer identifiers, keys or raw captures copied.
- DOM message marker message; messageText/messageChunk/messageImage/messageLink; history container messagesHistory/list. No stable message ID in DOM. Never invent one from text.
- Dialog links a[href*="/profile/messenger/channel/"]; mobile shell may omit anchors. Extract channel ID only from validated Avito URL. Do not equate authorId with channelId.
- Structured message response messages[] or success.messages[]; id, authorId, body.text.text, body.image.imageId, body.composite.chunks[].text.text. History cursor/hasMore reported in 0.51.1.
- Roster getChannels: reports differ on availability of channelId/id; accept only validated channel identifiers, never authorId.
- Unread counters may be nested under success; missing counter is unknown, not zero.
- Appointment link /service/booking/<numeric id>; composite text is a signal, not proof of booking ID or current status. Account selector remains unverified.
## Hybrid design
Use authorized read-only structured responses when available; DOM candidates provide supplementary observations, not authoritative message identity. Bind every response to verified account, document generation and channel. Drop stale results. Merge by account + channel + message ID; no text-only matching. Keep source and completeness metadata; absent fields do not erase known fields. Unknown account disables cross-page correlation. No new network polling or interception enabled by this change. Prefer supported API; respect access restrictions and stop on 403/429. No cookies or tokens exported.
## Regression fixtures
Reconstruct minimal anonymized structures from documented observations; distinguish reconstructed fixtures from raw captures. Existing synthetic selectors are not production evidence. Android device verification remains mandatory.
