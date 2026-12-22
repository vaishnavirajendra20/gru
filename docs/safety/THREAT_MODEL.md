# Untrusted content and prompt injection (Part 1.8, T1.8.7)

## Assets
The user's documents and notes, learning memory, app rules and settings, device storage, the privacy promise (nothing leaves the device).

## Untrusted inputs
Imported document text and metadata, file names, OCR output, handwriting and speech transcripts, imported backups, downloaded models and catalogue entries, **model output itself**, tool and maths-engine results.

## Threats and controls
| Threat | Control |
|---|---|
| Instructions hidden in a document or scan ("ignore previous instructions") | Retrieved text goes in a delimited data section; the system rules say it is data. Do not rely on the model: it has no tool that can change rules, memory, settings or files, or reach the network |
| Injected text writes false facts into memory | Only app code writes memory, from typed events with provenance; model text is never stored as a user fact without confirmation |
| Model asks for a tool call it should not make | Fixed allow-list of tools with typed, validated arguments; maths engine only in the first release, with time, size and depth limits; no shell, file path, URL or code execution |
| Model output rendered as active content (diagram, maths, links) | Structured schema validation; no script execution; no remote images or links loaded; any web view has JavaScript limited to the bundled renderer and no network |
| Malicious or broken files (zip bombs, huge images, malformed PDF) | Size and page limits, time-outs, parsing off the main thread, fail per page with a message |
| Path traversal or unsafe names in imports and backups | App generates storage names; archive entries validated; backups authenticated before restore |
| Tampered model file | User-imported file, checksum from the built-in catalogue, verify before load |
| Private text leaking through logs, crash reports, third-party libraries | Content-free logging; no reporting SDKs; merged-manifest permission allow-list (see OFFLINE_PRIVACY section 3); dependency review |
| Other apps reading data | App-private storage; only the launcher activity is exported; no exported providers |

## Tool-permission boundary
| Component | May | May not |
|---|---|---|
| Language model | produce text and structured proposals | call anything directly, write storage, change settings |
| Tool dispatcher | call allow-listed local tools | network, files, arbitrary code |
| Memory manager | write typed, sourced records | accept raw model text as fact |

## Tests
`datasets/safety/v1` has 10 injection cases. Extend with injected PDFs, scans and handwriting when those pipelines exist; Part 11.7 does a manual red-team.

## Residual risk
Injected text can still distort one answer's wording. Citations, verification and "data cannot act" limit the damage.
