# Notes for agents

- **Ignore the desktop version for now.** Don't build, test, fix or port things for `desktop/`
  unless asked. Work on the Android app (`app/`, `core/`). `desktop/` compiles the same sources,
  so it may fall behind or stop building; that is accepted for now.
- Tests: `./gradlew testDebugUnitTest -x cargoBuild` (Android app and core only; a full run takes
  over 10 minutes). There is no GPU in it: what the GPU paths look like and how fast they are is
  checked on a phone, in Settings → Debug.
