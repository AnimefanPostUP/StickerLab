"""Builds the annotated overview sheets in docs/guide/img from the screenshots in docs/guide/screens.

    python docs/guide/tools/make_sheets.py          (from the repository root, needs Pillow)

Coordinates in the specs are PHONE pixels of a 1116 x 2480 screenshot (status bar included), so
new screenshots taken on the same phone can replace the old ones and the arrows still land.
The files in docs/guide/screens are those screenshots with the status bar (112 px) and the
navigation bar cut off, scaled to 725 px wide.
"""
import math
import os
import textwrap

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCREENS = os.path.join(ROOT, "screens")
OUT = os.path.join(ROOT, "img")

K = 2                      # supersampling
PHONE_W, TOP = 1116, 112   # phone screenshot width, status bar height
SHOT_W = 725               # width of the stored screens

BG = (18, 20, 26)
CARD = (31, 34, 43)
TEXT = (232, 234, 240)
MUTED = (160, 166, 180)
C = {
    "blue": (138, 180, 248), "purple": (197, 138, 249), "green": (129, 201, 149), "orange": (252, 173, 112),
    "pink": (255, 139, 203), "yellow": (253, 214, 99), "teal": (120, 217, 236), "red": (242, 139, 130),
}
FONT_DIRS = ["C:/Windows/Fonts", "/usr/share/fonts/truetype/dejavu", "/Library/Fonts", ""]


def font(size, bold=False):
    names = (["seguisb.ttf", "segoeuib.ttf", "DejaVuSans-Bold.ttf"] if bold else ["segoeui.ttf", "DejaVuSans.ttf"]) + ["arial.ttf"]
    for name in names:
        for d in FONT_DIRS:
            try:
                return ImageFont.truetype(os.path.join(d, name) if d else name, size * K)
            except OSError:
                pass
    return ImageFont.load_default()


def screen(name):
    return Image.open(os.path.join(SCREENS, name + ".jpg")).convert("RGB")


def phone_to_shot(x, y):
    s = SHOT_W / PHONE_W
    return x * s, (y - TOP) * s


def wrap(body, w):
    out = []
    for para in body.split("\n") if body else []:
        out += textwrap.wrap(para, max(10, int(w / 9.0))) or [""]
    return out


def label_height(w, body):
    return 60 + len(wrap(body, w - 30)) * 24


class Sheet:
    def __init__(self, w, h, title, subtitle):
        self.w, self.h = w, h
        self.im = Image.new("RGB", (w * K, h * K), BG)
        self.d = ImageDraw.Draw(self.im)
        self.d.text((40 * K, 24 * K), title, font=font(40, True), fill=TEXT)
        if subtitle:
            self.d.text((42 * K, 80 * K), subtitle, font=font(21), fill=MUTED)
        self.bases = {}

    # ---- pictures -------------------------------------------------------------------------------
    def _paste(self, img, x, y, w, border, radius=18, width=3):
        h = round(img.height * w / img.width)
        img = img.resize((w * K, h * K), Image.LANCZOS)
        sh = Image.new("L", (w * K + 60 * K, h * K + 60 * K), 0)
        ImageDraw.Draw(sh).rounded_rectangle((30 * K, 36 * K, 30 * K + w * K, 36 * K + h * K), radius * K, fill=150)
        sh = sh.filter(ImageFilter.GaussianBlur(14 * K))
        self.im.paste((0, 0, 0), (x * K - 30 * K, y * K - 30 * K), sh)
        mask = Image.new("L", img.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius * K, fill=255)
        self.im.paste(img, (x * K, y * K), mask)
        self.d.rounded_rectangle((x * K, y * K, (x + w) * K, (y + h) * K), radius * K, outline=border, width=width * K)
        return h

    def base(self, key, name, x, y, w, crop=None):
        """A screenshot the labels point into. crop: phone-pixel box to show only part of it."""
        img = screen(name)
        ox = oy = 0
        if crop:
            (x0, y0), (x1, y1) = phone_to_shot(*crop[:2]), phone_to_shot(*crop[2:])
            img = img.crop((round(x0), round(y0), round(x1), round(y1)))
            ox, oy = round(x0), round(y0)
        self.bases[key] = (x, y, w / img.width, ox, oy)
        return self._paste(img, x, y, w, (70, 76, 92), 26, 2)

    def pt(self, key, px, py):
        """Phone pixel on a base -> sheet pixel."""
        x, y, scale, ox, oy = self.bases[key]
        sx, sy = phone_to_shot(px, py)
        return x + (sx - ox) * scale, y + (sy - oy) * scale

    def inset(self, name, crop, x, y, w, color, caption=None, src=None, key="main", side="left"):
        """A cut-out of another screenshot (a dropdown, a sheet), with an arrow from the button that opens it."""
        (x0, y0), (x1, y1) = phone_to_shot(*crop[:2]), phone_to_shot(*crop[2:])
        img = screen(name).crop((round(x0), round(y0), round(x1), round(y1)))
        h = self._paste(img, x, y, w, color)
        if caption:
            self.d.rounded_rectangle((x * K, (y - 42) * K, (x + w) * K, (y - 6) * K), 10 * K, fill=CARD)
            self.d.text(((x + 12) * K, (y - 39) * K), caption, font=font(19, True), fill=color)
        if src:
            sx, sy = self.pt(key, *src)
            if side == "left":
                tx, ty = x, min(max(sy, y + 24), y + h - 24)
            elif side == "right":
                tx, ty = x + w, min(max(sy, y + 24), y + h - 24)
            elif side == "top":
                tx, ty = min(max(sx, x + 30), x + w - 30), y - 42
            else:
                tx, ty = min(max(sx, x + 30), x + w - 30), y + h
            self.arrow((sx, sy), (tx, ty), color, dashed=True)
            self.ring(sx, sy, color, filled=True)
        return h

    # ---- lines and labels -----------------------------------------------------------------------
    def ring(self, x, y, color, filled=False, r=12):
        self.d.ellipse(((x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K), outline=color, width=4 * K)
        if filled:
            self.d.ellipse(((x - 4) * K, (y - 4) * K, (x + 4) * K, (y + 4) * K), fill=color)

    def arrow(self, a, b, color, dashed=False, head=True, width=4):
        (ax, ay), (bx, by) = a, b
        if dashed:
            n = max(1, int(math.hypot(bx - ax, by - ay) / 14))
            for i in range(0, n, 2):
                t0, t1 = i / n, min(1, (i + 1) / n)
                self.d.line(((ax + (bx - ax) * t0) * K, (ay + (by - ay) * t0) * K,
                             (ax + (bx - ax) * t1) * K, (ay + (by - ay) * t1) * K), fill=color, width=width * K)
        else:
            self.d.line((ax * K, ay * K, bx * K, by * K), fill=color, width=width * K)
        if head:
            ang = math.atan2(by - ay, bx - ax)
            s = 16
            p = [(bx, by), (bx - s * math.cos(ang - 0.45), by - s * math.sin(ang - 0.45)),
                 (bx - s * math.cos(ang + 0.45), by - s * math.sin(ang + 0.45))]
            self.d.polygon([(px * K, py * K) for px, py in p], fill=color)

    def box(self, x, y, w, title, body, color):
        h = label_height(w, body)
        d = self.d
        d.rounded_rectangle((x * K, y * K, (x + w) * K, (y + h) * K), 12 * K, fill=CARD)
        d.rounded_rectangle((x * K, y * K, (x + 7) * K, (y + h) * K), 4 * K, fill=color)
        d.text(((x + 20) * K, (y + 11) * K), title, font=font(22, True), fill=color)
        for i, ln in enumerate(wrap(body, w - 30)):
            d.text(((x + 20) * K, (y + 45 + i * 24) * K), ln, font=font(17), fill=TEXT)
        return h

    def labels(self, items, x, w, via, top=140, bottom=None, gap=14, key="main"):
        """Callouts in one column, each as level with its target as the others allow.
        items: (title, body, color, at) with at = a phone point, a list of them, or None."""
        bottom = bottom or self.h - 30
        placed = []
        for title, body, color, at in items:
            pts = [] if at is None else ([at] if isinstance(at[0], (int, float)) else list(at))
            spts = [self.pt(key, *p) for p in pts]
            ty = min(p[1] for p in spts) if spts else top
            placed.append([ty - 26, label_height(w, body), title, body, color, spts])
        placed.sort(key=lambda p: p[0])
        y = top
        for p in placed:                                  # push down past the previous one
            p[0] = max(p[0], y)
            y = p[0] + p[1] + gap
        over = y - gap - bottom
        if over > 0:                                      # too low: pull back up, keep them apart
            y = bottom
            for p in reversed(placed):
                p[0] = min(p[0], y - p[1])
                y = p[0] - gap
        for ly, h, title, body, color, spts in placed:
            self.box(x, ly, w, title, body, color)
            if not spts:
                continue
            if via is None:                               # straight up / down from the box
                for tx, ty in spts:
                    bx = min(max(tx, x + 30), x + w - 30)
                    self.arrow((bx, ly if ty < ly else ly + h), (tx, ty), color)
                    self.ring(tx, ty, color)
                continue
            right = spts[0][0] > x + w
            sx = x + w if right else x
            sy = ly + 26
            self.d.line((sx * K, sy * K, via * K, sy * K), fill=color, width=4 * K)
            for tx, ty in spts:
                self.arrow((via, sy), (tx, ty), color)
                self.ring(tx, ty, color)

    def note(self, x, y, w, title, body, color=MUTED):
        return self.box(x, y, w, title, body, color)

    def save(self, name):
        im = self.im.resize((self.w, self.h), Image.LANCZOS)
        # 256 colors: looks the same on these dark UI shots, about a third of the size
        im = im.quantize(256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG)
        im.save(os.path.join(OUT, name), optimize=True)
        print("wrote", name)


# =================================================================================================
def home():
    s = Sheet(2150, 1660, "Home screen", "Projects, folders, import and backup")
    s.base("main", "home", 700, 140, 580)
    s.labels([
        ("Top bar", "Import / export · Settings · Help (FAQ)", C["teal"], [(801, 180), (923, 180), (1045, 180)]),
        ("From StickerCreator", "Shows the stickers saved by StickerCreator (asks for photo access once)", C["pink"], (300, 448)),
        ("Import a picture", "Gallery = any picture · Files = keeps PNG / WebP transparency. Every import becomes a new project", C["green"], [(280, 703), (800, 703)]),
        ("Fold the panel", "Tap or drag the handle up for more room", C["blue"], (558, 816)),
        ("Folders / All", "Show folders, or every project in one grid", C["purple"], (268, 940)),
        ("Sort · select · folder · columns", "Sort order · select several projects · new folder · 2 / 3 / 4 columns (each tap = next)", C["yellow"], (923, 940)),
        ("Folder", "Tap to open. Hold a project and drag it onto a folder to move it", C["orange"], (160, 1160)),
        ("Project", "Tap = open in the editor · hold = project menu (right)", C["red"], (425, 1160)),
    ], 40, 560, 670)
    s.inset("home-import-export", (460, 250, 985, 650), 1360, 170, 340, C["teal"], "Import / export (tap)", src=(801, 180), side="bottom")
    s.inset("home-sort", (620, 1010, 1110, 1480), 1760, 700, 340, C["yellow"], "Sort (tap)", src=(680, 940))
    s.inset("home-project-menu", (572, 526, 966, 1546), 1360, 820, 300, C["red"], "Project (hold)", src=(425, 1160))
    s.note(1720, 1120, 400, "Tip: the purple hat", "A small purple mark on a button means holding it does something extra (a menu, more options). Settings › Hold hints changes or hides it.", C["purple"])
    s.save("overview-home.png")


def editor():
    s = Sheet(2300, 1640, "Editor: the main screen", "Preview on top, tool panels below")
    s.base("main", "editor", 760, 140, 620)
    s.labels([
        ("Back · Undo · Redo", "Back to the home screen (the project saves itself)", C["blue"], (71, 180)),
        ("Snapshot · Export · Settings", "Save this frame as a picture · save GIF / WebP / video · settings", C["green"], [(801, 180), (923, 180), (1045, 180)]),
        ("Transform tools", "Free · Move · Rotate · Scale on the preview. Tap the lit one again to stop", C["orange"], (215, 324)),
        ("Solo · Lock view", "Show the selection alone · unlock zoom and pan", C["teal"], [(627, 323), (734, 323)]),
        ("Preview", "Plays the loop exactly as it will be exported", C["pink"], (558, 900)),
        ("Play / pause · scrub", "Drag the bar to any frame; the counter shows frame / frames", C["yellow"], [(61, 1371), (500, 1371)]),
        ("Main tabs", "Layers · Element · Motion · Bones (only with bones) · FX · Resources · Output", C["purple"], (393, 1476)),
        ("Layers views", "Hierarchy · Depth · Timeline · Debug", C["blue"], (430, 1597)),
        ("New element", "Add stickers, text, shapes, particles, folders, empties, FX bundles…", C["green"], (170, 1703)),
        ("Camera", "The view of the export: give it motion and FX. View = preview through it", C["teal"], (200, 1830)),
        ("Element rows", "Drag handle · fold children · rename · hide · up / down · menu (…)", C["orange"], (66, 1960)),
    ], 40, 560, 720)
    # rightmost button -> top inset, so the arrows fan out without crossing
    s.inset("editor-background", (0, 1500, 1116, 2370), 1470, 190, 330, C["yellow"], "Checker (tap): preview background", src=(1055, 323))
    s.inset("editor-perf-menu", (501, 368, 994, 897), 1470, 530, 330, C["red"], "Bolt (hold): preview speed", src=(948, 323))
    s.inset("editor-eye-menu", (369, 375, 888, 1520), 1470, 940, 300, C["purple"], "Eye (hold): helper drawings", src=(841, 323))
    s.note(1850, 190, 410, "Tap or hold", "Tap the eye = helpers on / off. Tap the bolt = performance mode (heavy effects skipped in the preview only). Hold either for the menus on the left.", C["blue"])
    s.note(1850, 470, 410, "Tip: the purple hat", "A small purple mark on a button means holding it does more. In a list only the first one has it.", C["purple"])
    s.save("overview-editor.png")


def layers():
    s = Sheet(2300, 1500, "Layers: building the scene", "Add elements, nest them, set their depth and edit timing curves")
    s.base("main", "editor", 40, 140, 560, crop=(0, 1420, 1116, 2378))
    s.labels([
        ("Add", "+ New: stickers, text, shapes, particles, background, folder, empty, FX bundle, fake motion / time", C["green"], (170, 1703)),
        ("Nesting", "An element inside another moves, turns, scales and fades with it. Folders only organise; Empties are invisible handles", C["blue"], (120, 1960)),
        ("Reorder", "Drag the handle, or use the arrows. Drop onto an element to put it inside", C["yellow"], (882, 2091)),
    ], 660, 500, 630, top=140, bottom=680)
    s.inset("layers-new-menu", (30, 150, 618, 1620), 40, 740, 300, C["green"], "+ New (tap)", src=(170, 1703), side="top")
    s.inset("layers-row-menu", (429, 1020, 1074, 1884), 400, 800, 380, C["pink"], "Row menu (tap …)", src=(1038, 1960), side="top")
    s.base("depth", "layers-depth", 1230, 140, 520, crop=(0, 1500, 1116, 2378))
    s.labels([("Depth", "Each element is a line: left = near, right = far. Drag it. Turn on depth for a fake-perspective camera", C["purple"], (273, 2169))],
             1790, 470, 1770, top=140, key="depth")
    s.base("tl", "layers-timeline", 1230, 760, 520, crop=(0, 1500, 1116, 2378))
    s.labels([("Timeline", "Fold an element out for its curves over the loop: motion speed, animated effects, value curves. Tap a curve to edit it", C["teal"], (171, 1914))],
             1790, 470, 1770, top=760, key="tl")
    s.save("overview-layers.png")


def element_motion():
    s = Sheet(2300, 1560, "Element, Motion & Bones", "Place things, then make them move")
    s.base("el", "element", 40, 140, 460, crop=(0, 1420, 1116, 2378))
    s.labels([("Transform", "Position, scale, rotation of the selected element. Tap underlined values for the popup below", C["blue"], (524, 1850))],
             40, 460, None, top=650, key="el")
    s.inset("value-popup", (0, 1500, 1116, 2370), 40, 860, 460, C["yellow"], "Value popup: copy · curve · input · range · link")
    s.base("mo", "motion", 580, 140, 520, crop=(0, 1420, 1116, 2378))
    s.labels([("Motion stack", "Motions combine from the top down (+ Additive / Overwrite). Each repeats a whole number of times per loop, so the GIF always loops", C["green"], (408, 1995))],
             580, 420, None, top=700, key="mo")
    s.inset("motion-add", (0, 1215, 1116, 2370), 580, 1000, 520, C["green"], "+ Add motion (tap)", src=(852, 1659), key="mo", side="right")
    s.base("bo", "bones", 1180, 140, 520, crop=(0, 1420, 1116, 2378))
    s.labels([("Bones", "Floppy parts that react to motion: floppiness, stiffness, springiness, smooth skin, bone list", C["orange"], (672, 1980))],
             1180, 520, None, top=700, key="bo")
    s.inset("bone-screen", (0, 112, 1116, 2370), 1780, 140, 480, C["orange"], "Edit bones (tap)", src=(837, 1659), key="bo")
    s.note(1180, 1000, 520, "Bone screen", "Top: the element with a test motion and live physics. Bottom: edit it. Side rail: Bones (+ / − joints), Wire, Brush, Tune, Weight. tick when done.", C["orange"])
    s.save("overview-element-motion.png")


def fx():
    s = Sheet(2460, 1450, "FX: the effect stack", "Effects stack like layers, the top one is applied last")
    s.base("main", "fx", 640, 140, 760, crop=(0, 1420, 1116, 2378))
    s.labels([
        ("Editing", "The element this stack belongs to; pick another in the small hierarchy", C["blue"], (500, 1580)),
        ("Copy · paste · node system", "Copy all effects · paste as new · add a Node effect and open its editor", C["teal"], (604, 1659)),
        ("Effect card", "Number = order. Tap the name to fold, hold to fold all. Drag the handle to reorder", C["purple"], (446, 1762)),
        ("Up / down · on / off", "Move it in the stack · switch it off without deleting", C["green"], (822, 1762)),
        ("Setting groups", "Look · Mix · Color · Motion · Place: pick a group to see its settings", C["yellow"], (680, 1860)),
        ("Node effect", "Edit nodes opens the node editor (next sheet)", C["orange"], (440, 2350)),
    ], 40, 540, 610, top=140, bottom=1000)
    s.inset("fx-blend", (382, 608, 1116, 1724), 820, 880, 330, C["pink"], "Blend chip: tap = next, hold = all", src=(657, 1762), side="top")
    s.inset("fx-add", (0, 1209, 1116, 2375), 1480, 180, 540, C["green"], "+ Effect (tap): pick from the grid, search, filter", src=(895, 1659))
    s.inset("fx-menu", (0, 1480, 1116, 2370), 1480, 840, 540, C["teal"], "Effect menu (tap …): copy · duplicate · pack · delete · link", src=(900, 1762))
    s.save("overview-fx.png")


def nodes():
    s = Sheet(2060, 1200, "Node editor", "Build your own effect by wiring nodes together (details: docs/node-system.md)")
    s.base("main", "nodes", 560, 140, 820, crop=(0, 1150, 1116, 2370))
    s.labels([
        ("Toolbar", "Preview · + add node · copy · paste · delete · node actions (…) · close", C["blue"], (530, 1206)),
        ("Modes", "Select several · connect mode (wire actions)", C["purple"], [(66, 1330), (166, 1330)]),
        ("Nodes", "Each node has inputs (left dots) and outputs (right dots). Drag a node by its title bar", C["yellow"], (200, 1480)),
        ("Wires", "Drag from an output to an input to connect. Tap a wire to select it; + then puts a node into it", C["green"], (300, 1780)),
        ("Output", "What arrives here is the effect's result", C["orange"], (1030, 1808)),
    ], 40, 480, 530, top=140)
    s.inset("nodes-add", (0, 950, 1116, 2370), 1460, 180, 560, C["green"], "+ Add node (tap): grouped by kind", src=(624, 1206))
    s.save("overview-nodes.png")


def resources_output():
    s = Sheet(2160, 1480, "Resources & Output", "Reuse what you made, then export it")
    for i, (name, title, body, col) in enumerate([
        ("resources-media", "Media", "Pictures used in the project. Import more; each shows which sticker uses it", C["blue"]),
        ("anchors", "Anchors", "Named points on an element or in the frame, used as pivots for motion and effects", C["purple"]),
        ("inputs", "Inputs", "Input fields and variables that drive values in several places at once", C["teal"]),
        ("prefabs", "Prefabs", "FX bundles, scenes, groups and particles, with thumbnails of your own sticker. Save your own", C["green"]),
    ]):
        x = 40 + i * 525
        s.base(name, name, x, 140, 500, crop=(0, 1500, 1116, 2378))
        s.box(x, 560, 500, title, body, col)
    s.base("out", "output", 40, 820, 500, crop=(0, 1500, 1116, 2378))
    s.box(40, 1240, 500, "Output tab", "Export size, editor preview size, frames, frame rate (the lock unlocks up to 120 fps), length, transparency, colors, dither", C["orange"])
    s.base("bar", "editor", 620, 820, 500, crop=(0, 112, 1116, 250))
    s.inset("editor-export", (150, 876, 966, 1605), 1200, 860, 560, C["green"], "Save (tap): GIF, WebP or video", src=(923, 180), key="bar")
    s.box(620, 1000, 500, "Export", "Pick GIF, WebP or MP4, then Save (to the gallery) or Share. Size, frames and colours come from the Output tab.", C["green"])
    s.save("overview-resources-output.png")


def hat():
    """Close-up of the preview buttons and their purple "hold" marks."""
    s = Sheet(900, 300, "", "")
    s.base("main", "editor", 40, 30, 820, crop=(580, 255, 1116, 395))
    s.arrow((345, 262), (640, 200), C["purple"])
    s.d.text((40 * K, 252 * K), "purple mark = hold for more", font=font(22, True), fill=C["purple"])
    s.save("purple-hat.png")


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    for f in (hat, home, editor, layers, element_motion, fx, nodes, resources_output):
        f()
