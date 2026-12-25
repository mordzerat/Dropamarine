# Contributing to Dropamarine

Help is welcome: bug reports, ideas, texts, artwork and code.

## Before your first change

1. Read the [contributor agreement](CONTRIBUTOR-AGREEMENT.md). In short: what you contribute belongs
   to Dropamarine for good and cannot be taken back. You are named as a contributor, and you may keep
   using your own work in any way you like.
2. Add your line to [CONTRIBUTORS.md](CONTRIBUTORS.md) in your first pull request. It is your
   signature; without it a change cannot be accepted, and the check "Signature" stays red.

For a larger change, open an issue first, so that nobody works for nothing.

## Report a bug

Say what you did, what happened and what you expected. Include your Dropamarine, Starsector and
Nexerelin versions, your other mods, and the error from `starsector-core/starsector.log`. Remove
personal folder names from the log first.

## Set up and check

You need Windows, PowerShell 7, JDK 17 and Starsector 0.98.5a-RC10. Nexerelin is optional.

```powershell
./build.ps1 -Test
```

Use `-Game` and `-Jdk` if Starsector or the JDK is not in its default folder.
[Development](docs/DEVELOPMENT.md) has the details. The tests need
the installed game, so GitHub does not run them. Run them yourself before you open a pull request.

## What a change needs

- It works both with and without Nexerelin, and it leaves Nexerelin's own invasions alone.
- It has a test if it changes how battles or the campaign behave.
- It covers one topic, and the pull request says what changes for the player.
- It contains no passwords, keys, private addresses or folders of your computer.
- It contains no files from Starsector or other mods. Load those from the installed game instead.
- Parts from someone else are named with their source and license, and so are parts an AI tool wrote.

Code counts only in a pull request. Please do not post code in issues or comments; it cannot be used
from there.
