"""Writes the guide as GitHub wiki pages (the wiki is a git repository of its own).

    python docs/guide/tools/make_wiki.py <folder of the wiki's clone>

.github/workflows/wiki.yml runs it after every change of the guide on main. Pages listed in PAGES are
overwritten, so edit the guide and not the wiki; other pages of the wiki are left alone. A link or picture
that leads nowhere stops it.
"""
import os
import re
import shutil
import sys

GUIDE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.dirname(os.path.dirname(GUIDE))
BLOB = "https://github.com/AnimefanPostUP/StickerLab/blob/main/"
TREE = "https://github.com/AnimefanPostUP/StickerLab/tree/main/"

# file, seen from docs/guide -> name of the wiki page
PAGES = {
    "README.md": "Home",
    "01-getting-started.md": "Getting-Started",
    "02-editor-tour.md": "Editor-Tour",
    "03-scene-and-layers.md": "Scene-and-Layers",
    "04-placing-and-motion.md": "Placing-and-Motion",
    "05-effects-and-nodes.md": "Effects-and-Nodes",
    "06-reuse.md": "Reuse",
    "07-export.md": "Export",
    "08-feature-list.md": "Feature-List",
    "09-effect-list.md": "Effect-List",
    "10-node-list.md": "Node-List",
    "../render-pipeline.md": "Render-Pipeline",
    "../render/frame.md": "Render-Frame",
    "../render/effects.md": "Render-Effects",
    "../render/gpu.md": "Render-GPU",
    "../render/caches.md": "Render-Caches",
    "../render/preview-export.md": "Render-Preview-and-Export",
    "../render/optimizations.md": "Render-Optimizations",
    "tools/wiki-sidebar.md": "_Sidebar",
}
PICTURES = ("img", "screens")


def convert(text, folder):
    """The links of a page in [folder], as the wiki needs them."""

    def link(m):
        target, _, heading = m[1].partition("#")
        if m[1].startswith(("http", "#")) or target in PAGES.values():
            return m[0]
        path = os.path.normpath(os.path.join(folder, target))
        key = os.path.relpath(path, GUIDE).replace(os.sep, "/")
        if key in PAGES:
            return "](" + PAGES[key] + ("#" + heading if heading else "") + ")"
        if key.startswith(tuple(p + "/" for p in PICTURES)):
            return "](" + key + ")"
        if not os.path.exists(path):
            return m[0]  # check() tells
        return "](" + (TREE if os.path.isdir(path) else BLOB) + os.path.relpath(path, ROOT).replace(os.sep, "/") + ")"

    return re.sub(r"\]\(([^)\s]+)\)", link, text)


def headings(text):
    return {re.sub(r"[^\w\- ]", "", h.lower()).strip().replace(" ", "-") for h in re.findall(r"^#+ (.*)", text, re.M)}


def check(pages, wiki):
    broken = []
    for name, text in pages.items():
        for m in re.finditer(r'\]\(([^)\s]+)\)|src="([^"]+)"', text):
            url = m[1] or m[2]
            if url.startswith("http"):
                continue
            target, _, heading = url.partition("#")
            page = target or name
            if page in pages:
                ok = not heading or heading in headings(pages[page])
            else:
                ok = os.path.exists(os.path.join(wiki, target)) or os.path.exists(os.path.join(wiki, target + ".md"))
            if not ok:
                broken.append(f"{name}: {url}")
    return broken


def main():
    if len(sys.argv) != 2 or not os.path.isdir(sys.argv[1]):
        sys.exit(__doc__)
    wiki = sys.argv[1]
    for p in PICTURES:
        shutil.copytree(os.path.join(GUIDE, p), os.path.join(wiki, p), dirs_exist_ok=True)
    pages = {}
    for file, name in PAGES.items():
        path = os.path.normpath(os.path.join(GUIDE, file))
        with open(path, encoding="utf-8") as f:
            pages[name] = convert(f.read(), os.path.dirname(path))
    broken = check(pages, wiki)
    if broken:
        sys.exit("Links that lead nowhere:\n  " + "\n  ".join(broken))
    for name, text in pages.items():
        with open(os.path.join(wiki, name + ".md"), "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
    print(f"{len(pages)} pages written")


if __name__ == "__main__":
    main()
