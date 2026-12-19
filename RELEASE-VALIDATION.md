# Release validation — 1.1.5-dev.4

Compiled the bundle and applied all 26 patches to original Boost 1.14.5: register-safe hooks, native mappings and runtime references passed, along with wrapper regressions and 30 host thread-boundary checks. Applied together with Patcheddit 2.7.0 in both orders, and each patch applied alone and with each one left out. The validator also checks every obfuscated name the runtime code reads by reflection.

Used on a phone on Boost 1.14.5, patched together with Patcheddit 2.7.0: the app starts without errors, and feeds, comments, Remember thread position, the Material search page, post and comment swipe actions, hold-to-preview and Back closing the side menu work.

## Known gaps

- X support is a beta. Material 3 for X (beta) was used on a phone on X 12.19.1-release.0 already patched by Piko, and applied cleanly on top of that build. It has not been checked against a clean X APK patched with Piko and Shikify together in Morphe Manager.
- If you turn off parallel loading, History pages load one at a time instead of using Patcheddit 2.7.0's faster History loading.
- The on-device test tools in `tools/` have not been updated for 1.14.5, so this beta relies on the bundle's own checks and hands-on use.
- A saved login was seen restoring on a device, but the background login that follows it was not confirmed. If it does not run, account details, the inbox count and moderator status can be missing, and a saved token Reddit rejects is not replaced until it expires. Turning off **Instant login** under Loading settings avoids this.
- If Reddit rejects a saved token, the first load can fail until the background login replaces it.
