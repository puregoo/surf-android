# Adapter Definitions

Android is a generic runtime. End users must not edit CSS selectors. Developer diagnostics may inspect DOM and test rules.

Adapter packages are independently versioned JSON documents, initially bundled as a local fixture and later fetched from the assigned Surf server. A package declares adapter ID, schema version, revision, compatible runtime versions, allowed origins, page contexts, modules, object selectors with ordered fallbacks, field extraction rules, normalization maps and required-field validation. Missing or ambiguous fields must not be invented. Prefer stable semantic attributes and structural relationships over generated classes.

Messaging and appointments are separate modules. Appointments include services and cancellation actor. Message text is always captured and displayed in diagnostics.

Distribution: authenticated HTTPS manifest, signed package with trusted signing key, size and schema validation, origin restrictions, atomic activation, last-known-good cache, rollback and staged rollout. Check on startup and periodically; keep working offline with cached rules. Reject incompatible or invalid packages. Never accept arbitrary JavaScript from a declarative package; action scenarios require separate authenticated, scoped controls.

Initial implementation: local versioned JSON fixture, parser, validation, generic extraction runtime and fixture tests. No server dependency until capture validation. Remove end-user CSS editor; retain read-only developer inspector. No APK update required for compatible rule changes after remote distribution is implemented.
