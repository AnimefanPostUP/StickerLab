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
- Names we use, in the UI, in code and when talking about the app (`ui/editor/` unless said):
  - **{name}Editor** opens a screen of its own: `BoneEditor`, `TextureEditor` (`ui/art/`), `NodeEditor`. What opens one is an
    `EditorButton` (`ui/common/`): sharp corners, double outline.
  - **{name}Menu** is a part inside the EditorScreen's bottom panel: `BoneMenu`, `ElementMenu`, `ShapeMenu`, `TextureMenu`,
    `MotionMenu`, `EffectMenu`, `HierarchyMenu`, `GlobalMenu`, `MediaMenu`…
  - **{name}PropertyPanel** (`PropertyPanel.kt`) is the HoverPanel of what was tapped: `VarPropertyPanel` (a value),
    `EffectPropertyPanel`, `MotionPropertyPanel`… **{name}PropertyPopup** (`PropertyPopup.kt`: `EffectPropertyPopup`, `NodePropertyPopup`) is its small floating variant; a tap on … opens it, holding … the panel. A popup's button with two frames and an arrow (`AppIcons.EnlargePanel`) leads on to the panel.
  - The same for **every setting** of an element (`Modifier.propTap`): a tap opens the small menu (`ValuePopup` for numbers, `PropPopup` for the rest), holding it the large
    `VarPropertyPanel`. Only what a tap has another job for (switches, pickers, swatches) keeps that; held it opens the panel too.
  - **MainNavbar** is the bar with Layers, Element, Bones, Motion, Effects, Library, Output; a **SubNavbar** (`ui/common/Segmented.kt`)
    is the one inside a tab (Transform…, the particles' parts, Hierarchy / Depth…).
  - **{name}Header** is the top bar of a screen, window or element, with "xxx Top Bar" in a comment there: EditorHeader, HomeHeader,
    `ElementHeader`, NodeEditorHeader, `TextureEditorHeader`.
  - **ViewButtons** float over a view: `TransformViewButtons` (preview, left), `previewViewButtons` (preview, right),
    `NodeViewButton` (node canvas), `BoneViewButtons`.
  - The **ElementNavbar** is the Element tab's SubNavbar: Transform, Order, Blending, the element's own parts, Anchor; tabs with nothing to set are left out; an effect's **Render anchor** (`RenderStep`) says at which step it draws: own picture, children, together. **Writes depth** (`Effect.writesDepth`): off, the depth picture shows the element without that effect.
  - Of a node's values, **Input** = also a setting of the effect; **Pin** (before: Global value; in code `GlobalField`) = listed in Library › Globals.
    A **Global** (before: variable; in code `GlobalVariable`) = a value of its own that pins can follow.
  - Element kinds: **Image** (before: Sticker), **Shape** (parametric), **Texture** (a drawing of its own). Projects still store the old
    names (`@SerialName`): never change those.
  - **Mask** (before: Shape only; in code `Effect.clip`, `EffectMask`) is the switch every effect has; on, the EffectCard has a **Mask tab** with what it is cut to
    (as boxes: `MaskFromTiles`, `MaskCutBoxes`) and on top its `MaskBar` (Copy, Paste, Presets: `MaskSetup`; Show: the preview shows the mask alone, `AnimDoc.maskView`). At first that is the element's shape. Its settings are kept under keys starting with "@mask". The Mask **effect** (`Masks`) has the same tab, and on it also what it cuts (`MaskCutsTiles`: All before, Before, After, All after). The sources of both are the same (`EffectMask.toMasks`).
  - **EffectCard** is an effect in the list of the EffectMenu; the **MiniHierarchy** is the narrow one beside the bottom panel;
    **Focus** shows only the selected element (the button beside the camera in the hierarchies).
  - In code: `Effect` / `EffectType` / `EffectSpec` (before: VisualMod / ModType / ModSpec), `BoneSystem`, `BoneMode`… (before: Rig…).
  - Nodes: **Effects**, **Motions** (before: … stack), **Grab write** / **Grab read** (Grab pass / texture), **Wire joint** (Joint).
  - **Stretch & speed** (node; effects under *Moved & stretched*): what bones and grid do to each place. **Source** / **Setting value** (nodes): another effect, layer, shape or setting,
    picked with the Mask's selector (`NodeSource.kt`), on the node or as an Input of the effect.
  - **Bone Editor** layout: upright the tools (`BoneToolBar`) are on top, in the split view between its halves; lying they are at the left. The mode's settings and sliders (`BoneRail`) are always at the right.
- A **HoverPanel** is a panel that slides in over the bottom of the screen
  (`ui/common/HoverPanel.kt`). The ones to pick effects, motions, particles and shapes from
  (`addEffectOpen` / `addMotionOpen` in `EditorScreen.kt`, `ParticleAddPanel`, `PrefabAddPanel`, `ParticleShapePanel`,
  `ShapeBrowserPanel`) are called a **Selector HoverPanel**.
- **Boxes** (`ui/common/BubbleSlider.kt`, in code "bubble"): sliders slid up and down. They stand on a grid (`PackedColumn.kt`): what is only
  tapped or slid sideways goes to the right of them (`Modifier.side`, `Modifier.slim`), so a finger at the right edge always scrolls.
  Their colors are fixed by what they change (`BoxKind`): cyan = size, place, form; pink = color, light, texture; amber = time; gray = amounts;
  their pictures are white with one light tone of it. A box has no ground and no outline, only its light (`drawFill`). A height counted from the top gets
  `ParamSpec.down()`, so that sliding up moves it up. A switch beside them is a small tile (`SquareToggle`, `SideToggle`), never a row of its own.
- A **direction** (an angle that points somewhere: `ParamSpec.isDirection`) is always set with the **DirectionDial** (`ui/common/DirectionDial.kt`): an arrow dragged
  to where it should point, never a slider. Choices that can be on have a **toggle mark** (`Modifier.toggleMark`): a half capsule at their top, green when on.
- Force fields are elements of the hierarchy; what particles and bones take is their **Fields from** (`Element.fieldsFrom`, `SceneFields`): the whole scene, or those inside one element.
