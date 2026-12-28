# Notes for agents

- **Ignore the desktop version for now.** Don't build, test, fix or port things for `desktop/`
  unless asked. Work on the Android app (`app/`, `core/`). `desktop/` compiles the same sources,
  so it may fall behind or stop building; that is accepted for now.
- Tests: `./gradlew testDebugUnitTest -x cargoBuild` (Android app and core only; a full run takes
  over 10 minutes). There is no GPU in it: what the GPU paths look like and how fast they are is
  checked on a phone, in Settings → Debug.
- When to test: not for every change or preview build. After broad changes run only the tests of
  what is affected (`--tests '*Name'`); the full run is for shipping an actual new release.
- Lint is off in release-like builds (it was most of a preview rebuild's time). For an actual release
  build with `-PreleaseLint`.
- Names we use: a **HoverPanel** is a panel that slides in over the bottom of the screen
  (`ui/common/HoverPanel.kt`). The ones to pick effects, motions, particles and shapes from
  (`addEffectOpen` / `addMotionOpen` in `EditorScreen.kt`, `ParticleAddPanel`, `ParticleShapePanel`,
  `ShapeBrowserPanel`) are called a **Selector HoverPanel**.
