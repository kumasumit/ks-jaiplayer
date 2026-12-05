---
type: Reference
title: Issues
description: The ledger of JaiPlayer's issues, each with its ID, when it was found, its fix and the regression test that keeps it fixed.
tags: [issues, regression, testing]
---

# Issues

Rules: [Issue tracking and regression tests](https://github.com/kumasumit/KS-Suite/blob/main/specs/issue-tracking.md). Prefix `JP`, newest first. Backfilled on 2026-12-04 with the issues fixed since 2026-11-30; `--:--` is a time the report does not give.

| ID | Found | Platform | Issue | Status | Fixed in | Test |
|---|---|---|---|---|---|---|
| JP-013 | 2026-12-05 night | Windows | The menu bar (File, Playback, View, Help) stays light in Dark, with the in-app Dark setting and with System default plus Windows dark; the native Windows menu bar cannot be themed from Java | fixed | (this commit) | [AppMenuBarTest](https://github.com/kumasumit/ks-jaiplayer/blob/dev/shared/src/desktopTest/kotlin/com/ks/jaiplayer/desktop/AppMenuBarTest.kt): `theMenuBarColoursFollowTheTheme`. Windows now draws its own bar |
| JP-012 | 2026-12-05 night | Windows | The menu bar changed language only after a restart, while the rest of the window changed at once | fixed | (this commit) | [AppMenuBarTest](https://github.com/kumasumit/ks-jaiplayer/blob/dev/shared/src/desktopTest/kotlin/com/ks/jaiplayer/desktop/AppMenuBarTest.kt): `windowsDrawsItsOwnMenuBarAndMacKeepsTheSystemOne`, `theBarShowsTheLabelsItIsGivenSoANewLanguageShowsAtOnce`, `shortcutsStillMatchWithoutTheNativeBar` |
| JP-011 | 2026-12-05 22:45 | Google TV | The Settings panel fills the screen from the top edge to the bottom edge (y 0–1080), with no margin for the TV's safe area (overscan); found on the Lumio TV | open | | Fix and regression test in the next round |
| JP-010 | 2026-12-05 22:45 | Android | On the Pixel 11 in landscape, the empty main screen's line "Files you play will appear here." (Hindi too) is clipped at the bottom edge: it gets 13 px of height | open | | Fix and regression test in the next round |
| JP-009 | 2026-12-05 --:-- | all | In Hindi, Settings, Plugins showed the plugin names (Recent files, Resume, Subtitles and audio tracks, Picture in picture) in English: each name was a hard-coded string | fixed | a22931a | [PluginNamesTest](https://github.com/kumasumit/ks-jaiplayer/blob/dev/shared/src/desktopTest/kotlin/com/ks/jaiplayer/desktop/PluginNamesTest.kt): `everyBuiltInPluginNameComesFromTheLanguageFiles` |
| JP-008 | 2026-12-04 --:-- | macOS | The Mac update from 1.13.0 to 1.15.0 hit the Gatekeeper prompt, and "Move to Trash" deleted the app | upstream | ks-utility (KU ID to follow) | ks-utility's: a tip in its update messages |
| JP-007 | 2026-12-02 --:-- | Android | A library song with no file extension, renamed by its tags, stopped being a song in Recent and opened as a video | fixed | 1d44b54 | [EpisodesTest](https://github.com/kumasumit/ks-jaiplayer/blob/dev/shared/src/desktopTest/kotlin/com/ks/jaiplayer/EpisodesTest.kt): `aLibraryAudioAddressIsASongWithoutAnExtension`, `aSongRenamedByItsTagsStaysASongInRecentAcrossRuns` |
| JP-006 | 2026-12-01 --:-- | Google TV | Recent files and the folder picker showed songs with a film icon | manual | 2550b04 | The icon is drawn on screen; hand-test checklist item 16 |
| JP-005 | 2026-12-01 --:-- | Google TV | The folder picker read the media list once per app run, so files added while the app ran did not show | manual | 2550b04 | Needs the device's media store; hand-test checklist item 15 |
| JP-004 | 2026-12-01 --:-- | Android | A song opened an empty picture-in-picture window on Home | manual | 5bbf12e | Needs the activity and the system's picture-in-picture; hand-test checklist item 14 |
| JP-003 | 2026-11-30 20:00 | Android | On the Pixel the app switcher only takes the window focus, so the video played on when the app came back | fixed | df42fe0 | [AwayRulesTest](https://github.com/kumasumit/ks-jaiplayer/blob/dev/shared/src/desktopTest/kotlin/com/ks/jaiplayer/AwayRulesTest.kt): `theAppSwitcherThatOnlyTakesTheFocusStaysPaused` and two more |
| JP-002 | 2026-11-30 --:-- | Android | Leaving the player did not pause at once, the notification shade did not play on when closed, and a closed small window kept the video playing | fixed | 328095b | [AwayRulesTest](https://github.com/kumasumit/ks-jaiplayer/blob/dev/shared/src/desktopTest/kotlin/com/ks/jaiplayer/AwayRulesTest.kt): `theShadePausesAndPlaysOnWhenItCloses`, `leavingForAnotherScreenStaysPaused` |
| JP-001 | 2026-11-30 --:-- | Android | A video kept playing when the app switcher took the app out of use | fixed | 09e14c0 | [AwayRulesTest](https://github.com/kumasumit/ks-jaiplayer/blob/dev/shared/src/desktopTest/kotlin/com/ks/jaiplayer/AwayRulesTest.kt): `theAppSwitcherStaysPausedOnReturn`, `theAppSwitcherThatTakesTheFocusFirstAlsoStaysPaused` |
