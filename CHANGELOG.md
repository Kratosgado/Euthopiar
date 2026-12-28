# Euthopiar v1.9.11

A big polish and reliability update focused on making Euthopiar feel calmer, faster, and more personal across Settings, Profiles, Library, and Cloud Sync.

## What's new

### Redesigned Settings & Appearance
- Cleaner, darker AMOLED Settings layout with grouped rounded slabs, white icons, and faster search.
- Reorganized Playback, Appearance, System, Plugins, Integrations, and Help & Feedback pages so options sit where you expect them.
- Subtitle preview moved right next to subtitle controls in a dedicated Subtitle Studio page.
- Automatic refresh-rate matching replaces the manual picker.
- New Settings Ambience toggle in Appearance: pull subtle top-left glow from your profile banner or your avatar.
- Solid brand colors on Support cards (Patreon, Ko-fi, GitHub Sponsors, GRAM/TON).

### Full-Screen Profile Studio & Scenic Banners
- Editing or creating a profile now opens a full-screen studio with swipeable **Avatars**, **Scenes**, and **Access** tabs and a locked live preview at the top.
- Avatars are grouped cleanly under **Free**, **Premium**, and **Premium animated**.
- Added **Summer Meadow**, a free widescreen starter banner bundled in the app for everyone, alongside a new swipeable Scenes carousel and 8 supporter scenic banners delivered securely via the vault.
- Locked supporter avatars and scenes now preview cleanly inside Profile Studio with a short info dialog if you want to help keep the project running.
- Added edit pencil badges on active profile avatars so tapping to edit is obvious.
- Redesigned **Who's watching?** switcher docked cleanly at the bottom.

### Unified Glass Dialogs & Library Polish
- Consistent blurred AMOLED spotlight backdrop (`Liquid` and `Frosted` glass modes) across Settings, Home, Library, and Profile dialogs.
- **New playlist** is now a compact centered glass modal with a live title preview, `Done` key submit, and clear duplicate validation.
- Delete and remove confirmations in Library and Playlists now show poster or mosaic previews and how much storage will be freed when deleting downloads.
- Fixed a sluggish double animation in the Library sort dropdown and improved playlist overflow touch targets.

### Home, Trailers & Notifications
- Slimmer Home update banner and a redesigned Update dialog showing your current version next to the new release.
- Crisp version pill in the Home header and refined long-press trailer previews with a live **Mute / Unmute** toggle.
- Added optional notifications for new app updates (via GitHub Releases) and support ticket replies.
- Close or reopen your own support tickets directly inside the app.

### Cloud Sync & Fixes
- Fixed a bug where editing profile details or app settings could revert back to older values during cloud sync. Changes now track per profile and sync only the specific setting keys you changed (also reducing unnecessary background traffic).
- Added cloud sync support for your ambience source, Debrid-first stream preference, and remembered Home streaming provider.
- Fixed downloaded media playback audio bugs reported in earlier versions.
- Fixed Catalogs v2 loading reliability and cold-start ignition retry behavior.
- Resolved side-panel touch responsiveness issues inside the video player.

## What to test
1. **Profiles & Sync:** Sign in with Google, edit your profile name/avatar/banner, toggle a few Appearance or Playback settings, wait ~10 seconds, then force-close and reopen the app (or trigger manual sync) to verify your changes stick and never revert.
2. **Profile Studio:** Swipe between `Avatars`, `Scenes`, and `Access`; try the free **Summer Meadow** banner; tap a locked supporter item to confirm the teaser dialog opens Support cleanly.
3. **Library:** Create a new playlist via the centered modal (test empty name, duplicate name, and keyboard `Done`), open the sort dropdown to verify smooth motion, and check delete/remove dialogs show poster/mosaic previews and freed MB/GB.
4. **Settings & Subtitles:** Toggle **Ambience source** (banner vs avatar), adjust subtitle styling in **Subtitle Studio**, and check **Liquid** vs **Frosted** glass across dialogs.
5. **Home & Trailers:** Long-press a title to test the trailer preview mute toggle, verify your selected streaming provider is remembered on restart, and check the update banner/dialog layout.
6. **Tickets & Downloads:** Verify downloaded episodes play with audio and check ticket status controls under **Help & Feedback**.
---

## What's New in v1.9.10

### Home & Navigation
- Added a compact top-right streaming provider switcher (defaults to **All**) with a glass logo picker to filter Home rails by provider without cluttering rows.
- Added a dedicated catalog rail sub-page so tapping a section header's chevron opens the full list cleanly without reloading or flashing Home.
- Improved all three section header styles (**Accent bar**, **Eyebrow**, and **Rule line**) with clean chevron buttons, proper right-to-left support, tighter title-to-subtitle spacing, and no clipped titles.
- Restored ClearLogo artwork on the Home hero carousel and Media Details loading screen.
- Aligned the Media Details loading back button to the top-right to match the loaded screen.

### Visual Polish & Performance
- Added **Glass performance mode** in Appearance settings to use lighter blur without lens refraction for smoother scrolling and lower battery usage.
- Added **Progressive header blur** in Appearance settings to softly feather the top scroll edge into page content, with improved contrast over bright posters.
- Added a **Display refresh rate** selector in Appearance settings (shown on multi-refresh-rate displays).
- Updated rounded card, dialog, sheet, and popup geometry with smoother corners and unclipped shadows.
- Compacted the long-press glass context menu with a quick-action strip (**Play/Resume**, **Save/Saved**, **Share**).
- Refined bottom floating navbar floor fade and touch handling.
- Improved **Settings** segmented controls so they don't accidentally toggle while scrolling vertically.

### Supporter Dialog & Recommendations
- Updated the Support dialog into a balanced 2×2 grid with restored brand colors, **GRAM / TON** crypto support, payment method badges, and a smoother animated QR overlay.
- Improved **More Like This** recommendations on Media Details to better match the title's type, genre, and mood.

### Fixes & Stability
- Fixed downloaded videos playing without audio, premature EOF/seeking issues, and HLS bandwidth parsing.
- Fixed hybrid HTTP `206`/`416` seeking on remote streams.
- Fixed the live `v1.9.9` crashes reported across downloads, library/details navigation, and duplicate list keys.
- Fixed app icon entitlement syncing so premium icons reset cleanly after clearing app data.
- Hardened backend metadata caching and request handling to reduce redundant API calls.
- Improved Trakt watchlist sync reliability.
---

## Euthopiar Mobile v1.9.9

Quick hotfix addressing a touch-freeze regression introduced in `v1.9.8`.

### Fixes
- **Media Details freeze when changing seasons:** Fixed `SeasonSheet` not calling `onDismiss()` after selecting a season inside `EuthopiarSlideUpSheet`, which left an invisible full-screen scrim mounted over Media Details intercepting all taps and scrolls.
- **Profile Studio → Gift Box return freeze:** Fixed the same missing `onDismiss()` inside `ProfileStudioSheet`'s `onExploreGiftBox` action so returning from Gift Box never leaves an invisible overlay blocking touches.
- **Developer safeguard:** Documented `EuthopiarSlideUpSheetScope.dismiss` contract to prevent future omitted `onDismiss()` callbacks.

### Verification
- `:app:assembleDebug` and R8-minified signed release build verified cleanly with zero changes to app icon Vault gating or protected bridges.
- Drop-in upgrade from `v1.9.8` (versionCode `26` → `27`) using the same release signing key.
---

## Euthopiar Mobile v1.9.8

![Euthopiar v1.9.8 Release Banner](https://github.com/TheARCreactorGUY/Euthopiar/releases/download/v1.9.8/euthopiar_v198_release_banner.png)

A major stability, playback intelligence, visual craft, and supporter Vault update for Android 8.0+ (API 26–35).

### Smarter Playback & Audio Selection
- **Audio & quality auto-matching:** Set your preferred audio language (including Hindi, Tamil, Telugu, Malayalam, Kannada, Bengali, Marathi, Punjabi, Gujarati, Urdu, Thai, Vietnamese, Spanish/LAT, English, and more) and quality to automatically pick the best matching stream and audio track.
- **Redesigned single-row Sources filter bar:** Replaced the three stacked pill rows with a pinned, compact single-row bar (`All`, `Audio`, `Quality`, `Sort`) with cross-filtered counts, auto-hiding empty dimensions, and smooth origin-aware popovers — reclaiming `176dp` of vertical list space in landscape.
- **Accurate cloud-stream detection:** Removed blanket upfront cloud locking so seekable direct streams (e.g. StreamHub Direct, R2, Pixeldrain when range-capable) play normally, while non-seekable cloud/download streams are excluded from auto-play/failover and require explicit confirmation. Live `HEAD`/`Range: bytes=0-1` probing verifies seekability automatically.
- **Playback memory hardening:** Heap-clamped ExoPlayer `DefaultLoadControl` buffers (`32 MB` max on `256 MB` heaps), capped HLS audio probes (`64 KB`), subtitle loading (`4 MB`), and latency probes (`24` max with immediate header-only cancellation).
- **Stream badges support (Xperience / FR-Badges / Fusion):** Paste any badge pack `.json` URL or GitHub repo link (such as `FR-Badges`) in **Settings → Appearance → Stream badges** or **Plugins & Addons → Install addon**. Badges are compiled & matched once off the main thread when changed or when streams load (zero regex lag during scrolling), replacing duplicate pills in Player Sources and Download Sources while keeping essential Euthopiar tags (`Cloud`/`Direct`, `Cached`, `seeds`, `size`, `ms`, `Now playing`, addon names).

### 8 Liquid-Glass App Icons (Open-Core Vault)
- Switch your launcher icon right inside **Settings → Appearance → App icon** using native Android adaptive icons reusing the exact original Play+E artwork:
  - **3 Free icons:** `Obsidian` (default), `Arctic Slate`, `Midnight Sapphire`
  - **5 Supporter Vault editions:** `Glacier Cyan`, `Emerald Mint`, `Amethyst Glow`, `Imperial Gold`, and **`Rose Crimson`**
- **Open-core Vault protection:** Only the 3 free icon previews ship in APK assets and the public repository. The 5 premium `512×512` masters live in private Supabase Storage (`supporter-vault`), with watermarked teasers in `supporter-previews` and official-only adaptive icon overlays excluded from public forks.

### Optical Glass UI, Motion & Controls
- **Unified dialogs & slide-up sheets:** Rolled out cohesive radial spotlight scrims, glass rims, IME/inset handling, swipe-to-dismiss thresholds, and video-aware player sheets across the app.
- **Redesigned App Ignition & controls:** Smoother launch sequence (with Reduce Motion home-screen leak fix), redesigned `EuthopiarSwitch`, `EuthopiarSegmentedControl`, and shared `EuthopiarBackButton` glass token while keeping the familiar Settings hub layout.
- **Gemini AI Studio updates:** Updated live model catalog and key management sheet polish.

### Stability & Crash Fixes
- **DataStore `ENOENT` startup crash:** Upgraded `androidx.datastore:datastore-preferences` from `1.1.1` → `1.1.7` (fixes upstream `OkioStorage` startup race & missing ProGuard rules), added `ReplaceFileCorruptionHandler` to all 3 DataStores, and wrapped all remaining uncaught `IOException` reads.
- **Plugin & catalog OOM fixes:** Eliminated massive `PluginScraper` serialization allocations and oversized string buffering (`137 MB` / `94 MB` / `67 MB` OOM crashes).
- **Android 10 (`NoSuchMethodError`):** Replaced `File.toPath()` in `AppCacheManager.getDirSizeFast`.
- **Duplicate `LazyColumn` keys:** Resolved crashes for duplicate catalog/TMDB items (`83121_tmdb`, `65733_tmdb`, `tt2824920_Nuvio Catalog`).
- **Preferences `ClassCastException`:** Hardened `last_cache_reclaimed_bytes` and numeric preference getters (`getLongSafe` / `getFloatSafe`).
- **Compose `ToolbarRequester` crash:** Guarded uninitialized toolbar focus/action requester crashes.

### Trakt Sync, Support Hub v2 & Efficiency
- **Trakt watchlist sync fixes:** Fixed pagination, expired-auth short-circuiting, single-use token refresh guards, and overlapping sync serialization.
- **Support Hub v2 (`My Reports & Tickets`):** In-app bug reports, feature requests, and help tickets now support two-way creator replies with unread dot notifications — including anonymous devices via secure install tokens.
- **Lower API overhead:** Deduplicated TMDB calls on Media Details and added quota-safe handling across Home/Details.

### Verification & Notes
- `745/745` unit & compatibility tests passing (`291` `:core` + `454` `:app`, including `StreamBadgeEngineTest`, Android 10, and multi-API `26–35` smoke checks) plus static API > 26 audit.
- R8-minified & resource-shrunk release APK signed with the consistent Euthopiar release key for seamless in-place updates.
- Supporter/Member tiers automatically receive app icon unlocks (Supporter: `1` random icon · Supporter Plus: pick `2` icons · Legend, Member & Member Plus: all `5` icons).
---

## What's New in Euthopiar v1.9.7

### Full Home Screen Localization & Arabic RTL Polish (Fixes #52)
- Localized all Home Screen catalog headings, subtitles, section eyebrows, and all 24 regional discovery presets across all 8 app languages (English, Arabic, Spanish, French, Hindi, Indonesian, Portuguese (BR), and Turkish).
- Translated remaining Home Screen labels including Hero metadata chips, **In Cinemas** / **Coming Soon** badges, and **Continue Watching** controls and dialogs.
- Mirrored Hero contrast scrims and Top 10 card shadows for clean right-to-left (RTL) presentation in Arabic.

### Typography Library & Catalog Rail Overhaul
- Added **Settings → Appearance → Typography** with built-in font presets (defaulting to **Device System**) and custom `.ttf` / `.otf` font file import.
- Unified typography tokens across Search, Library, Plugins, Repositories, and Video Player HUD so every screen respects your selected font.
- Refined vertical catalog rail cards with the Split Ledger layout (2-line titles paired with stacked IMDb badge & score) and responsive phone-width scaling for consistent proportions across devices.

### Smarter Typo-Tolerant Search & Faster Metadata
- Added typo-tolerant fuzzy matching and instant suggestions in Search so misspelled movie and series titles still find the right result.
- Improved Nuvio/addon metadata routing and disk-cached deferred extras for faster Details & Cast loads with far fewer background network calls.

### Help & Feedback Hub, Crash Reporting & Supporter Refresh
- Added **Settings → Help & Feedback** to submit bug reports, feature requests, and private support tickets (with in-app ticket reply tracking).
- Added privacy-sanitized automatic crash reporting to catch and diagnose issues faster.
- Updated Supporter Tiers, **Member Plus**, and Gift Box / Supporters Wall experiences across Buy Me a Coffee, Ko-fi, and GitHub Sponsors.

### Stability & ART Verification Hardening
- Refactored 23 complex Compose screens to stay safely below Android's 256-register DEX ceiling, permanently eliminating `VerifyError` crashes in Onboarding, Media Details, Supporters Wall, Gift Box, Plugins, Search, and Settings.
---

## What's New in Euthopiar v1.9.5

### Playback Progress & Sync Reliability (Issue #47)
- **Non-seekable & short-clip protection:** Switching to non-seekable or range-failing cloud sources, or hitting short notice clips, can no longer overwrite saved progress, mark items completed early, fire false Trakt/Simkl scrobbles, or skip episodes.
- **Timeline-aware resume handling:** Shorter alternate cuts clamp safely and require confirmed continuous playback before marking an episode complete; cold resumes keep a gentle safety buffer without drifting backwards.
- **Accurate cross-device & multi-profile sync:** Fixed profile progress isolation so secondary profiles no longer read the default profile's playback state, stopped episode-order rollbacks across Supabase/Trakt/Simkl, preserved legitimate rewatches, and serialized Continue Watching clear & Undo updates so cleared shows stay cleared.
- **Player & download fixes:** Fixed frozen position recovery during quality/server switches, prevented PiP dismissal background drift, resolved duplicate exit saves, and fixed Best Source downloads running slower than normal sources.

### Media Details & Episode Experience
- **4 selectable layouts:** Switch between Media Details styles right from Appearance settings, with refined backdrop framing, seamless non-AMOLED edges, and smart sticky-header fade timing.
- **Liquid-glass hold-to-search back button:** Repositioned to the top-right with smooth fluid expansion into a compact search box on long press.
- **Cast dialog & Trailers rail:** Tap any cast member to view their bio and previous titles with posters; trailers now live in their own consistent rail with clean thumbnails.
- **Episode shelf redesign:** Switch smoothly between horizontal and vertical episode layouts at 60fps with season posters, IMDb badges, episode summaries, watch progress bars, and redesigned multi-episode download and 3-dot menus.
- **Visual & metadata polish:** Added IMDb yellow badges, studio/OTT availability badges, reusable in-tab metadata caching, redesigned More Like This cards with content logos and AI Recommender CTA, and refreshed compact typography with Oswald.

### Supporter Showcase, Navigation & New App Icon
- **Creator Gift Box redesign:** Redesigned "Instant View" showcase and unwrap experience matching Euthopiar's glass system.
- **Supporters Wall redesign:** "Final Reel" credits showcase with Google profile photos for supporters alongside Ko-fi, Buy Me a Coffee, and GitHub Sponsors tags.
- **Navbar & quick profile switch:** Slightly larger floating navbar and profile button; long-press the profile circle to open the quick profile switcher.
- **New monochrome Play+E app icon:** Crisp continuous superellipse icon with refined adaptive layers across all Android launcher shapes.

### Unified Support Dialog & Payment Verification
- **Fixed-height glass support dialog:** Merged the support reminder and provider chooser into one consistent glass dialog that matches your selected glass mode (**Liquid Glass**, **Frosted Glass**, or **Blur off**) and **AMOLED** theme.
- **Verified payment method badges:** Displays accurate payment methods on each option (Ko-fi, Buy Me a Coffee including Link, and GitHub Sponsors), plus an inline dual-QR drawer.
- **Automatic payment confirmation:** Checks for confirmed support automatically when returning from checkout, with clear loading, success, and recovery states plus inline receipt ID linking.
- **6-hour supporter-aware reminder:** Reduced reminder cooldown to 6 hours and automatically hides it for active supporters.
---

# Euthopiar Mobile v1.9.2

## ✨ New Features
- Private supporter vault delivery, Aurora Supporters Wall, and 2h sliding player brightness
- Add AI Discover recommender, caption studio, 8-language RTL localization, 5-step onboarding, editorial home redesign, local video seeking, and Nuvio-first metadata
- Fix playback audio ducking, 2x gesture/pill, episode panel motion, enter-only smart search, and persistent metadata caching
- Viscoelastic liquid glass, cinema episode carousel, HW/SW decoder, catalog regions, and animated pixel avatars
- Creator cosmetics overhaul, BMAC tiers, preview UI and supporters wall
- V1.6.0 stability, TV Connect v2, Anime tab & search fixes
- Apple Liquid Glass and Frosted Haze overhaul, 12-pair tab transitions, and plugin runtime metadata
- Cloud & tracker sync overhaul, TV companion handoff, smart auto-cache, and P2P stream control
- Cloud add-on sync, Supabase free-tier limits, P2P preflight & repo rebranding

## 🐛 Bug Fixes & Stability
- Unwrap localized Activity context for auto-landscape orientation, immersive bars, PiP, and brightness gestures
- Restore navbar liquid glass and replace ignition line glass shader with active hardware shimmer
- Fix v1.7.0 startup crashes, ignition lag, Samsung Google auth, and avatar size bloat
- Eliminate startup & poster/metadata loading stalls and harden DiskLruCache safety

## 🔧 Improvements & Polish
- Add v1.7.0 release banner
- Refine v1.4.0 release banner image
- Add v1.4.0 release banner screenshot
- Remove specific plugin manifest URL and generalize plugin architecture
- Update repository link in PRIVACY.md to Euthopiar
- Add Trakt disclaimer notice to README and fix repository URLs in PRIVACY.md
---

### What's Fixed in Euthopiar v1.9.1

**Video Player Hotfix**
- Fixed a v1.9.0 regression where opening the video player kept the screen in portrait instead of automatically switching to immersive landscape (also restoring system bar hiding, keep-screen-on, and PiP action controls).
- Fixed left-side vertical swipe brightness controls inside the player.
- Improved instant landscape screen configuration syncing across all 8 in-app languages.
---

### What's New in Euthopiar v1.9.0

**Discover — Interactive AI Movie & Series Recommender**
- Added a dedicated **Discover** tab right on the bottom navigation bar powered by your own free Google AI Studio API key, with guided setup and automatic free-tier model detection.
- Explore recommendations through animated **Sakura** and **Winter** canopies with gentle wind physics, hanging cinema cards, mood/era/tone controls, and **"Similar to"** matching directly from any movie or series page.

**Caption Style, Animation & Placement Studio**
- Customize captions live while watching (via the in-player **Subtitles → Style & Place** tab) or from **Settings → Playback** with an interactive preview stage and animation replay button.
- Includes 5 one-tap presets (`Cinema`, `Netflix`, `Apple Glass`, `Anime Crisp`, `High Contrast`), 4 font styles, Bold toggle, 6 cinema text colors, vector Crisp Outline / Soft Shadow / Soft Glow edges, Dark Pill / Glass Pill / Solid Box backdrops with adjustable opacity, and 6 smooth GPU cue animations (`Off`, `Soft Fade`, `Slide Up`, `Soft Pop`, `Cinema Focus`, `Smooth Wipe`).
- Place captions anywhere with **Bottom**, **Lower Third**, or **Top** zones, **Left / Center / Right** alignment, and a `0–40%` height slider that stays clear of player controls while respecting embedded anime sign positioning by default. All caption preferences sync and back up automatically.

**8 Languages + Arabic RTL**
- Added native in-app localization for **English**, **Hindi**, **Spanish**, **Portuguese (Brazil)**, **Arabic (RTL)**, **French**, **Indonesian**, and **Turkish**, with instant switching in **Settings → Appearance** and on the Welcome screen.

**Editorial Home Redesign, 5-Step Onboarding & Unified Navbar**
- Rebuilt onboarding into 5 focused steps (**Welcome**, **Profile**, **Content Regions**, **Look & Feel** with live Dark/AMOLED & Liquid/Frosted preview, and **Playback & Ready**).
- Refreshed the Home screen with a vertical right-edge hero slide indicator, cleaner shadowed hero metadata, a centered **All** category wheel, dedicated per-tab Hero carousels, a 100-episode filter keeping long-running daily soaps out of the Hero banner, full Top-10-to-bottom deduplication, redesigned Continue Watching cards with clear logos, and calibrated Large poster scaling.
- Unified Liquid and Frosted navbars into a sleeker `56dp` icon-only pill with a detached circular Profile avatar orb, and fixed occasional stuck icon glow states and Top 10 scroll position jumps.

**Offline Seeking, Search Speed & Stability**
- Fixed forward and backward seeking on downloaded cloud videos (`MKV` without cues, unindexed/fragmented `MP4`, `MPEG-TS`, and event `HLS` streams) using background indexers with zero UI stutter.
- Upgraded Search and Media Details with faster locale-aware metadata routing, deeper regional series catalogs, and tighter undo confirmation dialogs across the app.
---

### What's New in Euthopiar v1.8.1

**Playback & Player Polish**
- Fixed an audio issue where quiet or non-dialogue scenes could fade out to near-silence on earphones when audio enhancements were turned off, and balanced surround-to-stereo downmixing.
- Refined Hold-for-2x playback so slight thumb movement no longer cancels 2x speed or accidentally opens brightness/volume sliders, with a sleeker, dead-center `2x` indicator pill.
- Smoothed out the Episode Selector panel opening animation and drag responsiveness.

**Faster Loading & Smarter Search**
- Upgraded Search with instant on-device catalog matches while typing, Enter-to-search for full catalog lookup, and smarter ranking that brings the closest match and newest releases to the top.
- Added persistent on-device caching for show/movie details, logos, ratings, TV seasons, and searches while eliminating duplicate metadata fetches in the Player, Details, and Home screens for faster reopening and lighter network usage.
---

### What's New in v1.8.0

- **Viscoelastic Liquid Glass Physics & Luminous Porcelain Play CTA:** Added directional press-and-drag squash-and-stretch with 3D lens tilt, coupled elastic recoil springs, and caustic edge highlights across buttons, cards, and every player control. Upgraded the primary Play CTA to opaque Luminous Porcelain with poster-tinted ambient glow and fixed hero expansion clipping.
- **Frameless Cinema Episode & Season Carousel:** Replaced the boxed episode panel with a full-width bottom-anchored Cinema Carousel featuring a live blurred backdrop veil, horizontal Season pill strip, 16:9 episode filmstrip in landscape (wide editorial cards in portrait), animated `"PLAYING"` equalizer indicator, smooth swipe-to-dismiss physics, and clean HUD yielding with zero overlap.
- **Video Decoder Selection (Auto / HW / SW) & Player Upgrades:** Added live runtime Hardware / Software / Auto video decoder switching via a 1-tap `HW`/`SW` player HUD pill and Player Settings (with active codec readout and automatic HW -> SW fallback on playback errors), improved offline downloaded container detection, wired Previous Episode controls, persisted aspect ratio, and preserved playback speed across consecutive episodes.
- **Premium Animated Pixel Avatars & Gift Box Improvements:** Introduced 4 exclusive looping pixel-art profile avatars (*Sakura Cyber Cat*, *Cinema Bot*, *Skyline Owl*, and *Minty Shiba*) with crisp nearest-neighbor sprite animation, unlockable via Creator codes or Studio profile grants. Eliminated Gift Box main-thread sprite lag, redesigned the Supporter Wall and unlock dialogs, and fixed duplicate gift key crashes.
- **Long-Press Refinement, Catalog Regions & Stability:** Streamlined long-press menus to `Glass Menu` and `Trailer Card` with upright saved-checkmark animations and uniform hairline dividers, introduced `Cinema Outline` Top 10 numerals, added a dedicated **Catalog Regions** settings page with TMDB quota optimizations, and verified full Android 10+ (`API 29+`) compatibility.
---

### Hotfix Highlights

- **Startup Stability & Android 13 Shader Fixes:** Fixed SkSL `float`/`half` type mismatches on Android 13 (`API 33`) GPUs, added safe fallbacks around `RuntimeShader`, `RenderEffect`, offscreen backdrop recording, and window blur attributes, and added R8 keep rules for Creator Gift models (`com.euthopiar.core.gifts.**`).
- **Smooth, Lighter Start Ignition:** Replaced the heavy full-screen fluted-glass pixel shader on Ignition's shimmering vertical lines with lightweight native-DPI hardware gradient lines that continue shimmering across the pitch-black backdrop alongside the overhead volumetric beam, while sharing wordmark geometry and deferring startup popups until ignition completes (leaving Liquid Glass untouched across the navbar, header, and Home).
- **Google Sign-In Compatibility (Samsung One UI & Android 13+):** Moved Credential Manager calls onto `Dispatchers.Main`, switched primary sign-in to `GetSignInWithGoogleOption` (bypassing One-Tap cooldowns and disabled One-Tap toggles), added `GetGoogleIdOption` + Legacy Play Services `GoogleSignIn` intent fallbacks, added R8 keep rules for Credentials & Play Services Identity, and fixed `findActivity()` context unwrapping across Onboarding, Settings, and GiftBox.
- **APK Size Fix (~11.45 MB Saved):** Re-encoded all 22 bundled `512x512` profile & supporter avatars from uncompressed PNGs (`12.20 MB`) to lossless-crisp RGBA WebP (`0.75 MB`), restoring release APK size back down to `~30 MB` alongside full R8 code & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`).
---

### Hotfix Highlights

- **Startup Stability & Android 13 Shader Fixes:** Fixed SkSL `float`/`half` type mismatches on Android 13 (`API 33`) GPUs, added safe fallbacks around `RuntimeShader`, `RenderEffect`, offscreen backdrop recording, and window blur attributes, and added R8 keep rules for Creator Gift models (`com.euthopiar.core.gifts.**`).
- **Smooth, Lighter Start Ignition:** Halved initial wordmark path slicing, downsampled the non-glass fluted reveal shader to `0.5x`, and paused background Liquid Glass/Haze blurs, tilt sensors, Coil preloads, update checks, and notification permission prompts while the pitch-black ignition curtain is active — keeping the exact same visual sequence with dramatically lower startup frame compute.
- **Google Sign-In Compatibility (Samsung One UI & Android 13+):** Moved Credential Manager calls onto `Dispatchers.Main`, switched primary sign-in to `GetSignInWithGoogleOption` (bypassing One-Tap cooldowns and disabled One-Tap toggles), added `GetGoogleIdOption` + Legacy Play Services `GoogleSignIn` intent fallbacks, added R8 keep rules for Credentials & Play Services Identity, and fixed `findActivity()` context unwrapping across Onboarding, Settings, and GiftBox.
- **APK Size Fix (~11.45 MB Saved):** Re-encoded all 22 bundled `512x512` profile & supporter avatars from uncompressed PNGs (`12.20 MB`) to lossless-crisp RGBA WebP (`0.75 MB`), restoring release APK size back down to `~30 MB` alongside full R8 code & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`).
---

![Euthopiar Mobile v1.7.0](https://raw.githubusercontent.com/TheARCreactorGUY/Euthopiar/main/screenshots/release_v1.7.0.jpg)

## Euthopiar v1.7.0

### Creator Gift Box, VIP Vault & BMAC Tiers
- **Creator Gift Box & Secret Drops:** Unwrap exclusive creator gifts and redeem community drop codes synced cleanly to your Google account with signed receipt verification and clock-tamper protection.
- **Buy Me a Coffee Supporter Tiers:** Added **Starter Drop** (`$1 or less`), **Curator Pick** (`$1.01–$5`), and **Full Vault Pass** (`$5+ / BMAC Member`) rewards, including an interactive Curator Pick selector and automatic all-access vault unlocking for Members & `$5+` supporters.
- **One-Account Shift Perks:** Shift your active BMAC membership or donation perks between Google accounts anytime while keeping rewards active on one account at a time.
- **Obsidian Liquid Glass Preview Stage:** Redesigned creator wardrobe lets you audition all **14 Collector Avatars** and **9 animated Pixel Art Scenes** (`Neon Skyline`, `Midnight Cinema`, `Starlight Arcade`, `Sunset Overdrive`, `Rooftop Cinema`, `Zen Courtyard`, `Midnight Tram`, `Ocean Observatory`, `Alpine Station`) live before unlocking.
- **BMAC Supporters Wall:** Added a dedicated **BMAC Members & Donators Wall** celebrating community supporters with privacy-safe display names and tier badges.

### UI Polish, Performance & Bug Fixes
- **Zero-Lag Blur Dismissal:** Fixed the legacy post-dismiss background blur delay when closing dropdowns, popups, and dialogs across the app.
- **Warm-Start Black Screen Fix:** Eliminated black-screen flashes when resuming Euthopiar from recents or background.
- **Refreshed Profiles & Liquid Glass Refinement:** Added 8 redesigned default avatars, improved Profile Studio layout spacing, smooth item-removal physics, and TV Companion polish.
---

## Euthopiar v1.6.0 Stable

### Ecosystem & TV Connect v2
- **Persistent TV Connection:** Added foreground/background lifecycle awareness, Wi-Fi `NetworkCallback` detection, WebSocket generation fencing, and exponential auto-reconnect backoff (`RECONNECTING` state) with seamless DHCP IP-drift healing so TV pairing survives app switching and network drops.
- **Triple-Layer LAN Discovery & QR Deep Link:** Upgraded TV discovery with `WifiManager.MulticastLock`, API 34+ `registerServiceInfoCallback`, serialized IPv4-first NSD resolution, UDP broadcast probing (`47832`), `/api/v1/info` verification, and `euthopiar-tv://pair` QR code pairing.
- **Redesigned Remote & Series Episode Casting:** Added sculpted circular D-Pad with hold-repeat, gesture touchpad toggle, segmented volume rocker, 6-digit OTP PIN input, global dismissible Quick Remote Pill, live TV status in Settings, and direct per-episode `"Play on TV"` casting on Series/Anime details.

### Playback, Downloads & Search
- **Player Visuals & Quality Detection (#23):** Enforced true `#000000` AMOLED black shutter/bars and short-edges cutout rendering, stopped spurious quality toast popups on HUD hide, and prioritized decoded ExoPlayer frame dimensions ahead of brand/bitrate-stripped metadata badges.
- **Default Stream Quality Honored (#31):** Fixed the missing `480p`/`1440p` fallback auto-play quality mapping, hardened resolution regexes against substring collisions (`2kbps` / `480p HDTV`), and wired user quality preferences into Download Sources Hero ranking and Batch Episode Downloads.
- **Reliable Scrapers, Matching & P2P (#24):** Restored official plugins repo sync (`TheARCreactorGUY/Plugins`), moved scraper timeouts inside semaphore permits to prevent queue starvation, hardened `MatchScorer` against prefix false-positives, added tiered readiness wait & P2P timeouts/tracker fallbacks, and prioritized healthy Direct CDN streams over `< 100`-seed torrents.
- **Fast Progressive Global Search:** Global search now surfaces TMDB results immediately while plugins and Stremio addons complete concurrently under bounded timeouts (`3.5s–4.5s`), and deduplicates cross-source duplicates cleanly while keeping Live TV and plugin catalogs enabled by default.

### Catalogs, Onboarding & Discovery
- **First-Class Home Anime Tab (#25):** Added dedicated Trending, Top Rated, Anime Films, Action & Shonen rows plus `"Top 10 Anime today"` directly on Home.
- **Onboarding Startup Stability Fix (#26):** Eliminated the `VerifyError` crash on affected Android ART devices caused by dual `Color` default parameters in `onboardingGlassSurface`.
- **Clearer Plugin & Addon Setup Copy (#22):** Updated Repositories, Addons, and P2P cards in Plugins settings with clearer setup guidance.

### Credits
- Thanks to `@Kratosgado` for contributing PR #26 (onboarding `VerifyError` fix) and PR #31 (`Default stream quality` preference alignment) as well as highlighting global search latency improvements!
---

# Euthopiar Mobile v1.4.0

> Major visual, motion, and playback engine release introducing live AGSL **Liquid Glass**, calibrated **Apple Frosted Haze**, bespoke **12-pair navbar tab transitions**, and upgraded **plugin runtime metadata**.

---

## ✨ What's New

- **Liquid Glass & Apple Frosted Haze Engine:** Added live AGSL optical refraction, curved specular catchlights, per-corner shape radius extraction, tactile press swell/bloom, and calibrated 2-layer Apple Spotlight-style Frosted Haze across the floating navbar, navigation rail, sticky headers, bottom sheets, dialogs, and popovers.
- **12-Pair Navbar Tab Transition Choreography:** Designed distinct directional, depth, and vertical-arc spring transitions for all 12 ordered tab hops across **Home**, **Search**, **Library**, and **Profile**, honoring **Liquid** vs **Frosted** physics, RTL layout mirroring, and **Reduce Motion**.
- **Seamless Screen & Overlay Continuity:** Extended header backdrops seamlessly behind pinned tabs in **Media Details**, kept flat page headers flat in **Search**, **Library**, and **Plugins**, added live video `TextureView` backdrop capture for **Player** glass controls and side panels, and routed in-window dropdown popovers through shared `GlassOverlayHost` layers with Hardware Back dismissal.
- **Plugin Runtime & Stream Metadata Upgrade (`:core`):** Enhanced structured JS plugin runtime metadata extraction, stream parsing, and adaptive player stream quality selection.

## 🛠️ Fixes & Stability

- **Haze & RenderNode Cycle Hardening:** Eliminated self-nesting `.hazeSource` containers across Settings, Search, Library, and Onboarding screens, prevented cross-window blur leaks inside dialogs/sheets, and isolated `PlaylistDetailView`'s backdrop controller with a structural ancestor-source cycle guard.
- **Hero Carousel & Press Interaction Polish:** Decoupled hero action controls cleanly with tactile liquid press glow and per-chip frosted/liquid metadata pills.

---

## 📦 Build Info

- **Version:** `1.4.0` (`versionCode 15`)
- **Optimization:** R8 full code minification + resource shrinking enabled
- **Upgrade Path:** Direct in-place OTA/APK upgrade over `v1.3.1-Stable` and earlier versions (same signing key, zero data loss)
---

# Euthopiar Mobile v1.3.1-Stable

> ⚡ **Urgent Performance & Cache Hotfix:** Fixes the severe poster, content row, and metadata loading slowdown introduced in `v1.3.0-Stable` and makes cold launches and page transitions dramatically faster.

---

## 🛠️ What's Fixed

- **Fixed Live Disk Cache Corruption (`image_cache` & `http_cache`):** Automatic cache maintenance and manual cache clearing previously deleted individual files/folders directly inside Coil's `image_cache/` and OkHttp's `http_cache/` while their `DiskLruCache` journals were open in memory — causing cache misses and full network re-downloads on every page. Both stores are now exclusively managed through Coil 3 and OkHttp's official LRU & clear APIs, and Android/Room system artifacts (`euthopiar_database.lck`, `oat_primary/`) are strictly protected.
- **Eliminated Cold-Start Disk & Sync Contention:** Deferred background cache maintenance (20s post-launch, 12-hour interval with O(1) fast-path skip) and cloud/tracker reconciliation until after Home catalog & posters finish hydrating, so startup I/O and network bandwidth go 100% to loading content.
- **Preserved In-Memory Poster Cache Across Pages:** Removed aggressive `TRIM_MEMORY_RUNNING_LOW` bitmap cache wiping in `EuthopiarApp.onTrimMemory()`, keeping hot posters and backdrops cached in RAM when switching between Home, Details, Search, and Library.
- **Single-Flight Zero-Reflection DNS-over-HTTPS (`DohDns`) & HTTP Cache Freshness Fix:** Added single-flight lookup coalescing (eliminating cold-start DNS thundering herds when dozens of posters & API calls resolve simultaneously), replaced Jackson reflection parsing with zero-reflection `kotlinx.serialization.json` (100% R8-safe), parallelized host prefetching at boot, and stripped upstream CloudFront `Age` / `Expires` headers in `ForceCacheInterceptor` so newly cached TMDB responses are genuinely fresh for 30 minutes instead of being treated as expired on arrival.
- **Faster Home First-Paint:** Initial Home load now fetches core feeds + first 6 curated discovery rails in parallel with Stremio catalogs (bounded by a 5s startup ceiling so a slow third-party addon cannot stall launch), loading remaining rails smoothly as you scroll.

---

## 📦 Build Info

- **Version:** `1.3.1-Stable` (`versionCode 14`)
- **Optimization:** R8 full code minification + resource shrinking enabled
- **Upgrade Path:** Direct in-place OTA/APK upgrade over `v1.3.0-Stable` and earlier versions (same signing key, zero data loss)
---

# Euthopiar Mobile v1.3.0-Stable

> 📺 **Euthopiar Android TV is now LIVE!** Pair your phone with the new 10-foot Android TV edition at **[TheARCreactorGUY/EuthopiarTV](https://github.com/TheARCreactorGUY/EuthopiarTV)** for instant playback handoff, live remote control, phone keyboard typing, and 1-tap addon/Debrid sync.

---

## ✨ New Features

- **📺 Euthopiar TV Companion & Smart Hybrid Playback Handoff:**
  - Auto-discover **Euthopiar Android TV** ([TheARCreactorGUY/EuthopiarTV](https://github.com/TheARCreactorGUY/EuthopiarTV)) over Wi-Fi via `_euthopiar._tcp.` mDNS or pair manually via IP + 6-digit PIN.
  - **"Play on TV"** directly from the Video Player Cast sheet or the Media Details action bar — hands off the active stream URL, HTTP headers, subtitle track, playback timestamp, and canonical media metadata while automatically stripping phone-local loopback streams so the TV resolves natively.
  - **Live TV Remote & Phone Keyboard:** Control playback (`-10s`, `Play/Pause`, `+10s`, `Prev/Next Episode`, `Stop`, `Volume`), navigate with a tactile D-pad, type into TV search/input fields from your phone keyboard, and push your Repositories, Stremio Addons, and Debrid API keys to your TV in one tap.
- **📡 Direct DLNA / UPnP Smart TV Casting & Android 11+ External Players:**
  - Cast direct HTTP/HLS/DASH streams to any standard DLNA / UPnP `AVTransport` Smart TV or media renderer on your local network.
  - Added Android 11+ package visibility queries so installed external players (**VLC**, **MX Player**, **Just Player**, **MPV**, **Nova Video Player**) are detected reliably.
- **☁️ Google Cloud Sync Tombstone & Server-Watermark Overhaul:**
  - Soft-delete tombstones (`is_deleted = true`, `client_updated_at_ms`) across **Watchlist**, **Continue Watching / Playback History**, **Playlists**, **Profiles**, and **Addons** so deletions propagate cleanly across all devices without resurrecting on pull.
  - Server-authoritative pull watermarks (`max(updated_at)`) eliminate device clock-skew sync misses, paired with atomic `sync_user_playlists_v2` RPC execution.
- **🔄 Trakt.tv Out of Maintenance & 3-Way Tracker Sync Hardening:**
  - Restored full **Trakt.tv** PKCE OAuth 2.0 authentication with automatic `401` refresh-token rotation and two-way Watchlist + Episode/Movie History sync.
  - Redesigned **Trakt.tv** & **Simkl** integration cards and connection sheets with monochrome glass surfaces, live status pills, and tactile spring physics.
  - Hardened 3-way sync overlap between **Google Cloud**, **Trakt.tv**, and **Simkl** with mutex serialization, tombstone preservation, monotonic watch-progress merging, and loop prevention.
- **🧹 Thoughtful Smart Auto-Cache System:**
  - New `AppCacheManager` with user-first eviction priority (**1.** Stale OTA update APKs & orphaned stream buffers → **2.** Idle P2P torrent cache → **3.** Video playback buffers → **4.** HTTP metadata cache → **5.** Oldest untouched thumbnails), keeping recent Home/Details artwork fast (14-day minimum image window) and **strictly protecting offline downloads**.
  - Configurable **Automatic cache cleanup**, **Max cache limit** (`250 MB` / `500 MB` / `1 GB` / `2 GB`), **Stale cache retention** (`3` / `7` / `14` / `30 Days`), **Auto-clear P2P cache on player exit**, low-storage emergency guard (<512 MB free), and a 4-category **Cache Breakdown** with individual **Clear** actions.
- **🛡️ Option to Disable P2P Torrent Streams:**
  - Added **"Allow P2P torrent streams"** toggle directly in **Settings → Plugins & addons** (on both the **Repositories** and **Addons** tabs) and **Settings → Playback**.
  - Turning P2P OFF immediately shuts down the native BitTorrent engine, filters out P2P/magnet streams across the player and downloader (hiding the `P2P` download tab when Debrid is off), and prevents Debrid-to-P2P swarm fallback while still allowing HTTPS Debrid streams when configured.

---

## 🐛 Bug Fixes & Stability

- **Fixed Cast Refresh Crash (v1.2.0):** Declared `CHANGE_WIFI_MULTICAST_STATE` in `AndroidManifest.xml`, wrapped `WifiManager.MulticastLock` acquire/release in safe `try/catch` blocks, and added a concurrency guard (`scanGuard`) so tapping Refresh in the Cast sheet never crashes.
- **Fixed HTTP Metadata Disk Cache Clear:** `Storage & cache` now properly evicts `DohDns.metadataClient` disk cache instead of the uncached base client, and clearing P2P cache when idle no longer spins up the native torrent engine.
- **Protected Active Sequential Stream Sessions:** `SequentialStreamManager.cleanOrphanedCache` now preserves any currently active playback session directory.
- **R8 Release Hardening:** Added explicit keep rules for all `@Serializable` sync, TV companion, and Room models in the R8-minified release build.
---

# Euthopiar v1.2.0-Stable — Tablet & Landscape Overhaul, Persistent Batch Downloads & Sync Efficiency

This release brings full horizontal, tablet, and foldable UI compatibility across every screen, persistent multi-episode batch downloading with redesigned frosted glass controls, tighter Supabase bandwidth optimization, and add-on/stream stability fixes.

---

## ✨ What's New

### 📱 Horizontal, Tablet & Landscape Layout Support
* **Adaptive Window & Cutout Geometry**: Added `WindowDimensions` (`WindowWidthClass` / `WindowHeightClass`) and shared navigation clearance (`NavigationLayoutState`) across Home, Search, Library, Profile, Settings, Player, Onboarding, Walkthrough, and modal sheets.
* **Persistent Side Navigation Rail**: Introduced `FrostedNavigationRail` on wide and landscape screens with dedicated start clearance, ensuring navigation stays visible in Library, Search, and across keyboard/scroll interactions.
* **Responsive Media Details Split View**: Organized wide and landscape screens into a balanced two-column layout with scrollable `AppTabRow`, non-overlapping quick action tiles, adaptive season/batch controls, and responsive episode rows.

### ⬇️ Persistent Batch Episode Downloads
* **Application-Scoped Coordinator**: Moved multi-episode resolution and queueing into `BatchDownloadCoordinator`, preserving live progress and download states when leaving Media Details and returning later.
* **Redesigned Frosted Download Sheet**: Rebuilt `MultiEpisodeDownloadSheet` with attached frosted glass styling, smoother dropdown transitions, season switcher, episode selection filter, preferred quality selector, and background preflight checks.

### ⚡ Supabase Sync Efficiency & Performance
* **Traffic & Egress Reduction**: Added `SyncEfficiencyPolicy` with a 5-minute auto-pull cooldown and per-domain content hash caching (`profiles`, `settings`, `addons`, `playlists`) to prevent redundant network requests and Free-Tier egress spikes (paired with schema update `004_sync_efficiency_and_addons_rpc.sql`).
* **UI Blur Performance Toggle**: Added a clear **UI Blur** toggle in Appearance Settings so users on lower-end devices can control backdrop blur overhead cleanly.

---

## 🐛 Bug Fixes & Stability
* **Media Details Landscape Episode Stack**: Fixed `AnimatedContent` layout stacking in the wide split Episodes view where the season selector, episode range buttons, episode rows, and pagination controls could overlap.
* **CNCVerse & Stremio Add-on Parsing**: Hardened add-on metadata parsing (`AddonMetaParser`, `HomeCatalogParser`, `MatchScorer`) and improved stream resolution reliability in `StreamsRepository`.
* **Download & Playback Networking**: Improved retry, pause/resume state tracking, and sequential/download error handling across `DownloadEngine`, `DownloadRepository`, and `PlayerPlaybackNetworking`.

---

## 📦 APK Installation & Verification

| Property | Value |
| :--- | :--- |
| **Package (`applicationId`)** | `com.euthopiar` |
| **File Name** | `Euthopiar-v1.2.0-Stable.apk` |
| **File Size** | `30.57 MB` |
| **SHA-256 Checksum** | `8CA7A85300DC6C05EE791A1BCE00490203B82C706A52A5BFE8BC06867227014F` |

---

## 📥 How to Install
1. Download **`Euthopiar-v1.2.0-Stable.apk`** below.
2. Tap the downloaded file and select **Install** (allow *Install unknown apps* if prompted).
3. Existing users on `v1.1.0-Stable` can install directly over the previous version—all local settings, watch history, playlists, and plugins are preserved.
---

# Changelog

