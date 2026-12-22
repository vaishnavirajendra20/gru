# AICore and Gemini Nano (T1.5.3, optional)

Read 2026-12-22 from developer.android.com/ai/gemini-nano and developers.google.com/ml-kit/genai (including the ML Kit GenAI additional terms dated 2025-05-14). No code was run: availability is per device and no listed device is owned.

## What it is
Gemini Nano runs inside the AICore system service. The app talks to it through the ML Kit GenAI Prompt API (`com.google.mlkit:genai-prompt`, `GenerativeModel`). The app cannot bring its own model; it can pick a release stage (STABLE or PREVIEW) and a preference (FULL or FAST).

## Availability
- Only on devices on Google's list (Nano 2, 3 and 4 tables). Some tablets are listed (for example Galaxy Tab S12 series, OnePlus Pad 3, some Lenovo tablets). The Galaxy M55 (owner's phone) was not seen on the lists read. No minimum Android version, language list or download size is stated.
- Runtime check: `checkStatus()` returns UNAVAILABLE, DOWNLOADABLE, DOWNLOADING or AVAILABLE; there is no way to list configurations in advance. Docs tell developers to implement a fallback.
- First inference may take up to a minute. Download goes through the system, not the app.

## Limits
- Per-app quota (`BUSY`, `PER_APP_BATTERY_USE_QUOTA_EXCEEDED`); numeric quotas not stated. Most APIs are for foreground, interactive use; background calls may be blocked (`BACKGROUND_USE_BLOCKED`), which conflicts with background indexing and long jobs.
- Direct prompt access is GA; structured output, function calling and caching are Experimental. Terms forbid production use of Preview or Experimental services.

## Terms to review before any use
Users must be 18 or older and apps aimed at under-18s are not allowed. Our launch segment is senior secondary (D-003), which includes students under 18. That alone is a blocker for relying on AICore for the core tutor until the terms are reviewed by the owner.

## Verdict (draft)
Keep as an optional, device-gated accelerator at most; never the primary or only runtime. Local-first rule: it is on-device, but the model and its updates are controlled by Google and by device lists. Decision input for D-015.
