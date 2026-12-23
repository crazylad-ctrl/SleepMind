# SleepMind Design System Specification

Version: 3.0 (Universal Android, iOS, and Mobile Web)
Last Updated: December 23, 2026

## 1. Visual Identity and Design Principles

SleepMind favors restrained editorial typography (inspired by print horology, Aesop, and Dior Atelier) paired with quiet precision instrumentation (inspired by Dieter Rams / Braun, Apple Watch Vitals, and Tufte actograms).

### Explicitly Banned Patterns
- Heavy neon or multi stop decorative gradients.
- Glassmorphism (`backdrop-filter` blur cards) and diffuse drop shadows.
- Left accent stripe cards and decorative emoji used as primary UI icons.
- Decorative dots beside the `SleepMind` wordmark.
- Unnecessary dash clutter in UI labels.
- Fabricated REM, Deep, or Light sleep stages when only phone inactivity exists.

## 2. Color Tokens (`oklch()` Web + Calibrated Android/iOS sRGB)

All foreground and background pairings are verified against WCAG 2.2 Level AA (`>= 4.5:1` normal text, `>= 3:1` non text UI components).

### Recipe A: Alabaster (Default Light Editorial)
| Token | `oklch()` (Web) | Hex (Android/iOS) | Usage | Verified Contrast |
|---|---|---|---|---|
| `ground` | `oklch(96.2% 0.011 82)` | `#F7F3EC` | App canvas | Baseline |
| `paper` | `oklch(98.5% 0.006 82)` | `#FCFBF8` | Elevated card surface | Baseline |
| `sunk` | `oklch(92.8% 0.012 80)` | `#EFE9DF` | Inset tracks and wells | Baseline |
| `ink` | `oklch(21.5% 0.006 60)` | `#1B1917` | Primary headlines and figures | 15.85:1 on ground |
| `ink-secondary` | `oklch(38.0% 0.010 65)` | `#4E4942` | Body copy | 8.61:1 on paper |
| `ink-muted` | `oklch(47.5% 0.010 68)` | `#6B645B` | Micro labels and captions | 5.42:1 on paper |
| `hairline` | `oklch(87.0% 0.012 80)` | `#DDD6CA` | 1px structural dividers | 1px stroke |
| `accent-indigo` | `oklch(40.5% 0.062 248)` | `#2E4A6B` | Workday sleep arcs and focus | 8.79:1 on paper |
| `semantic-sage` | `oklch(43.0% 0.055 152)` | `#3F5E48` | Aligned rhythm and safe caffeine | 6.98:1 on paper |
| `semantic-amber` | `oklch(50.5% 0.115 72)` | `#8F5E17` | Free day arcs and caution | 5.21:1 on paper |
| `semantic-clay` | `oklch(44.5% 0.105 28)` | `#8A3F32` | High debt or late caffeine | 7.15:1 on paper |

### Recipe B: Obsidian (Night / Low Glare Dark)
| Token | `oklch()` (Web) | Hex (Android/iOS) | Usage | Verified Contrast |
|---|---|---|---|---|
| `ground` | `oklch(16.8% 0.004 250)` | `#0E0F10` | Night bedside canvas | Baseline |
| `paper` | `oklch(20.2% 0.005 250)` | `#161719` | Card surface | Baseline |
| `ink` | `oklch(92.4% 0.009 80)` | `#EAE6DF` | Primary text | 15.43:1 on ground |
| `ink-secondary` | `oklch(74.8% 0.010 76)` | `#B3ACA2` | Body copy | 7.98:1 on paper |
| `accent-indigo` | `oklch(71.5% 0.070 245)` | `#82A6CC` | Sleep arcs and primary action | 7.07:1 on paper |

### Recipe C: Braun (Tactile Instrument Light)
- Ground `oklch(91.0% 0.007 80)`, Ink `oklch(19.5% 0.002 80)`, Signal Orange `oklch(63.5% 0.178 44)` reserved exclusively for the active indicator and primary trigger.

## 3. Typography System

- **Display / Editorial Serif:** `Newsreader` (Web) / Platform Serif (Compose `FontFamily.Serif`, SwiftUI `.design(.serif)`), weights 300 and 400, `text-wrap: balance`.
- **Body / UI Sans:** `IBM Plex Sans` (Web) / Platform Sans (`sp` on Android, Dynamic Type on iOS), weights 400 and 500, body floor `>= 15px` (`16sp` Android).
- **Data / Monospace:** `IBM Plex Mono` / Platform Mono with mandatory **`font-variant-numeric: tabular-nums`** (Web), `fontFeatureSettings = "tnum"` (Compose), and `.monospacedDigit()` (SwiftUI) on all clocks, durations, and SRI scores.
- **Fluid Scale (Web):** Uses `clamp()` across display hero (`clamp(1.65rem, 5vw, 2.2rem)`), KPI numerals, and micro labels (`0.68rem`, uppercase, `0.09em` tracking).

## 4. Spacing, Radius, Elevation & Layout Rules

- **Spacing Scale:** Strict 4px base grid (`4, 8, 12, 16, 20, 24, 32`).
- **Corner Radius:** Cards `8px` to `12px` (`8.dp` to `12.dp`), pills `999px` (only for compact status/filter chips), buttons `8px`. No oversized `24.dp` puffy cards.
- **Elevation:** Zero drop shadows. Hierarchy is established exclusively through tonal surface shifts (`ground` vs `paper` vs `sunk`) and `1px` (`1.dp`) `hairline` borders.
- **Responsive Breakpoints:**
  - Web container query `@container shell (max-width: 360px)` collapses 2 column KPI grids to single column.
  - Material Design 3 window classes: Compact `<= 600dp` (bottom bar), Medium `600 to 840dp` (nav rail), Expanded `>= 840dp` (max content width `840 to 1040dp`).

## 5. Accessibility & Interaction Guidelines (WCAG 2.2 AA, Apple HIG, MD3)

- **Touch Targets:** Minimum `44x44pt` on iOS, `48x48dp` on Android, and `>= 44x44px` on mobile web (exceeding WCAG 2.5.8 AA `24x24px`).
- **Focus Visibility:** `:focus-visible` renders a `2px` solid high contrast perimeter outline with `2px` offset (WCAG 2.4.11 & 2.4.13).
- **Motion & Reduced Motion:** Subtle transitions (`150ms` to `240ms`, MD3 emphasized curve `cubic-bezier(0.2, 0, 0, 1)`). All animations honor `@media (prefers-reduced-motion: reduce)` (WCAG 2.3.3).
- **Live Announcements:** Status toasts and breathing pacers expose `role="status"` and `aria-live="polite"`.
- **Platform Copy Rules:** User facing iOS copy always says **"Apple Health"** (never "HealthKit") per Apple HIG. Android copy says **"Health Connect"**.
- **Anti Orthosomnia Calm Mode:** Every platform provides a 1 tap **Calm Mode** toggle that hides composite numeric scores and highlights duration, regularity, and subjective restedness.
