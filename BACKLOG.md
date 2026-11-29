# Backlog

The single list of what's planned, done and parked for this fork (Nabil's Nuvio TV app, based on Nuvio Echo).
Sizes: S / M / L. Priority: must-have / nice-to-have.

## Done
- **Test build** (v1.1.0-beta.6-noble.1, 29 Nov 2026): own app ID `com.noble.nuviotv`, signed release workflow, GitHub Release. Build time 19 min.

## Next fix
_Nothing confirmed yet. Findings from the test build (29 Nov 2026):_
- **Nuvio account sign-in does not work** (TV shows "QR unavailable" / "An unexpected error occurred"), as expected with no Supabase values in the build. Options to decide: (a) import collections from a JSON file per profile; (b) build with Nuvio's own account server address and public key, added as Actions secrets. Decision needed.
- **arm64-v8a APK "not compatible" on the Google TV Streamer.** Use universal or armeabi-v7a (32-bit) on the Streamer and Fire Stick. Consider making the release notes say so.

## Batch 1 (proposed, not yet confirmed)
1. Fix trust-all TLS everywhere; addon-link installs ask first. S, must-have.
2. Live channels play straight away, skipping the details page. M, must-have.
3. Channel up/down in the player, within the same row. M, must-have.
4. Self-update from GitHub Releases. S, must-have.
5. Own app name and icon. S, nice-to-have.
6. Publish only two APKs, armeabi-v7a (for TVs, ~57 MB) and universal (fallback), each also under a fixed name so one Downloader code always gets the latest build. Drop arm64/x86/x86_64. S, nice-to-have.

## Batch 2
- "Top 20 Today" movie and show rows with big rank numbers, built in. M.
- Simple mode for Mum: bigger tiles, thick coloured focus border, no text, no side menu. M–L.

## Parked (outside this app)
- AIOMetadata addon set to Turkish: make a fresh English (UK) config.
- Favourites tile on Mum's profile.
- Profile photo for Mum's profile (custom avatar URL).
