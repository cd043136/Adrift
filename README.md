# Adrift

Odin addon focused mainly on Rift & vampire slayer features. Modrinth link: https://modrinth.com/mod/adrift-sb

> Requires [Odin](https://modrinth.com/mod/odin)

| Minecraft | Odin   |
|-----------|--------|
| ~~26.1~~ (deprecated)      | ~~0.3.4+~~ |
| 26.2      | 0.3.6+ |
| 26.3      | 0.4.2+ |

On 26.3, open the settings with `/adrift` or `/ad`. Odin's click GUI no longer shows addon modules. You can also set a keybind under `Adrift ClickGUI`.

## Features

<details>
<summary>Announce Mania</summary>

### Announce Mania
Announce when you reach specific mania phase(s), useful for lootsharing
</details>

<details>
<summary>Boss Highlight</summary>

### Boss Highlight
- Dynamic highlight, including a custom boss render
- Support for people's boss

![](https://cdn.modrinth.com/data/KMvVDXMP/images/ee27ae0ead5a62f599279ad007ed6ab23f8a03eb.png)

</details>

<details>
<summary>Frozille Helper</summary>

### Frozille Helper
- Highlights the ice cage a Frozille traps itself in, so it stands out from the ice around it
</details>

<details>
<summary>Health Warning</summary>

### Health Warning
- Alerts you when your health is critically low
</details>

<details>
<summary>Mania Helper</summary>

### Mania Helper
- Renders your mania pattern fully, fixes a bug where some blocks do not change colours during mania
- Also prevents you from dying in mania if someone's griefing your boss

![](https://cdn.modrinth.com/data/KMvVDXMP/images/dd7ad4147b1bc62698ae68d843fa93b7d0584710.png)
</details>

<details>
<summary>Scribe Helper</summary>

### Scribe Helper
- If there are no players within 36 blocks of a scribe during its coal phase it skips it completely, this just helps visualise that
- Changes colour when another player is inside that radius, or once its beam phase is over and it can be killed
</details>

<details>
<summary>Slayer Drops</summary>

### Slayer Drops
- Rename bundle drops to "The One IV Bundle"
- Copy rare drops
- Send rare drops to party chat
</details>

<details>
<summary>Spectral Landing</summary>

### Spectral Landing
- Shows where your boss will land after its SPECTRAL hop, about half a second before it touches down
- The box is faded while it's a rough guess and turns solid once the spot is pinned down
- Trail that follows the boss through the hop and fades out after it lands
- Optional line from the boss to the landing spot, and support for other people's boss
</details>

<details>
<summary>Vampire Helper</summary>

### Vampire Helper

- **Announce spawn**
  - Sends in party chat when your boss spawns, useful for lootsharing
- **Ichor line**
  - Draws an indicator from boss to ichor so you don't miss it
  - Support for other people's boss
- **Boss HUD**
  - Movable HUD with your boss's timer, attacks, name and HP
  - Choose which elements to show (timer, Mania, Twinclaws, Spectral, Resurrect, name, HP, ...)
  - Option to hide the vanilla nametag above your boss so only the HUD shows

![](https://cdn.modrinth.com/data/KMvVDXMP/images/e37d2bd5825b46dd285f70a093f66b66fd892ccc.png)
</details>

<details>
<summary>Splits</summary>

### Splits

- Boss phase timer (damage, mania)
- Track & reset PB
- Option to send boss times in party chat
</details>

## TODO
- Add images to README
- Clotgoyles
  - Custom rendering
  - Ground skull alert/indicator
  - Nearby indicator
- Damage counter?

## Development

> slop, for ai agents, if you want to tinker with the code yourself

Every supported Minecraft version is built from the same `src/` with [Stonecutter](https://stonecutter.kikugie.dev/).
Version-specific code is wrapped in comments such as `//? if >=26.3 {`, and per-version dependencies
(Fabric API, Odin, ...) live in `stonecutter.properties.toml`.

- `./gradlew buildAll` builds every version into `build/libs/odinver/`; `./gradlew :26.2:build` builds one.
- `./gradlew "Set active project to 26.2"` switches `src/` (and the IDE classpath) to another version.
- Run `./gradlew "Reset active project"` before committing, so `src/` is committed in its 26.3 state.
- Mixins that only exist on some versions are registered in `AdriftMixinPlugin` rather than `adrift.mixins.json`.
