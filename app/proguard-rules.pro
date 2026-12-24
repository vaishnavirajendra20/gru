# R8 rules for the release build. Add rules here only with a documented reason.

# A full disk is survived only for a failure marked as coming from a coroutine (FullDisk.kt), found by this name.
-keepnames class kotlinx.coroutines.internal.DiagnosticCoroutineContextException
