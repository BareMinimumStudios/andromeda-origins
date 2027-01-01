# Changelog

Notable changes are recorded here using [Keep a Changelog 1.1.0](https://keepachangelog.com/en/1.1.0/). See the [changelog archive](docs/CHANGELOG-ARCHIVE.md) for releases through 1.4.84.

## [Unreleased]

### Changed

- Refresh Andromeda’s listing artwork and Origin screens with its navy-and-gold celestial palette. Use Alagard for prominent headings, Cairopixel for banner subtitles, and the default Minecraft font for in-game controls and descriptions.

- Update the Gradle wrapper to 9.9.4 and the MixinMCP decompilation plugin to 1.7.1.
- Keep Mortal Resolve state private, simplify Dawnquiver’s client player lookup, and refresh gameplay and artwork documentation.

### Removed

- Remove three unused configuration sanitizers and an unused documentation copy of the fallback badge.

## [1.4.95] - 2027-01-01

### Changed

- Restore normal food values for Gorgons, Lichlings and their Champions. Remove the blanket Manticore food penalty. Preferred and diet-exempt foods now keep their usual values across all Origins.

### Fixed

- Apply the off-diet penalty only once. Off-diet food restores 25% of normal hunger, rounded down. Saturation scales with that amount.
- Classify Brewin' and Chewin' kippers as seafood instead of vegetarian food.

## [1.4.94] - 2026-12-31

### Fixed

- Fix a compatibility error with Incapacitated 2.0.1 that could leave Crippled and other downed effects active after Fenrkin Adrenaline or another ability prevented death at bleed-out.
- Keep the configured restrictions on golden apples, enchanted golden apples and golden carrots working independently of the recovery hook.

## [1.4.93] - 2026-12-30

### Fixed

- Clear lingering Crippled and matching infinite Weakness and Regeneration when Fenrkin Adrenaline or another ability prevents death at bleed-out. Login and `/andromedaorigins repair <player>` also clear these effects from players who have already recovered. Players still downed keep their effects.

### Changed

- Share one verified build between preparation and publishing. Manual runs default to preparation and support loader, destination and release channel selection.

## [1.4.92] - 2026-12-29

### Fixed

- Keep Stride and future unlisted Origins out of the primary chooser and server selection. Existing stock switches still work for reviewed Origins.
- Synchronize Figura animation tags on login and primary Origin selection, and skip redundant resource resets on respawn.

### Changed

- Validate the Controls category and default keys for all seven custom bindings during resource checks.

## [1.4.91] - 2026-12-27

### Added

- Recognize additional raw foods, meat, seafood, vegetarian meals and drinks from optional food mods, including Tide, Cultural Delights, Fruits Delight, Sunflower Delight and Brewin’ and Chewin’. Off-diet foods still restore 25% nutrition and saturation.

### Changed

- Update Overgrown Origins to 1.60.1 and Apoli to 1.168.1 on Fabric and NeoForge.

### Fixed

- Support Apoli's new sound lists and volume expressions while retaining the ability volume limit.
- Register custom key bindings at startup so Controls can show them before joining a world and after disconnecting.

## [1.4.90] - 2026-12-17

### Changed

- Update Overgrown Origins to the 1.56.0 release and Overgrown Apoli to 1.150.1 on Fabric and NeoForge. Both Origins files display 1.55.0 in-game.
- Restore Champion Humanity’s earlier Mortal Triumph ability.

## [1.4.89] - 2026-12-10

### Fixed

- Keep long Origin and layer names within the chooser and reader panels. Correct narrow text wrapping, duplicate button labels, and scrollbar bounds. Repair garbled characters in Veilborn’s Reality Shatter tooltip and cooldown label.

## [1.4.88] - 2026-12-06

### Added

- Champion Human gains 10% stature, a restrained healing oath and rare hand enchantments. Stand Again offers five revivals per last-stand recovery window, with progressive glowing fractures, a short crackle, and a brief flicker that intensifies with each revival.

### Changed

- Selkies breathe normally on land and hold up to five minutes of breath underwater. Surfacing refills the reserve. Swim speed and combat abilities are unchanged. Nereid support replenishes a portion of the new breath reserve.

## [1.4.87] - 2026-12-03

### Changed

- Use Opoli's native riding-root condition for Faerie mounted controls and foliage concealment, including horses, boats and minecarts.
- Use Opoli's native petrification shader on Fabric and NeoForge.
- Restored shift-click cobweb crafting for standard and Champion Arachne using Opoli's power-gated recipe.
- Update to Overgrown Origins 1.55.0 and Apoli 1.147.0 on Fabric and NeoForge. Update clients and servers together for the new network versions.
- Adapt primary-layer filtering and custom origin selection to the Origins 1.55 API.
- Disable Lavatura in the primary origin layer, including when stock Origins are enabled, and suppress its global passenger interaction.
- Update the Gradle wrapper to 9.9.3.
- Use Apoli’s native shader night vision on Fabric and NeoForge. Remove the redundant Iris compatibility Mixin.
- Update the project license to The Bare Minimum License v1.1.

## [1.4.86] - 2026-11-27

### Changed

- Cache Dawnbreaker power and projectile identifiers to avoid rebuilding them during rendering.
- Use imported Kotlin and Java names throughout the source and Gradle script. Avoid allocating a fallback set on successful Origin config lookups.
- Refresh the README and storefront descriptions with current mechanics, visual settings, and optional integrations.
- Use the same categorized release notes for build validation, local packages, and all three publishing destinations.

## [1.4.85] - 2026-11-19

### Changed

- Extend standard and Champion Arachne cobweb movement, climbing, sensing and attack-through checks to Chipped cobweb variants through an optional shared block tag. Chipped remains optional.
- Restore a balanced enhanced presentation across all standard/Champion Origins: Standard and Cinematic use textured MRPG/Spell Engine water, bubbles, mist, sparks and family effects at moderated density, with clean animated contours as accents/fallbacks. Minimal stays restrained. Every preset has finite effects and per-entity burst limits; optional libraries remain optional.
- Make Begone immediately displace its player or living-mob target exactly 500 horizontal blocks at unchanged height, without a safe-landing search or search text. Restore “Begone.” for the caster and “You have been banished.” for the player target. Add a tiny caster-only teleport cue and retain the recipient-only heartbeat, without public endpoint particles or sound.
- Make grounded Measured Step follow facing direction across terrain rather than shortening when looking down. Render its 450 ms departure silhouette independently of arrival visibility, including the first-person world pass, with optional Afterimages compositing and a bundled fallback. Add brief Step and Stillwater activation/first-capture/volley sounds without idle audio loops.
- Animate family contours, wings and Guard accents. Replace line-based Dawnbreaker impact frames with filled gold/black eclipse, pressure and rupture compositions, preserving server switches and local opt-in, intensity and duration.
- Retain native particle/sound codecs and essential marks, web/petrification overlays and aquatic feedback. Bound sphere/trail density and particle viewing distance, provide reduced-flash cosmetic lightning, and update the reviewed Selkie cosmetic baseline without changing its powers or hydration mechanics.

### Fixed

- Fix Selkie preservation validation failing on GitHub Linux runners due to Windows JSON line endings; actual JSON content and binary asset edits remain protected.
- Remove coplanar overlap between Dawnbreaker feather fills/spines and halo bands without reducing wing detail or animation. Separate Wyverian gust layers along their travel direction and move the vacuum layer outward instead of stacking stationary billboards at the caster. Particle counts, ability costs and cooldowns are unchanged.
- Keep Fenrkin Hunt’s original activation howl, remove unintended fallback growls from silent repeated pulses, and make standard/Champion Hunt sniffing quieter and less frequent. Preserve the existing highlight and gameplay.
- Fix `/andromedaorigins_visuals` closing immediately after typed chat submission. The client-only Fzzy menu now opens after chat closes and retains local contour, Afterimages and impact-frame preferences.
- Restore core ability sound signatures outside the optional-layer limiter. Give Dawnbreaker Transference and Sovereign Gaze clearer cast cues plus target-position impacts that remain audible to distant victims. Preserve sound opt-out independently of particles, including resource-pack sound support.

[Unreleased]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.95%2B1.21.1...main
[1.4.95]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.94%2B1.21.1...v1.4.95%2B1.21.1
[1.4.94]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.93%2B1.21.1...v1.4.94%2B1.21.1
[1.4.93]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.92%2B1.21.1...v1.4.93%2B1.21.1
[1.4.92]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.91%2B1.21.1...v1.4.92%2B1.21.1
[1.4.91]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.90%2B1.21.1...v1.4.91%2B1.21.1
[1.4.90]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.89%2B1.21.1...v1.4.90%2B1.21.1
[1.4.89]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.88%2B1.21.1...v1.4.89%2B1.21.1
[1.4.88]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.87%2B1.21.1...v1.4.88%2B1.21.1
[1.4.87]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.86%2B1.21.1...v1.4.87%2B1.21.1
[1.4.86]: https://github.com/BareMinimumStudios/andromeda-origins/compare/v1.4.85%2B1.21.1...v1.4.86%2B1.21.1
[1.4.85]: https://github.com/BareMinimumStudios/andromeda-origins/releases/tag/v1.4.85%2B1.21.1
