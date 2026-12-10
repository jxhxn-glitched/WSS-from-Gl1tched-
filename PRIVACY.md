# Privacy Policy — WSS by gl1tched

Last updated: 10 December 2026

WSS ("the app") is a local WhatsApp status saver. This policy explains exactly what the app does with your information.

## Summary

**The app collects nothing. It has no internet permission and cannot send data anywhere.**

## What the app accesses

- The app reads image and video files from WhatsApp's status folders on your device (`Android/media/com.whatsapp/.../Media/.Statuses`, the WhatsApp Business equivalent, and legacy paths).
- When you tap Save, the selected files are copied to your own gallery under `Pictures/WSS` or `Movies/WSS`.

All processing happens on your device. No file names, media, usage data, identifiers, or diagnostics leave your device.

## What the app does not do

- No account, sign-in, or personal details.
- No analytics, crash reporting, advertising, or tracking SDKs.
- No network requests of any kind (the `INTERNET` permission is not declared).
- No background services, notifications, or scheduled jobs.
- No access to contacts, location, camera, microphone, or messaging content.

## Permissions

- **All files access** (`MANAGE_EXTERNAL_STORAGE`) is required to read WhatsApp's hidden `.Statuses` folder. It is used only to list and copy status files.
- Legacy storage permissions are used on older Android versions for the same purpose.

You can revoke access at any time in Android Settings. The app will simply stop listing statuses.

## Children

The app is not directed at children and collects no data from anyone.

## Changes

Any future change to this policy will be published in this repository with an updated date.

## Contact

Open an issue in this repository or contact the developer through the store listing.
