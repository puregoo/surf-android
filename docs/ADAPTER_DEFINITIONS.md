# Adapter Definitions

Android is a generic runtime. End users must not edit CSS selectors. Developer diagnostics may inspect DOM and test rules.

Adapter packages are independently versioned JSON documents, initially bundled as a local fixture and later fetched from the assigned Surf server. A package declares adapter ID, schema version, revision, compatible runtime versions, allowed origins, page contexts, modules, object selectors with ordered fallbacks, field extraction rules, normalization maps and required-field validation. Missing or ambiguous fields must not be invented. Prefer stable semantic attributes and structural relationships over generated classes.

Messaging and appointments are separate modules. Appointments include services and cancellation actor. Message text is always captured and displayed in diagnostics.

Distribution: authenticated HTTPS manifest, signed package with trusted signing key, size and schema validation, origin restrictions, atomic activation, last-known-good cache, rollback and staged rollout. Check on startup and periodically; keep working offline with cached rules. Reject incompatible or invalid packages. Never accept arbitrary JavaScript from a declarative package; action scenarios require separate authenticated, scoped controls.

Initial implementation: local versioned JSON fixture, parser, validation, generic extraction runtime and fixture tests. No server dependency until capture validation. Remove end-user CSS editor; retain read-only developer inspector. No APK update required for compatible rule changes after remote distribution is implemented.

## Bootstrap and temporary distribution
Ship baseline dictionaries in APK assets. Start immediately with the last validated cached package, otherwise bundled baseline. Check for updates asynchronously on startup and at a configurable interval (initially 6 hours). GitHub Pages is the proposed temporary static distribution source, with a manifest containing module, revision, schema, package URL, SHA-256 and signature. Publish only tested, signed releases, not development branch HEAD. Use a pinned trusted public key; never store signing secrets in the public repository. Do not send customer data to GitHub. Keep current and previous validated packages and reject invalid or incompatible updates. Offline operation must not depend on the update endpoint. Later replace the distribution provider with the Surf control plane without changing the interpreter or package format. GitHub Pages endpoint is not yet provisioned.

## Signing setup (operator only)
Generate an RSA 3072-bit private key on a trusted operator machine outside the repository: openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out adapter-private.pem. Export the public key using openssl pkey -in adapter-private.pem -pubout -outform DER -out public-key.der. Commit only the DER public key under app/src/main/assets/adapters/. Configure ADAPTER_SIGNING_KEY as a protected github-pages environment secret, restrict deployment to a reviewed release branch and enable required reviewers. Enable Pages with GitHub Actions as source. Never upload the private key to the repository or chat. The workflow verifies the public key matches before signing. Until provisioned, updates remain disabled. The manifest is an untrusted index; signed payload revision and module are authoritative.
