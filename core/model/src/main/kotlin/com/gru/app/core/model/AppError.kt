package com.gru.app.core.model

/** Closed list of failures (`docs/architecture/INTERFACES.md`). The UI turns each into a message; logs use the name. */
enum class AppError {
    StorageFull,
    FileUnreadable,
    FileProtected,
    FileTooLarge,
    UnsupportedFormat,
    UnsupportedLanguage,
    ParseFailed,
    OcrFailed,
    ModelMissing,
    ModelCorrupt,
    ModelIncompatible,
    LicenceNotAccepted,
    PromptTooLong,
    OutOfMemory,
    ThermalLimit,
    Cancelled,
    Timeout,
    InvalidOutput,
    ToolRejected,
    DatabaseFailed,
    IndexCorrupt,
    BackupInvalid,
    Unknown,
}
