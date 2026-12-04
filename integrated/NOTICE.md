# Taiwan Music Top 10 — integrated fork, V2.1.0

This is an independent modified GPL-3.0-or-later distribution of NewPipe v0.28.8, not an official NewPipe product. Original copyright notices and license remain intact. Upstream exact revision: 84d7db5c1348a1a2f73c80970b977d8e1ef6a83d.
Source: https://github.com/TeamNewPipe/NewPipe/tree/84d7db5c1348a1a2f73c80970b977d8e1ef6a83d
Modifications: add a chart launcher, daily chart job, parser/cache, own app icon, application ID tw.music.top10, app name/version, direct call to the existing player service, and packaging/verification scripts. Full corresponding modified source accompanies any integrated APK publication. Original third-party notices remain within the upstream application.

V1.6: Four independent daily regional chart caches, region validation, and in-app pause/resume using the existing player service. No new bundled APK or installer permissions.

V1.7: Refresh all four regional charts when the launcher activity enters the foreground. Use region-specific locks and independent concurrent requests, preserve last valid cache on failures, display chart and fetch dates, and test refresh request state.

V1.8: Parse up to 100 contiguous source ranks, skip unidentified and duplicate video IDs, preserve original ranking, and fill ten when available. Prefer higher reported audio bitrate and provide optional session-scoped EQ with safe nonpositive gains. Preserve upstream playback and original source access limitations.

V1.9: Remove manual sound controls from chart UI. Choose EQ per current media item from title and genre/tag metadata. Unknown, conflicting, classical and instrumental cases keep original sound. No microphone, external inference, recording or positive EQ gain. Audio session scoped effects follow background playback. Metadata rules are not acoustic signal analysis.

V2.0: Replace worldwide aggregate with 68 source-listed country/territory champions. Validate dates and country headings, skip unidentified champions, retain per-country dated cache on errors. Bounded concurrency, stop further requests on rate-limit/service-unavailable errors, progressive rendering with a two-second UI throttle, deduplicated playback with exact selected item mapping. No player-engine change.

V2.1: Add pinned YAMNet classification model (Apache-2.0; exact model hash and embedded labels, model license in assets), LiteRT 1.4.2 CPU runtime, PCM audio processor and FFT/RMS feature analysis, two-window confidence gate, attenuation-only three-band complementary-filter processing and smoothed gain. Unsupported PCM or failed model leaves original audio. No microphone, no audio uploads or recordings. ARM64-only native runtime. EfficientAT is not bundled in this phase. RMS is not LUFS, and acoustic quality has not been validated on a device.

V2.1.1: Fix the reported ERROR_CODE_FAILED_RUNTIME_CHECK / IllegalArgumentException (The source buffer is this buffer) by rejecting empty input before BaseAudioProcessor allocates or clears its reusable output, guarding empty remainder copies, and giving each DefaultAudioSink its own AdaptiveAudioProcessor. The JVM regression suite uses the actual ExoPlayer 2.19.1 AudioProcessingPipeline and exercises empty input before first PCM, consecutive input/drain, EOS, reset, independent processors, format changes and incomplete-frame remainder preservation. Test report required before signing. Model and DSP remain unchanged; Android hardware playback remains to be verified.
