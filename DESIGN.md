# Design System: OnePlusDesk
**Project ID:** `com.oneplusdesk.app` (Android 12–17 · OnePlus 15 / ColorOS 17)

## 1. Visual Theme & Atmosphere
OnePlusDesk embraces a **precision-crafted, minimalist dark desktop aesthetic** inspired by flagship OnePlus hardware and modern translucent windowing environments. The atmosphere is **focused, technical, and whisper-clean**: deep obsidian backdrops recede effortlessly behind frosted smoked-glass surfaces, while a single signature crimson accent guides the eye strictly to primary actions, active window focus, and live notification counters.

Rather than saturating the workspace with competing colors, visual hierarchy relies on subtle luminance steps between dark graphite panels, razor-thin translucent borders, and high-contrast crisp white typography. The result feels simultaneously native to a OnePlus flagship phone and purposeful across full-HD external monitors.

## 2. Color Palette & Roles

* **OnePlus Crimson Signal (`#EB0028`):** Primary brand accent reserved for primary call-to-action buttons, active Start Menu triggers, focused window indicators, notification count badges, and interactive slider tracks.
* **Crimson Ambient Tint (`#33EB0028`):** Translucent ruby wash (20% opacity) used behind active monitor badges, selected dock tiles, and subtle desktop radial lighting.
* **Obsidian Void (`#0A0A0E`):** Core phone dashboard canvas and deepest background layer, engineered for zero visual glare on AMOLED panels and external monitors.
* **Graphite Slate (`#14151C`):** Primary card container surface across the phone control panel, providing quiet structural separation from the obsidian canvas.
* **Elevated Carbon (`#1C1E27`):** Secondary elevated surface used for window title bars, input chips, quick-action buttons, and unselected filter pills.
* **Smoked Desktop Glass (`#DD12131A`):** High-opacity translucent panel backdrop (87% opacity) for floating desktop windows, the Start Menu drawer, notification center, volume popup, and in-tree context menus.
* **Frosted Glass Highlight (`#CC1C1E28`):** Lighter translucent overlay (80% opacity) for inner notification cards and focused search inputs inside floating desktop panels.
* **Taskbar Obsidian Glass (`#E60D0E14`):** Dense smoked-glass bar (90% opacity) anchoring the 52dp bottom taskbar so icons, active window pills, and the live clock remain effortlessly legible over any wallpaper.
* **Hairline Glass Edge (`#26FFFFFF`):** Ultra-subtle translucent white border (15% opacity) separating cards, taskbar top edge, and divider rules without harsh lines.
* **Focused Frame Rim (`#44FFFFFF`):** Elevated translucent border (27% opacity) outlining active floating windows, Start Menu overlays, and context menus.
* **Pure Frost White (`#F5F6FA`):** Primary foreground text and active iconography for maximum contrast and crisp readability at desktop viewing distances.
* **Muted Titanium Gray (`#A0A5B5`):** Secondary metadata, display resolution specs, timestamps, and inactive helper copy.
* **Connected Emerald (`#22C55E`):** Positive telemetry indicator for active external monitors, charging battery state, granted permissions, and active mouse capture.
* **Advisory Amber (`#F59E0B`):** Non-destructive diagnostic indicator for pending permissions or presentation-only display states.
* **Alert Coral (`#FF5252`):** Critical error state reserved for failed actions or OS-level launch denials.

## 3. Typography Rules
OnePlusDesk pairs clean system sans-serif geometric clarity with restrained weight contrast:
* **Brand Wordmark & Display Headers:** Bold uppercase tracking (`+1.4sp`) for the `ONEPLUS` identity paired with a solid Crimson Signal pill (`DESK`), and tight-tracked semi-bold headlines (`24sp`, `-0.3sp` tracking) for top-level titles.
* **Ambient Monitor Clock:** Ultra-light weight (`84sp`, `-2sp` tracking) on secondary companion monitors so time acts as calm architectural decor rather than visual noise.
* **Section & Window Titles:** Crisp semi-bold (`15sp` on phone cards, `12sp` in 38dp floating window title bars) with single-line ellipsis truncation to prevent wrapping jitter.
* **Body & Telemetry Metadata:** Regular weight (`14sp` body, `12sp` secondary specs, `11sp` dense taskbar tray readouts and shortcut captions) using tabular clarity for percentages, refresh rates, and clock digits.

## 4. Component Stylings
* **Buttons:**
  * *Primary Action:* Generously rounded rectangles (`14dp` corners, `52dp` height on phone) filled in OnePlus Crimson Signal (`#EB0028`) with Pure Frost White semi-bold text. Disabled states drop cleanly to Elevated Carbon (`#1C1E27`) with Muted Titanium text.
  * *Secondary / Utility:* Subtly rounded (`10dp`–`12dp` corners) outlined surfaces with Hairline Glass Edge (`#26FFFFFF`) strokes and crisp crimson iconography.
  * *Window Controls:* Compact square hit targets (`28dp × 28dp`, gently curved `7dp` corners) aligned right inside the `38dp` title bar for Snap Left, Snap Right, Minimize, Maximize/Restore, and Crimson Close.
* **Cards & Floating Windows:**
  * *Phone Dashboard Cards:* Generously rounded containers (`20dp` corners) in Graphite Slate (`#14151C`) with a `1dp` Hairline Glass Edge border (shifting to 55% Crimson Signal when an external monitor is connected).
  * *Floating Desktop Windows:* Crisp desktop frames (`12dp` corners in floating mode, sharp squared-off `0dp` corners when maximized) in Smoked Desktop Glass (`#DD12131A`), framed by Focused Frame Rim (`#44FFFFFF`) and elevated with deep diffused drop shadows (`18dp` elevation).
* **Inputs & Forms:**
  * Subtly rounded (`12dp` corners) dark frosted fields (`#CC1C1E28`) with Hairline Glass Edge inactive strokes transitioning to solid OnePlus Crimson Signal (`#EB0028`) on keyboard focus and matching crimson text cursor.
* **Iconography:**
  * *App & WebApp Tiles:* Prioritize **authentic installed Android app icons** (decoded and byte-cached via `AppIconCache`), followed by **real website favicons** for custom Web Apps and full-color vector brand marks as offline fallback.
  * *Shell & Window Chrome Icons:* Cohesive `24×24` monochrome stroke icons (`1.5px` stroke weight, round caps and joins, `2px` optical padding) in Pure Frost White (`#F5F6FA`) or OnePlus Crimson Signal (`#EB0028`) when active.

## 5. Layout Principles
* **Dual-Surface Harmony:** The phone screen remains an uncluttered vertical scrolling command deck (`20dp` horizontal padding, `16dp` vertical card rhythm) that never hijacks the user's phone, while external monitors operate as edge-to-edge immersive 16:9 workspaces.
* **Taskbar Anchor (`52dp`):** A fixed translucent bottom bar anchors the monitor workspace—Start Menu + pinned shortcuts + active/minimized window pills on the left; live display resolution, volume, network, battery, notification badge, and minute-aligned clock on the right.
* **Edge-Aware Windowing:** Floating windows open in a centered cascade above the `52dp` taskbar, snap cleanly to exact 50% left/right halves or 100% maximized bounds, and keep a compact right-edge vertical dock (`10dp` inset) for instant 1-click access to top desktop tools.
* **Depth Hierarchy (Bottom to Top):** Wallpaper Layer → Desktop Shortcuts → Floating Windows (Z-ordered by focus) → Floating Shell Overlays (Start Menu / Notifications / Volume) → In-Tree Context Menus → GPU-Translated Virtual Cursor (`graphicsLayer`).
