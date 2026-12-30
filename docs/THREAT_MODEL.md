# Privacy boundary
rock assumes trusted Android, a private device credential, and a user who keeps monitoring enabled.

|Exposure|Assessment|Control|
|---|---|---|
|Replayed authentication, cross-app grants, changed wall clock|Prevented in session engine|One outstanding random request ID, generation and package match, elapsed clock|
|Reboot, process death, service unbind, permission loss|Mitigated|Forget all grants, require new window event after reconnect|
|Cancellation, wrong PIN, concurrent prompts, rotation|Mitigated|Opaque secure host, explicit Home exit, persistent delays, stale result rejection|
|Casual launch, external intents, links, notification taps, rapid switching|Partially mitigated|Window event arrives after launch. Android may delay or suppress activity start|
|Updates, malformed storage, lost keys|Partially mitigated|Validate on load, surface recovery requirement. Monitoring cannot operate without policy|
|Screen wake, split-screen, PiP, transient system UI|Partially mitigated|Invalidate on screen off. Existing visible content may produce no new event|
|Other apps' previews, notification text, widgets, OS compromise, authorized ADB, uninstall, force stop, cleared storage, disabled accessibility|Not preventable by an ordinary Android application|Use OS profile isolation for sensitive workloads|

An enrolled biometric or device credential can administer rock. This includes another person's enrolled prints. A rock PIN is an additional way to open protected apps, never an administrator credential.
