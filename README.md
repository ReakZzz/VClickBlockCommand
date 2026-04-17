# V-ClickBlockCommand

A simple Bukkit/Spigot plugin that lets server operators assign commands to in-game blocks. When a player clicks a registered block, the configured command(s) execute as either the player or the console.

## Features

- Register clickable blocks via `/ClickBlockCommand create <name>`
- Add multiple commands to a block
- Choose command execution context: console (`-c`) or player (`-p`)
- Remove individual commands or clear all commands from a block
- Delete block command bindings
- Reload configuration and block data without restarting the server
- Permission-based access control for every command

## Installation

1. Build the plugin with Maven:
   
   ```bash
   mvn clean package
   ```

2. Copy the resulting JAR from `target/` to your server's `plugins/` folder.
3. Start or reload the server.
4. The plugin will create default `config.yml` and `blocks.yml` in `plugins/V-ClickBlockCommand/` if they do not exist.

## Commands

The plugin registers the following command and aliases:

- `/ClickBlockCommand` 
- `/cbc`

### Subcommands

- `/ClickBlockCommand create <name>`
  - Enter registration mode and click a block to bind it.
- `/ClickBlockCommand addcmd <name> <-c|-p> <command...>`
  - Add a command to the named block.
  - `-c` executes as console, `-p` executes as the player.
- `/ClickBlockCommand removecmd <name> <cmd-id|allcmd>`
  - Remove a specific command or all commands from a block.
- `/ClickBlockCommand delete <name>`
  - Delete the block command entry entirely.
- `/ClickBlockCommand list`
  - Show all registered block commands.
- `/ClickBlockCommand info <name>`
  - Show details for a specific block command.
- `/ClickBlockCommand reload`
  - Reload configuration and saved block data.

## Permissions

- `vcbc.*` — grants all plugin permissions
- `vcbc.create`
- `vcbc.addcmd`
- `vcbc.removecmd`
- `vcbc.delete`
- `vcbc.list`
- `vcbc.info`
- `vcbc.reload`

> By default, all permissions are set to `op` in `plugin.yml`.

## Configuration

The plugin uses `config.yml` for settings and messages. Key settings include:

- `cooldown` — seconds between clicks on blocks
- `trigger-action` — `RIGHT_CLICK`, `LEFT_CLICK`, or `BOTH`
- `cancel-interaction` — whether clicking a block cancels the default interaction
- `cooldown-actionbar` — show cooldown on action bar
- `prefix` — message prefix used by the plugin

Message templates support color codes (`&`) and placeholders like `{player}`, `{block}`, `{name}`, and `{remaining}`.

## Data Storage

Block bindings are stored in `blocks.yml` inside the plugin folder.

## License

See the plugin source or repository for license details.
