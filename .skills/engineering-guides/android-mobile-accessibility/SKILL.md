---
name: android-mobile-accessibility
description: Official Android and Jetpack Compose accessibility engineering standards — TalkBack semantics, touch target minimums, focus traversal, contrast, font scaling, and reduced motion. Use when auditing or modifying any UI component or gesture.
metadata:
  source: Official Android Developers Accessibility Documentation
  references:
    - https://developer.android.com/develop/ui/compose/accessibility
    - https://developer.android.com/guide/topics/ui/accessibility/principles
    - kb://android/develop/ui/compose/accessibility/semantics
    - kb://android/develop/ui/compose/accessibility/merging-clearing
    - kb://android/develop/ui/compose/accessibility/traversal
---

# Android Mobile Accessibility Engineering Guide

## 1. Touch Targets & Input Ergonomics
- **Minimum 48dp × 48dp Touch Target**: Every interactive button, icon, chip, toggle, and floating overlay handle MUST maintain at least `48.dp × 48.dp` interactive bounds (even if the visual icon is `20.dp–24.dp`). Use `Modifier.minimumInteractiveComponentSize()` or explicit `sizeIn(minWidth = 48.dp, minHeight = 48.dp)`.
- **Adjacent Target Separation**: Provide visual/layout breathing room between destructive actions (Delete) and frequent actions (Copy/Pin) to prevent mis-taps, especially in compact floating overlays.

## 2. Semantics Tree & TalkBack Clarity
- **Meaningful `contentDescription`**:
  - Every interactive `Icon` / `IconButton` / `Image` MUST have a localized, action-oriented `contentDescription` (e.g., `"Pin clip"`, `"Close Quick Bubble"`).
  - Purely decorative graphics and icons already paired with adjacent text inside a clickable container MUST use `contentDescription = null` to prevent redundant TalkBack announcements.
- **Merge Multi-Element Cards**: On composite rows/cards (title + snippet preview + timestamp + badges), use `Modifier.semantics(mergeDescendants = true) {}` on the primary clickable row so TalkBack reads the item as one coherent announcement rather than forcing 5 separate swipes per list item.
- **Expose State & Roles**: Provide `Role.Button`, `Role.Tab`, `Role.Switch`, `selected`, `stateDescription` (e.g., `"Pinned"`, `"Masked sensitive clip"`), and `customActions` for swipe-only gestures so non-gesture TalkBack users can trigger every swipe action (pin, favorite, delete) via the accessibility menu.
- **Custom Traversal Order**: For floating docks or side-rail overlays where visual order differs from composition order, set `isTraversalGroup = true` and `traversalIndex` so TalkBack focus moves predictably.

## 3. Contrast, Scaling & Motion Safety
- **Contrast Minimums**: Maintain >= `4.5:1` contrast for normal body text and >= `3:1` for large text, icons, and interactive outlines in BOTH light and dark themes (including dynamic wallpaper palettes and translucent overlays).
- **Large Font Resilience**: Never hardcode fixed heights (`Modifier.height(48.dp)`) on containers holding multi-line or scaled text; use `defaultMinSize(minHeight = ...)` + `maxLines` + `TextOverflow.Ellipsis` where truncation is intentional.
- **Reduced Motion & Sensitive Content**:
  - Respect system animator duration scale and in-app reduced-motion setting.
  - Never expose masked/sensitive clip values in TalkBack announcements while locked or masked — announce `"Sensitive clip hidden"` until explicitly revealed or authenticated.

## 4. Automated Semantics Verification
- Assign unique `snake_case` `Modifier.testTag(...)` on primary interactive elements without polluting TalkBack speech.
- Verify interactive nodes in Compose UI tests using `onNodeWithContentDescription`, `assertHasClickAction`, and `assertIsDisplayed`.
