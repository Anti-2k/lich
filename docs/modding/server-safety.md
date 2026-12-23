# Lich and servers

Lich's core is built so that a player on a public server looks like a normal vanilla or Forge client: no extra packets,
no changed movement, no changed timing. These are rules for the loader, not for mods: Lich doesn't restrict or check
what a mod changes, and what a mod does is between its author, its players and the servers they play on.

(The full rationale is [DOCS.md §6](https://github.com/Anti-2k/lich/blob/main/DOCS.md#6-public-server-safety-hard-requirement).)

## What Lich itself never changes

With no Lich mods installed, the game is byte for byte what vanilla or Forge would run on Java 25, apart from the
branding lines, its logo on Forge's loading screen, Lich's parts of crash reports and the Mods screen with its buttons. Lich's core and its hooks never change:

- player movement and physics code;
- the 20 TPS client tick timer;
- attack, dig and use timing (`PlayerControllerMP`);
- packet send order, rate and content;
- rotation math;
- `MathHelper` (its sine table is part of the physics, so the client's movement stays vanilla's);
- keep-alive handling and entity interaction.

What Lich does change for itself stays on the client: rendering and GUI (the branding lines, the loading screen's logo, the Mods screen), crash reports, audio, resource loading,
client-only caches, threading of client-only work, memory use and garbage collection.

## Identity

Lich does not disguise a client or announce itself: its client brand stays whatever the underlying game sends
(`vanilla`, or `fml,forge`), Lich registers no plugin channels, and it adds no packets.

## What the API's hooks can change

A hook is woven only when a loaded mod lists it, and the hooks into the areas above observe without changing them:

| API | What a listener can change |
|---|---|
| Render, HUD, fog, FOV, tooltip, screen-button events | What this client draws |
| `ChatEvents.RECEIVE` | What this client *shows*, not what the server sent or receives |
| `SoundEvents.PLAY` | Local audio |
| `PlayerEvents.ATTACK` | Nothing: it is observe-only, and the attack has already been sent |
| `ClientTickEvents` | Nothing in the tick itself; the listeners run inside the game's tick |
| `InputEvents.MOUSE`, `ScreenEvents` input | Input can be cancelled: the game then skips it, as if it never happened |

There is no packet send/modify API yet. When there is one, it will be separate and labelled as such. Mixins and access
wideners reach anything in the game, these areas included.
