# Release jar

The jar in this folder is the exact file that passed the release checks (docs/TESTING.md) and is the one uploaded to CurseForge.
It is not rebuilt by GitHub: the build needs Minecraft, NeoForge and other mods' jars, which are not kept in this repository.

To put out a version:
1. Set the version in `src/main/resources/META-INF/neoforge.mods.toml`.
2. Build and test, then copy the tested jar here and run `sha256sum riftwalk-*.jar > SHA256SUMS` in this folder.
3. Add `docs/CHANGELOG-<version>.md`.
4. Merge to main, then push a tag `v<version>` (for example `v1.0.0`). The Release workflow makes the GitHub release with the jar and the source zip.
