# Security requirements (Part 1.10, T1.10.4)

See also `requirements/OFFLINE_PRIVACY.md`, `safety/THREAT_MODEL.md`, `data/DELETION.md`.

1. No network: no INTERNET permission; allow-list check on every build (D-018).
2. Storage: app-private only; rely on Android's file-based encryption for data at rest. No database-level encryption in the first release (proposed; the owner may require it).
3. Keys: Android Keystore only; none in code or git.
4. Backups and exports: encrypted and authenticated with a key derived from a user passphrase (memory-hard or high-iteration KDF, chosen in Part 10.1); Android cloud backup stays off. As built: the passphrase is optional, a backup without one is a readable zip, and the screen says so.
5. Logs: ids, counts, durations, error codes only; content logging compiled out of release.
6. Imports: size, page and time limits; safe file names; archive entries validated.
7. Models: imported from file, SHA-256 checked against the catalogue before load.
8. Components: only the launcher activity exported; no exported providers or receivers of ours.
9. Dependencies: licence report and manifest check; no analytics, ads or crash-reporting libraries.
10. App lock (PIN or biometric) is not planned; candidate if the owner wants it.
