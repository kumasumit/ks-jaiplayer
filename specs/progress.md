---
type: Plan
title: Progress
description: KS JaiPlayer's checkpoint: phase, work done, pending tasks, blockers and the exact next action.
tags: [plan, progress, checkpoint]
---

# Progress

Updated 2026-11-28. KS JaiPlayer is the suite's active app ([KS-Suite progress](https://github.com/kumasumit/ks-suite/blob/main/specs/progress.md)).

- **Phase:** 1.12.0 on `dev`; DEV builds, then the release pull request and the owner's test.
- **Production:** v1.11.3 (phone, Google TV, macOS), `windows-v1.8.0`. **ks-utility:** v0.19.0.
- **Class:** C, confirmed ([Audit](plan-standards.md)).
- **In 1.12.0:** lighter desktop app (GPU texture cache 64 MB, 99 unused libVLC plugins out, no other-chip Skia library on macOS); DEV variant side by side ([DEV builds side by side](dev-variant.md)); [Audio effects](audio-effects.md); on phones the player bar's speed, episode and plugin buttons on a second row (the audio-track button was cut off before).
- **Tests:** 71 desktop tests, none failing (2026-11-28), including `AudioEffectsTest` and `VlcEqualizerIntegrationTest` (bundled libVLC). Phone emulator: stereo WAV and 5.1 AAC play with Night mode and Dialogue 10, the panel opens, Custom shows the equalizer and is saved.
- **DEV builds:** 46204448470 (`6e13616`, macOS native video layer), all green: dev-android, dev-windows, dev-macos-arm64, dev-macos-x64; the layer built on both Mac runners. Before it: with the AC-3/E-AC-3 decoder, run 46158416875 (`881a024`), all jobs green, APKs signed by the DEV key; phone and Google TV emulators play AC-3 and E-AC-3 (5.1 and stereo) with sound, DTS picture only. Earlier release candidate run 46152779805 (`b9d0bd4`, ks-utility v0.19.0, workflow at `@main`; Gate 1 scope: PR #6 + P0-A + P0-B); APKs signed by the DEV key (`CN=KS-Suite DEV`), `com.ks.jaiplayer.dev`; the macOS DEV app `com.ks.jaiplayer.dev`, ad hoc. Before it 46138270644 (`63e650c`), all green: dev-android, dev-windows, dev-macos-arm64, dev-macos-x64. Before it 46108381085 (`47b0979`), which adds over `fe14942`: macOS DEV opens files from Open With, Android release builds profileable, audio description strings. Earlier: 46055963743 (`fe14942`), 46047978458 (`2fb2afd`), 46044658210 (`13df3b4`).
- **Playback work:** follows the [Playback plan](plan-playback.md); P0 in progress, then Gate 1 (no DEV build, tag or release before it). From the earlier brief: Job 1 done ([Android playback CPU](plan-android-cpu.md)); Job 2 done ([macOS playback](plan-macos-playback.md), 63e650c).
- **Size and speed (DEV `fe14942` vs v1.11.3):** phone APK +18 KB; dmg arm64 83.3 vs 103.3 MB, x64 89.1 vs 113.1 MB, msi 82.2 vs 96.9 MB. macOS start-up 0.82–0.85 s vs 0.88 s; playing footprint 497 MB at 1080p, 514 MB at 4K (before the GPU cache limit about 739 and 721 MB); CPU unchanged. Against VLC 3.0.24 / IINA 1.5.1 on the same files: JaiPlayer starts fastest, VLC uses less memory and CPU while playing (frame copy design). Android (Pixel 11): whole-device CPU level with MX Player at 1080p60 1× ([Android playback CPU](plan-android-cpu.md)); Against VLC 3.7.2 and MX Player on the Pixel 11 (`63e650c`): least memory, fewest dropped frames, fastest start; VLC uses less CPU. Google TV and Windows: not measured.
- **P0-A done (`ae9c4a1`):** unplayable audio no longer stops a video; the Pixel 11 Dolby failure is also in 1.11.3 ([details](plan-android-cpu.md)). **P0-B done:** HDR tone mapping on desktop ([details](plan-macos-playback.md)). **At Gate 1:** no DEV build of these fixes yet.
- **Pending:** the owner's manual test. Hindi terms are on ks-utility `dev` (1a19951) for owner review.
- **Owner:** manual test of the DEV builds (side by side, every audio preset per platform, Windows and real devices); approval in the pull request. Recommended: Dependabot alerts on.
- **Release pull request:** `dev` → `main`, open, waiting for the owner's test and approval (link in the KS-Suite progress row).
- **Release candidate tested (2026-11-28):** run 46152779805 on Mac and Pixel 11, DEV beside 1.11.3: 1080p film, AC-3 with and without a second track, 4K HDR colour, subtitles, all 9 presets, seek, pause, speed pass; http plays on Android; desktop cannot open http links (as in 1.11.3, for P2). Details in PR #6.
- **Checkpoint (end of 2026-11-28):** DEV run [46165982179](https://github.com/kumasumit/ks-jaiplayer/actions/runs/46165982179) on the head code `7c718d8` (decoder and macOS trial): all jobs green; APKs signed by the DEV key (phone 3,192,844 bytes, TV 3,196,941), Mac DEV app ad hoc, no native video layer file packaged. Mac, trial flag unset, one launch each: HDR colour as before (mean 106, 84, 148), Sintel and 4K HDR draw every frame, no exception. Pull request [#6](https://github.com/kumasumit/ks-jaiplayer/pull/6) is open and unmerged; its text still names run 46158416875. Nothing merged, tagged or released. The Mac has this build installed; the Pixel 11 still has `881a024`. Open handoff: tag ks-utility's `dev` commits.
- **Release candidate check (2026-11-29), run 46165982179 (`7c718d8`):** Pixel 11 smoke test passed: AC-3, E-AC-3, AC-3+AAC, AAC and 4K HDR play, DTS picture only; seek, pause, resume, Home and back; 5 cold launches playing (123–181 ms); no crash. Mac (installed app identical to the run's dmg, trial flag unset): 10 of 10 launches clean (5 file opens through `open`, 3 from the command line, 2 to the home screen): every file played, first frame 0.85–1.18 s, no error or crash report; the app was ended by SIGTERM, so quitting from the menu was not checked; two `open` runs of 60 fps HDR files drew 56–59 of 60–61 decoded frames. In a first round, 4 file opens stayed at 0:00 because macOS was asking for access to Downloads (an ad hoc build counts as a new app); after Allow all played. **`dev` has since moved on (`6e13616`, route A in the app): this check does not cover it; the release needs a new DEV build and check.**
- **Release candidate check on the head build (2026-11-29), run [46205472817](https://github.com/kumasumit/ks-jaiplayer/actions/runs/46205472817) (`2ef6874`, route A in, owner's decision):** all jobs green; APKs signed by the DEV key (phone 3,192,840 bytes), dmg 83.4 / 89.2 MB, msi 82.3 MB, `libjaivideolayer.dylib` packaged. **Mac** (layer on, test files outside Downloads): 10 of 10 launches clean (ended by SIGTERM; menu quit not checked), every file plays at its frame rate, first frame 0.81–1.73 s, no error or crash report. HDR10 4K plays in the layer; on this non-XDR display its picture is more saturated than VLC's (mean (118, 83, 189) against (112, 83, 161); old path (97, 80, 139)), by screenshot only. **Pixel 11:** AC-3, E-AC-3, AC-3+AAC, AAC, 4K HDR play, DTS picture only; seek, pause, resume, Home and back; 5 cold launches (142–172 ms); no crash.
- **Defect found: green strip at the bottom of the picture on macOS** (layer on and off). 1080p HDR10 (decoded 1920×1088): about 9 screen rows green in this build, none in 1.11.3 with the same file, so new in 1.12.0 (first seen after the 10-bit P010 change; not traced). Sintel 1920×834: about 20 rows, also in 1.11.3. VLC shows none. Not fixed; the Windows build shares the old frame path and is unchecked.
- **Testing stopped here (2026-11-29, owner):** last tested build is run 46205472817 (`2ef6874`): 10 Mac launches, HDR screenshots and the Pixel 11 checks done; the Google TV, the comparison with VLC and MX Player and the stress test were not run on it; menu quit unchecked. Owner's decisions: Picture-in-Picture goes into 1.12.0, and the Opus session finishes HDR, Picture-in-Picture and the green-strip fix and makes the final DEV build. No testing, DEV build or code push from the testing session meanwhile. A green-strip fix drafted by the testing session (77 of 78 desktop tests passed; one equalizer audio test failed, not investigated) was handed over uncommitted.
- **Next action:** wait for the final DEV build; then test it on the Pixel 11, the Lumio Google TV (adb `192.168.1.7:5555`, unreachable at last try) and the Mac: installed size, CPU, memory and start time against VLC and MX Player; HDR, Picture-in-Picture and the green strip; Dolby 5.1; the stress test. Record in specs, update PR #6, report for the owner's manual test.

## Completion criteria

From the [Playback plan](plan-playback.md).

| # | Criterion | Status | Evidence so far |
|---|---|---|---|
| 1 | HDR colour correct | open | Desktop tone mapping done, close to VLC; files without colour metadata, real HDR films, Windows still open ([macOS](plan-macos-playback.md)) |
| 2 | AC-3/E-AC-3 resolved, codec matrix validated | open | AC-3/E-AC-3 sound on Pixel 11 and emulators (`881a024`); [matrix](plan-audio-codecs.md); Windows, real Google TV and passthrough open |
| 3 | Native video view trial and approved solution | open | macOS trial done; route A (AVSampleBufferDisplayLayer) approved by the owner 2026-11-29 (Gate 3) and built on `dev`: app CPU 40–45 % lower on HDR; PiP, an XDR display and a real HDR film still open ([macOS](plan-macos-playback.md)) |
| 4 | CPU, GPU, memory, battery optimized from measurements | open | Part: [macOS](plan-macos-playback.md), [Android](plan-android-cpu.md); battery not proven |
| 5 | Android 4× investigation | open | Not started (P1-D) |
| 6 | Audio enhancement presets validated | open | Automated tests and emulator only; owner listening test pending |
| 7 | Hardware-accelerated playback validated | open | Part: Pixel 11 decoder flags, macOS VideoToolbox run; TV and Windows open |
| 8 | Subtitles, audio tracks, seeking, speed, background playback | open | Not validated as a set |
| 9 | Local files, HTTP and HLS | open | Local files only in recent runs |
| 10 | Real films tested | open | Sintel only, short runs |
| 11 | Size, start-up, smoothness preserved | open | Measured for `63e650c`; re-check at release |
| 12 | Android, Google TV, macOS, Windows validated | open | Windows and real Google TV open |
| 13 | Versioned playback interface for Streamflix | open | Waits for the specification (P2-M) |
| 14 | DEV builds for all platforms | open | `63e650c` has them; the final build is still to come |
| 15 | Owner's manual test and PR approval | open | Pending |
| 16 | Production release published and verified | open | Pending |
