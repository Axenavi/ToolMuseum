<img src="assets/icon.png" width="128" alt="">

# ToolMuseum

[![Build](https://github.com/Axenavi/ToolMuseum/actions/workflows/build.yml/badge.svg)](https://github.com/Axenavi/ToolMuseum/actions/workflows/build.yml)

A Paper plugin that gives every player a museum for their tools, with their durability and every block they have broken.

## How it works

The plugin counts every block a tool breaks, for each kind of block. `/museum` opens a player's showcase, where every tool shows:

- its current durability, for example `1,204 / 1,561`
- how many blocks it has broken in total, and its top five
- a full list with every kind of block and its number, when you click it

Tools get there in two ways:

- **Tools that break** come to the museum by themselves. They stay there as a memory and cannot be taken back.
- **Tools that still work** can be added by clicking them while the museum is open, or with `/museum add`. Right-click one to take it back, exactly as it was.

It works with pickaxes, axes, shovels, hoes, swords and shears. Other players can visit a museum with `/museum <player>`, but only its owner can change it.

Counting starts with the first block a tool breaks after the plugin is installed. Blocks broken in creative mode do not count.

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

## Configuration

Edit `plugins/ToolMuseum/config.yml`, then run `/museum reload`:

| Setting | Default | What it does |
| --- | --- | --- |
| `keep-broken-tools` | `true` | Puts tools in the museum when they break. |
| `min-blocks` | `100` | Broken tools that broke fewer blocks than this are not kept. |
| `max-tools` | `45` | How many tools fit in one museum, up to 45. |
| `check-for-updates` | `true` | Looks for a newer version when the server starts. |

Museums and block counts are saved in `plugins/ToolMuseum/museum.db`. Include that file in your backups, because the tools in it are not saved anywhere else.

## Update notices

On startup, the plugin looks at this repository's latest release page. If there is a newer version, it says so in the console and to players with `toolmuseum.update` (operators by default). It never downloads anything.

## License

[MIT](LICENSE)
