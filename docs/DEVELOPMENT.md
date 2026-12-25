# Development

To send a change, read [CONTRIBUTING.md](../CONTRIBUTING.md) first.

## Build

You need PowerShell 7, JDK 17 and Starsector 0.98.5a-RC10. Nexerelin is optional. Run these from the repository root, with `-Game` or `-Jdk` for custom paths:

```powershell
./build.ps1 -Test
./build.ps1 -Test -Package
```

The first command runs the tests. The second also writes the installable ZIP and its checksum to `release/`. Add `-Benchmark` to render sample battles into `build/`.

The tests simulate the campaign. Try raids and invasions in a real one, with and without Nexerelin, before a release.

## Artwork and sound

The finished files are in the repository, so you only need this to change them. The scripts in `tools` rebuild them: run the Java files with JDK 17 and the Python files with Blender 5.2, for example:

```powershell
& 'C:\Program Files\Blender Foundation\Blender 5.2\blender.exe' --background --factory-startup --python-exit-code 1 --python tools/Forces.py
```

## Further reading

[Starsector Wiki](https://starsector.wiki.gg/) · [Modding guide](https://starsector.wiki.gg/wiki/Modding)
