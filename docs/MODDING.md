# Making mods for Silica

A Silica mod is a small jar. It talks to Silica's mod API (`dev.betavk.api`), which names no Minecraft class, so **one jar works on every version
Silica runs**, from Alpha to Beta. The same guide is at https://silicalauncher.xyz/mods.

> Mods run with full access to your Mac. Only install ones from people you trust, and say what yours does.

## Your first mod, in two commands

You need Silica installed and set up (the build uses its Java and its `hooks.jar`).

```bash
curl -fsSLO https://silicalauncher.xyz/new-mod.sh && sh new-mod.sh my-mod
```

```bash
cd my-mod && sh build.sh install
```

Start the game. The mod shows your position in the corner and answers `/hello`. It is listed under **Mods > Community mods**, where it can be
switched off.

## What is in a mod

```
my-mod/
  silica.mod.properties    id, name, version, author, description, main, api
  src/MyMod.java           implements dev.betavk.api.SilicaMod
  build.sh                 compiles and packs out/my-mod.jar
```

`main` is the full name of the class that implements `SilicaMod`. `api` is the lowest API version the mod needs.

```java
public final class MyMod implements SilicaMod {
    @Override public void onLoad(Silica silica) {
        silica.onKey(34, () -> {                       // G
            var p = silica.player();
            if (p != null) silica.message("You are at " + (int) p.x() + ", " + (int) p.z());
        });
    }
}
```

## The API (version 1)

| Call | What it does |
|---|---|
| `onTick(task)` | 20 times a second |
| `onHud(hud -> ...)` | Draw each frame: `hud.text`, `hud.rect`, `hud.textWidth`, `hud.width`, `hud.height` |
| `onKey(code, task)` | A key pressed in the world. LWJGL 2 codes (B 48, M 50, G 34, H 35) |
| `onCommand(name, words -> ...)` | Answers `/name`, in single player and on servers (only the player sees it) |
| `onWorldJoin(task)` | A world was entered |
| `player()` | `x, y, z, yaw, pitch, health`; `y` is the feet. `null` outside a world |
| `blockId(x, y, z)`, `blockData(x, y, z)` | Read the world |
| `setBlock(x, y, z, id, data)` | Change it. Single player only |
| `worldTime()` | Ticks; a day is 24000 |
| `texturePack()` | File name of the texture pack in use, or `Default` |
| `textureSize()` | Pixels across a terrain tile: 16, or more with a sharper pack |
| `connectedTextures()` | Whether glass and bookshelves are joining up (the Connected Textures mod) |
| `setConnectedTextures(on)` | Switch the joining on or off, like the Video Settings button |
| `message(text)` | A chat line only the player sees |
| `dataDir()` | The mod's own folder for saved files |
| `log(text)` | The game log, shown on the launcher's Advanced page |
| `gameVersion()` | Such as `b1.7.3` |

Everything runs on the game thread, so keep it quick and do slow work (files, network) on your own thread. A mod that throws is switched off until
the next launch, and the error is in the log. The API only grows: what is listed here keeps working.

Not there yet: new blocks, items, mobs, recipes and world generation. Open an issue with what your mod needs.

## Porting a mod you already have

**Right now, with no code changes (Beta 1.7.3 jar mods).** In the launcher: **Mods > Add a classic mod...**, and pick the mod's `.zip` or `.jar`.
Select several at once if it needs ModLoader. Silica lays them over a copy of your game, checks the result against its patches and makes a new
instance; your normal game is untouched. The check says what will and will not work. Mods that rewrite the renderer (OptiFine, shaders) will not.

**Properly, as a Silica mod.** Do this to have it work on every version and survive updates.

| Classic habit | Silica |
|---|---|
| ModLoader `OnTickInGame` | `onTick` |
| Drawing in `GuiIngame` | `onHud` |
| `ModLoader.RegisterKey` / `Keyboard.isKeyDown` | `onKey` |
| Editing `GuiChat` for commands | `onCommand` |
| `mc.thePlayer.posX` | `player().x()` |
| `world.getBlockId` / `setBlockAndMetadataWithNotify` | `blockId` / `setBlock` |
| `mc.thePlayer.addChatMessage` | `message` |

## Sharing

Give people the jar. They choose **Mods > Open mods folder**, drop it in, and launch. Each instance has its own `silica-mods` folder.
