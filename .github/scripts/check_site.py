#!/usr/bin/env python3
"""Lightweight structural checks for the static Pary landing page."""
from html.parser import HTMLParser
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
PAGE = ROOT / "index.html"
VOID = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr"}

class SiteParser(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.stack = []
        self.ids = set()
        self.anchors = []
        self.errors = []
        self.title_text = ""
        self.in_title = False
        self.has_viewport = False
        self.has_description = False
        self.has_language = False

    def handle_starttag(self, tag, attrs):
        data = dict(attrs)
        if tag == "html" and data.get("lang"):
            self.has_language = True
        if tag == "meta":
            self.has_viewport |= data.get("name") == "viewport"
            self.has_description |= data.get("name") == "description"
        if "id" in data:
            if data["id"] in self.ids:
                self.errors.append(f"duplicate id: {data['id']}")
            self.ids.add(data["id"])
        if tag == "a":
            href = data.get("href", "")
            if href.startswith("#") and len(href) > 1:
                self.anchors.append(href[1:])
            if data.get("target") == "_blank":
                rel = set(data.get("rel", "").lower().split())
                if not {"noopener", "noreferrer"}.issubset(rel):
                    self.errors.append(f"external tab missing noopener noreferrer: {href}")
        if tag == "img" and "alt" not in data:
            self.errors.append("image missing alt text")
        if tag == "title":
            self.in_title = True
        if tag not in VOID:
            self.stack.append(tag)

    def handle_startendtag(self, tag, attrs):
        self.handle_starttag(tag, attrs)
        if tag not in VOID and self.stack and self.stack[-1] == tag:
            self.stack.pop()

    def handle_endtag(self, tag):
        if tag == "title":
            self.in_title = False
        if tag in VOID:
            self.errors.append(f"void element has closing tag: {tag}")
            return
        if not self.stack or self.stack[-1] != tag:
            self.errors.append(f"unexpected closing tag: {tag}")
            if tag in self.stack:
                self.stack = self.stack[:self.stack.index(tag)]
            return
        self.stack.pop()

    def handle_data(self, data):
        if self.in_title:
            self.title_text += data


def css_variables(source, selector):
    match = re.search(re.escape(selector) + r"\s*\{([^}]*)\}", source)
    if not match:
        return {}
    return dict(re.findall(r"(--[\w-]+)\s*:\s*(#[0-9a-fA-F]{3}(?:[0-9a-fA-F]{3})?)", match.group(1)))


def relative_luminance(color):
    if len(color) == 4:
        color = "#" + "".join(channel * 2 for channel in color[1:])
    channels = [int(color[index:index + 2], 16) / 255 for index in (1, 3, 5)]

    def linear(channel):
        return channel / 12.92 if channel <= 0.04045 else ((channel + 0.055) / 1.055) ** 2.4

    red, green, blue = (linear(channel) for channel in channels)
    return 0.2126 * red + 0.7152 * green + 0.0722 * blue


def contrast_ratio(first, second):
    first_luminance = relative_luminance(first)
    second_luminance = relative_luminance(second)
    lighter = max(first_luminance, second_luminance)
    darker = min(first_luminance, second_luminance)
    return (lighter + 0.05) / (darker + 0.05)


def check_theme_contrast(source, errors):
    light = css_variables(source, ":root")
    dark = {**light, **css_variables(source, '[data-theme="dark"]')}

    for theme, variables in (("light", light), ("dark", dark)):
        for token in ("--green", "--accent-text"):
            foreground = variables.get(token)
            if foreground is None:
                errors.append(f"{theme} theme is missing {token}")
                continue
            for surface_name in ("--paper", "--surface"):
                background = variables.get(surface_name)
                if background is None:
                    errors.append(f"{theme} theme is missing {surface_name}")
                elif contrast_ratio(foreground, background) < 4.5:
                    errors.append(
                        f"{theme} {token} contrast on {surface_name} is below WCAG AA"
                    )

    button_color = light.get("--accent-dark")
    if button_color is None:
        errors.append("light theme is missing --accent-dark")
    elif contrast_ratio("#FFFFFF", button_color) < 4.5:
        errors.append("white button text contrast on --accent-dark is below WCAG AA")

    preview_muted = light.get("--preview-muted")
    if preview_muted is None:
        errors.append("site preview is missing --preview-muted")
    else:
        for background in ("#F5F4F0", "#F9F8F4", "#FFFFFF"):
            if contrast_ratio(preview_muted, background) < 4.5:
                errors.append(
                    f"site preview muted text contrast on {background} is below WCAG AA"
                )

    preview_success = light.get("--preview-success")
    if preview_success is None:
        errors.append("site preview is missing --preview-success")
    else:
        for background in ("#EEF4EF", "#FFFFFF"):
            if contrast_ratio(preview_success, background) < 4.5:
                errors.append(
                    f"site preview success text contrast on {background} is below WCAG AA"
                )


def main():
    if not PAGE.exists():
        print("index.html is missing", file=sys.stderr)
        return 1
    source = PAGE.read_text(encoding="utf-8")
    parser = SiteParser()
    parser.feed(source)
    parser.close()
    if parser.stack:
        parser.errors.append("unclosed tags: " + ", ".join(parser.stack))
    if not parser.title_text.strip():
        parser.errors.append("page title is missing")
    if not parser.has_language:
        parser.errors.append("html lang attribute is missing")
    if not parser.has_viewport:
        parser.errors.append("responsive viewport meta is missing")
    if not parser.has_description:
        parser.errors.append("SEO description is missing")
    for anchor in parser.anchors:
        if anchor not in parser.ids:
            parser.errors.append(f"broken in-page anchor: #{anchor}")
    if not (ROOT / "favicon.svg").exists():
        parser.errors.append("favicon.svg is missing")
    if "</html>" not in source[-100:]:
        parser.errors.append("document appears truncated")
    if "prefers-reduced-motion" not in source:
        parser.errors.append("reduced-motion support is missing")
    check_theme_contrast(source, parser.errors)
    escape_start = source.find("document.addEventListener('keydown'")
    if escape_start < 0:
        parser.errors.append("mobile menu Escape handler is missing")
    else:
        escape_end = source.find("});", escape_start)
        escape_handler = source[escape_start:escape_end + 3] if escape_end >= 0 else source[escape_start:]
        required_escape_behavior = (
            "event.key==='Escape'&&menu.classList.contains('open')" in escape_handler
            and "menuButton.setAttribute('aria-expanded','false')" in escape_handler
            and "menuButton.setAttribute('aria-label','Открыть меню')" in escape_handler
            and "menuButton.focus()" in escape_handler
        )
        if not required_escape_behavior:
            parser.errors.append("Escape must close the mobile menu, reset its label, and restore focus")
    if parser.errors:
        print("\n".join("ERROR: " + error for error in parser.errors), file=sys.stderr)
        return 1
    print(f"Site checks passed: {len(parser.ids)} unique IDs, {len(parser.anchors)} in-page links.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
