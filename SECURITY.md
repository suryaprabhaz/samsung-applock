# Security

Use the repository's private vulnerability reporting option if available. Otherwise contact the maintainer through their GitHub profile or open an issue requesting a private channel without sensitive details. Include build and OS versions. Never include credentials or personal logs.

rock protects against casual access. Anyone authorized by the device lock can change settings. The optional PIN is a fallback only for standard apps. It uses PBKDF2-HMAC-SHA256 with 600,000 rounds, a random 16-byte salt and constant-time byte comparison. Delays start at 5 seconds on the third failed attempt and double to 640 seconds. Attempts are saved before verification. Restarting the phone can restart a pending delay. Device authentication permits resetting the PIN in Authentication. If keys are lost, clearing data removes all rules and requires setup again.

An ordinary app cannot enforce access if Android blocks launch, events are missed, the service is stopped or disabled, storage fails or an attacker controls the OS, ADB or device credentials. A protected app may appear before detection. Timed sessions rely on observing departure. System UI, keyboards and permission controllers may not count as leaving. Other windows, notifications and Recents may leak content. See [threat model](docs/THREAT_MODEL.md). Do not rely on a debug certificate as a long-term publisher identity.


## GitHub edition

The updater accepts numeric release tags from the configured public repository, restricts downloads and redirects to GitHub HTTPS hosts, and verifies the digest, package, tag, increasing version code and signer before installation. Android independently checks package signatures and requires confirmation. Checksums alone cannot establish publisher identity. Protect the signing key and GitHub account. No automatic installer clicks or accessibility gestures are used. An untrusted network can prevent or delay updates.

## 1.4.2 review

See the [security review, permissions and remaining device tests](docs/ROCK-1.4.2.md) and [signing identity](docs/SIGNING.md). Use the certificate fingerprint and release checksum together to verify downloads. The earlier previews have incompatible signing keys.

## 1.3 changes

Management authorization never enters saved state. A new activity must verify again. Requests have a 90-second elapsed-time deadline, stale callbacks are ignored and screen-off events received by the monitor or a Lock rock tile action revoke authorization. Both main windows reject touches flagged as obscured. This does not guarantee protection from partial overlays, a compromised OS or a malicious keyboard. See [the audit](docs/AUDIT.md).

The launcher aliases share the same manager and accept no lock, payment or configuration instructions from intent extras. The internal package receiver accepts the system's full-removal action and ignores replacements. Rules remain when visibility alone changes.
