# COLOSSUS — Nuvio Alpha fork

COLOSSUS is a GPL-3.0 derivative of se7enfloor/NuvioAlpha, based on commit 68ad8533d26230901267e33b07cffc81e0334ae3. The NuvioTV package namespace and upstream feature implementations are retained. The install identity is com.colossus.tv. This is not the standalone com.colossus.gamestest prototype.

## Changes
- COLOSSUS name across supported locales, original user-owned rock titan branding and silent animated GIF startup.
- Games is a root destination in Alpha's existing NavHost and both sidebar layouts. Home, Discover, Library, settings, player and Live TV implementations remain upstream.
- Native game import through Android's file picker; copies originals into app-owned shared media storage. Atomic persistent game index; confirmed deletion affects imported copies only.
- NES, SNES, Genesis, GB, GBC and GBA system/core mappings.
- Download Covers retrieves Libretro box-art listings and individual cover PNGs without account credentials. It uses exact filenames first, then conservative title normalization and region preference; unrelated titles are not fuzzy-matched. Downloaded covers survive restarts and are skipped. GitHub listing cache lasts seven days. Pause takes effect after the current network request.
- Games launch the installed RetroArch variant using explicit ROM and LIBRETRO intent extras. Missing installation, missing file and rejected intent produce visible errors. Actual core availability/accessibility can only be validated on the device.
- Cloud client construction safely supports an unconfigured local build: auth reports signed out, cloud requests are blocked, and onboarding clearly offers local continuation. No fake account or configured remote service is represented.
- Alpha's updater is disabled so it cannot overwrite this fork with Alpha releases.

## Configuration
The public Alpha source does not contain its hosted backend settings. Cloud account sync is unavailable until NUVIO_SUPABASE_URL and NUVIO_SUPABASE_ANON_KEY and the appropriate login URLs are configured in local.properties or a custom server is configured. Local profiles, addons, player, Live TV setup and Games do not constitute a configured cloud account. Some optional upstream services also require their own API configuration. Add your TMDB key through the existing settings. No channels, movies, ROMs, BIOS or account credentials are included.

The phone test build uses arm64-v8a, debug signing and the full flavor. The optional DV7/libdovi native bridge is disabled in the build workspace; bundled decoders are retained. TV-specific portions of Alpha have not all been adapted to touch, and Shield focus, storage permissions, RetroArch launching, playback and cloud interoperability still require device validation.

## Build
JDK 21, Gradle wrapper 8.13, Android SDK platform 36 and build-tools 36 are required. Native Usenet prebuilts are downloaded with upstream checksum verification. Keep USE_LOCAL_FFMPEG_DECODER=false to use the bundled decoder. The optional source decoder module is only included when explicitly requested. Set local.properties SDK path and any service settings; local properties and signing keys are not included in exported source.

Run ./gradlew :app:assembleFullDebug -PtestAbi=arm64-v8a. Use -PtestAbi=armeabi-v7a for a 32-bit Android TV test. Match the test APK ABI to the target Android installation. Preserve your signing key privately for compatible updates. Release signing and remote GitHub hosting are not provisioned.

## Validation
Conservative filename matcher: seven checks for exact/normalized titles, region selection, accent normalization and rejection of unrelated sequels. A live NES catalog lookup matched Contra, Ice Hockey, Mike Tyson's Punch-Out!! and River City Ransom; one cover PNG was downloaded and its signature/dimensions verified. These are host checks, not on-device evidence. The full Android build result is recorded separately when available.

Artwork source: https://github.com/libretro-thumbnails/libretro-thumbnails and its system repositories. Covers remain the property of their respective owners; retain source credits. Upstream code credits and GPL-3.0 license remain in README.md and LICENSE.
