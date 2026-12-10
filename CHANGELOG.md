# Changelog

## 1.6.2 — Faster intro, no black gap

- Intro now plays at **0.85× speed (~5.1s)** instead of the full 6s.
- Removed the black screen after the animation: the black backdrop now fades with the hero while the app UI enters underneath, so the intro cross-dissolves straight into the app.
- Tap-to-skip fade shortened from 180ms to 140ms.
- On natural finish the intro view is removed instantly because the backdrop is already transparent.

## 1.6.1 — Intro timing match

- The native launch intro now runs the full original **6s** timeline instead of a compressed 4.3s version, so it matches `splash-intro-v3.html` timing.
- The app entrance now starts underneath the intro fade, removing the black gap between the animation ending and the UI appearing.
- Tap anywhere during the intro to skip straight into the app.

## 1.6.0 — Native launch intro

- Added the full WSS launch animation as a native view: obsidian squircle, tri-arc status ring, drawing arrow, glass sheen, masked wordmark and the Gl1tched footer with its silver sweep and RGB glitch.
- Plays in about 4.3s and hands straight into the app; tap anywhere to skip.
- New launcher icon built from the exact 512px upload, with density fallbacks and a monochrome themed-icon layer.

## 1.5.1 — Swipe fix

- Fixed swipe navigation in the viewer. Swipes are now detected at the activity level, so they work over images, video surfaces and controls.
- Slow swipes work too, not just fast flings.

## 1.5.0 — Built-in viewer

- Tap any status to open it full-screen inside the app.
- Videos play in place with playback controls; images open edge-to-edge.
- Swipe left/right to move through the current tab.
- Save or select directly from the viewer.
- Selection moved to the card's circle button or a long-press; the card tap now opens.
- Updated hint text to match the new gestures.

## 1.4.1 — Selection fixes

- Fixed the active Images/Videos label disappearing behind the sliding pill.
- Removed Save All: the button now saves **only selected** statuses.
- Save button shows “Select to save” and stays dimmed until something is selected.
- Saving never overwrites: duplicate media names get a numbered suffix.
- Bottom hint no longer overlaps the Save button.

## 1.4 — Premium UI

- Complete visual redesign: deep emerald palette, ambient glow, floating cards.
- Staggered card entrance animations, spring tab pill, press-scale feedback.
- Animated selection badges with overshoot easing and haptics.
- Rotating reload control and animated snackbars.
- Permission flow rebuilt as an animated modal card.
- Save destinations renamed to `Pictures/WSS` and `Movies/WSS`.
- App name set to **WSS by gl1tched**.

## 1.3

- Original Status Saver release by gl1tched.
