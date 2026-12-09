# Adding a ROM Hook Adapter

Fingerprint Quick-Arc isolates all SystemUI class and method hooks behind `com.quickarc.xposed.adapters.RomHookAdapter`. This keeps AOSP hooks clean and makes it straightforward to add support for OEM skins (One UI, OxygenOS / ColorOS, HyperOS, etc.).

## 1. Implement `RomHookAdapter`

Create a new class in `app/src/main/java/com/quickarc/xposed/adapters/` implementing:

- `detectCompatibility(lpparam)`: Return `true` only if your target OEM SystemUI classes exist.
- `hookUnlockSuccess(lpparam, callback)`: Invoke `callback(UnlockContext(isAod, sensorCenter))` when fingerprint authentication succeeds.
- `hookTouchPipeline(lpparam, callback)`: Forward continuous `MotionEvent` updates (`ACTION_DOWN`, `ACTION_MOVE`, `ACTION_UP`, `ACTION_CANCEL`) to `callback(event)`. Return `true` when the event is consumed by the open arc overlay.
- `getUdfpsCenterCoordinates()`: Return the under-display sensor center in screen coordinates, or `null` to fall back to the initial `ACTION_DOWN` coordinate.

## 2. Register the Adapter

Add an instance of your adapter to `HookEntry.adapters` before `AospHookAdapter()` if your OEM ROM also ships AOSP classes.

## 3. Guidelines

- Always use `XposedHelpers.findClassIfExists` so missing classes on other firmware versions fail gracefully without crashing SystemUI.
- Keep `SafeModeGuard` intact: never bypass it in an adapter.
