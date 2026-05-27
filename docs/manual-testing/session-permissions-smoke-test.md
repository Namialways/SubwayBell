# Session Permissions Smoke Test

Date: 2026-05-27

## Goal

Verify that a route session gives clear permission guidance before starting and can enter foreground service mode after permissions are granted.

## Prerequisites

- Install the debug APK on a physical Android device.
- Clear app data before the first pass if you want to test the denied-permission path.
- Have at least one valid route preset in local data.

## Test Steps

1. Open the app and select a route preset.
2. Navigate to the active session screen.
3. With permissions denied, verify the start button is disabled and required permission text is visible.
4. Tap `Grant required`.
5. Grant precise location and notification permission when prompted.
6. Return to the session screen and tap `Refresh permissions` if the screen has not refreshed yet.
7. Tap `Grant background`.
8. Grant background location when Android allows it, or manually enable `Allow all the time` from app settings if Android routes you there.
9. Tap `Open battery settings`.
10. Approve battery optimization exemption if the system shows the request.
11. Return to the session screen and verify only non-blocking warnings remain, or `Permissions ready` is shown.
12. Tap `Start / restart`.
13. Verify the foreground notification appears and shows route progress text.
14. Lock the screen for at least one minute and verify the foreground notification remains visible.
15. Stop the session from the app or notification action.

## Expected Results

- Missing precise location or notification permission blocks visible session start.
- Missing background location or battery exemption is shown as a warning.
- Permission action buttons launch Android permission or settings flows.
- The session can start after required permissions are granted.
- The foreground notification remains visible while the session is active.
