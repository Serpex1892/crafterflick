# Crafter Flick

Client-side Fabric mod for Minecraft 1.21.4, 1.21.5 and 1.21.11. Needs Fabric Loader and Fabric API.

## Use
1. Hold a **bone** and left click a block for point A, then another block for point B.
2. `/crafter edit`: click the slots that should be off.
3. `/crafter start`. The mod opens each crafter, sets the slots, closes it and walks to the next one.

The area is shown as a red grid while you hold the bone or the mod is running. Point A is green, point B is blue.
Crafters: yellow = to do, white = working on it, green = done, pink = problem (item in a slot, or no response).

Walking: it steps up one block, drops at most three, and avoids gaps, water, lava and fire.
It does not open doors, climb ladders or fly. Press A, S or D to steer yourself.
Closing a crafter it opened (Esc) pauses the mod.

| Command | What it does |
|---|---|
| `/crafter` | Shows status, pattern and speed |
| `/crafter edit` | Opens the crafter pattern screen |
| `/crafter start` | Starts, or resumes after a pause |
| `/crafter pause` | Pauses and keeps progress; again to resume |
| `/crafter stop` | Stops and forgets progress |
| `/crafter speed <1-10>` | 1 is slow, 10 is as fast as possible |

Keys (Options > Controls > Key Binds > Crafter Flick): Start `K`, Pause / Resume `J`, Stop `H`, Edit pattern (not set).

Pattern, speed and area are saved in `config/crafterflick.json`.

## Build
Install Java 25 (JDK), then run `gradlew.bat build` on Windows or `sh gradlew build` on Mac and Linux.
The three mods appear in `jars/`. Put the one for your Minecraft version in your `mods` folder.

Without installing Java: upload this folder to a GitHub repository, including the hidden `.github` folder.
The jars appear under Actions > build > crafterflick-jars.
