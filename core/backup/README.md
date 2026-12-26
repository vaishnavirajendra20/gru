# :core:backup

**Purpose:** Backup, restore and moving to another device (plan Part 10.1).

**Public API:** `BackupService` (`export`, `prepare`, `applyPending`), `BackupRecord`, `BackupProblem`.

**Format:** a zip of the app's files (not models or exports), a consistent copy of the database and the settings, with
a list of every file's size and SHA-256 as its last entry. With a passphrase it is sealed with AES-256-GCM in pieces,
the key made by PBKDF2 (600,000 rounds). A lost passphrase cannot be recovered.

**Invariants:** A restore is checked whole before anything changes, takes over at the next start, and can be cut off and
run again. The database is restored as a database, with its integrity and foreign keys checked; nothing is ever read
back into it from a JSON export.
