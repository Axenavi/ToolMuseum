<img src="assets/icon.png" width="128" alt="">

# ToolMuseum

[![Build](https://github.com/Axenavi/ToolMuseum/actions/workflows/build.yml/badge.svg)](https://github.com/Axenavi/ToolMuseum/actions/workflows/build.yml)

A Paper plugin that shows tools as 3D objects in item frames, counts every block they break, and keeps them from ever breaking for good.

## How it works

The plugin counts every block a tool breaks, for each kind of block. It works with pickaxes, axes, shovels, hoes, swords and shears. Counting starts with the first block a tool breaks after the plugin is installed, and blocks broken in creative mode do not count.

### 3D showcase

Put a tool in an item frame, and it becomes a slowly turning 3D object. Look at it to see its durability, how many blocks it has broken and its top three. Only players who look at it see the text.

- Right-click it for the full list of blocks.
- Hit it to get the tool back, like with any item frame.
- Armor, bows, crossbows and elytra work too. They show their durability, but no blocks.
- Sneak while you put a tool in a frame to keep the normal look. Frames that were filled before version 1.1.0 stay as they are.

### Tools that never break

A tool stops at its last point of durability instead of disappearing. It then looks broken and cannot be used until it is mended or repaired. Mending, anvils, grindstones and crafting all work.

The broken look comes from a small resource pack that players are offered when they join. It is downloaded from this project's GitHub page. Players who say no see normal tools. If you already have your own resource pack, both work together.

### Museum

`/museum` opens a menu with a player's favorite tools. Every tool shows its current durability, for example `1,204 / 1,561`, and its most broken blocks. Click it for the full list.

- Click a tool in your inventory to add it, or use `/museum add`. Right-click one to take it back, exactly as it was.
- Visit other players with `/museum <player>`. Only the owner can change a museum.

## Requirements

- Paper 1.21.4 or newer (tested on 1.21.4, 26.3 and 26.4.1)
- Java 21 for Paper 1.21, or Java 25 for Paper 26

## Install

1. Download the `ToolMuseum` jar from the [latest release](https://github.com/Axenavi/ToolMuseum/releases/latest).
2. Copy it into your server's `plugins` folder.
3. Restart the server.

To build and test it yourself, run `mvn package`. The jar is created in `target`.

## Commands

| Command | Permission | Default | What it does |
| --- | --- | --- | --- |
| `/museum` | `toolmuseum.use` | Everyone | Opens your museum. |
| `/museum add` | `toolmuseum.use` | Everyone | Puts the tool in your hand in your museum. |
| `/museum tool` | `toolmuseum.use` | Everyone | Shows the durability and blocks of the tool in your hand. |
| `/museum <player>` | `toolmuseum.view` | Everyone | Visits the museum of another player. |
| `/museum reload` | `toolmuseum.reload` | Operators | Applies changes to `config.yml` without a restart. If the file has a mistake, the old settings stay. |

Players with `toolmuseum.showcase` can make 3D showcases. Everyone has it by default.

## Configuration

Edit `plugins/ToolMuseum/config.yml`, then run `/museum reload`:

| Setting | Default | What it does |
| --- | --- | --- |
| `tools-never-break` | `true` | Tools stop at their last point of durability instead of breaking. |
| `resource-pack` | `true` | Offers players the look for broken tools. |
| `frame-showcase` | `true` | Shows tools, armor, bows and elytra in item frames as 3D objects. |
| `showcase-spins` | `true` | Turns the 3D tools slowly. |
| `keep-broken-tools` | `true` | Only if `tools-never-break` is off: puts tools in the museum when they break. They cannot be taken back. |
| `min-blocks` | `100` | Broken tools that broke fewer blocks than this are not kept. |
| `max-tools` | `45` | How many tools fit in one museum, up to 45. |
| `check-for-updates` | `true` | Looks for a newer version when the server starts. |

Coming from 1.0.0? The new settings are on even if your `config.yml` does not have them yet. Add a line from the table to change one.

Museums and block counts are saved in `plugins/ToolMuseum/museum.db`. Include that file in your backups, because the tools in it are not saved anywhere else.

## Update notices

On startup, the plugin looks at this repository's latest release page. If there is a newer version, it says so in the console and to players with `toolmuseum.update` (operators by default). It never downloads anything.

## License

[MIT](LICENSE)

The textures in `resource-pack` are original drawings and have the same license.
