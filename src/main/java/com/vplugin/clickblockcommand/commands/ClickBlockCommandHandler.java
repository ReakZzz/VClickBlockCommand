package com.vplugin.clickblockcommand.commands;

import com.vplugin.clickblockcommand.VClickBlockCommand;
import com.vplugin.clickblockcommand.managers.ConfigManager;
import com.vplugin.clickblockcommand.models.BlockCommand;
import com.vplugin.clickblockcommand.models.CommandEntry;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Handles all /ClickBlockCommand (alias: /cbc) subcommands and tab completion.
 *
 * Subcommands:
 *   create <name>                         — Enter registration mode (player only)
 *   addcmd <name> <-c|-p> <command...>    — Append a command to a block
 *   removecmd <name> <cmd-id|allcmd>      — Remove one or all commands
 *   delete <name>                         — Remove a block command entirely
 *   list                                  — Show all block commands
 *   info <name>                           — Show details of a block command
 *   reload                                — Reload config and blocks data
 */
public class ClickBlockCommandHandler implements CommandExecutor, TabCompleter {

    private final VClickBlockCommand plugin;

    public ClickBlockCommandHandler(VClickBlockCommand plugin) {
        this.plugin = plugin;
    }

    // ─── Command Dispatch ────────────────────────────────────────────────────────

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "create"    -> handleCreate(sender, args);
            case "addcmd"    -> handleAddCmd(sender, args);
            case "removecmd" -> handleRemoveCmd(sender, args);
            case "delete"    -> handleDelete(sender, args);
            case "list"      -> handleList(sender);
            case "info"      -> handleInfo(sender, args);
            case "reload"    -> handleReload(sender);
            default          -> sendHelp(sender);
        }
        return true;
    }

    // ─── Subcommand Handlers ────────────────────────────────────────────────────

    /**
     * /ClickBlockCommand create <name>
     * Puts the player in "pending" mode — next block click registers that block.
     */
    private void handleCreate(CommandSender sender, String[] args) {
        if (!requirePlayer(sender)) return;
        if (!requirePermission(sender, "vcbc.create")) return;
        if (!requireArgs(sender, args, 2, "/ClickBlockCommand create <name>")) return;

        Player player = (Player) sender;
        String name = args[1];

        // Validate name: no spaces, no special YAML-breaking characters
        if (!name.matches("[a-zA-Z0-9_\\-]+")) {
            sender.sendMessage(prefix() + ChatColor.RED + "Name may only contain letters, numbers, underscores and hyphens.");
            return;
        }

        if (plugin.getBlockManager().getBlock(name) != null) {
            sender.sendMessage(prefix() + ChatColor.RED + "A block command named '"
                    + ChatColor.YELLOW + name + ChatColor.RED + "' already exists!");
            return;
        }

        plugin.getBlockClickListener().addPending(player.getUniqueId(), name);

        ConfigManager cfg = plugin.getConfigManager();
        sender.sendMessage(prefix() + cfg.format(cfg.getMsgClickToRegister(), "name", name));
        sender.sendMessage(ChatColor.GRAY + "(Right-click or left-click any block within 60 seconds.)");

        // Auto-cancel pending state after 60 seconds if player never clicks
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (plugin.getBlockClickListener().hasPending(player.getUniqueId())) {
                plugin.getBlockClickListener().removePending(player.getUniqueId());
                if (player.isOnline()) {
                    player.sendMessage(prefix() + ChatColor.RED + "Block registration for '"
                            + ChatColor.YELLOW + name + ChatColor.RED + "' timed out.");
                }
            }
        }, 60 * 20L);
    }

    /**
     * /ClickBlockCommand addcmd <name> <-c|-p> <command...>
     * Appends a console (-c) or player (-p) command to the named block.
     * The command can contain spaces (everything after the type flag is the command).
     */
    private void handleAddCmd(CommandSender sender, String[] args) {
        if (!requirePermission(sender, "vcbc.addcmd")) return;
        if (!requireArgs(sender, args, 4, "/ClickBlockCommand addcmd <name> <-c|-p> <command>")) return;

        String name      = args[1];
        String typeFlag  = args[2].toLowerCase();
        String cmdStr    = String.join(" ", Arrays.copyOfRange(args, 3, args.length));

        BlockCommand bc = getBlockOrWarn(sender, name);
        if (bc == null) return;

        CommandEntry.CommandType type = switch (typeFlag) {
            case "-c" -> CommandEntry.CommandType.CONSOLE;
            case "-p" -> CommandEntry.CommandType.PLAYER;
            default   -> null;
        };

        if (type == null) {
            sender.sendMessage(prefix() + ChatColor.RED + "Invalid type flag! Use "
                    + ChatColor.YELLOW + "-c" + ChatColor.RED + " (Console) or "
                    + ChatColor.YELLOW + "-p" + ChatColor.RED + " (Player).");
            return;
        }

        int id = bc.addCommand(type, cmdStr);
        plugin.getBlockManager().saveBlocks();

        ConfigManager cfg = plugin.getConfigManager();
        String typeLabel  = type == CommandEntry.CommandType.CONSOLE
                ? ChatColor.AQUA + "Console" : ChatColor.YELLOW + "Player";

        sender.sendMessage(prefix() + cfg.format(cfg.getMsgCmdAdded(),
                "type", typeLabel + ChatColor.RESET,
                "id",   id,
                "name", name));
        sender.sendMessage(ChatColor.GRAY + "  Command: " + ChatColor.WHITE + cmdStr);
    }

    /**
     * /ClickBlockCommand removecmd <name> <cmd-id|allcmd>
     * Removes a specific command by its numeric ID, or clears all commands.
     */
    private void handleRemoveCmd(CommandSender sender, String[] args) {
        if (!requirePermission(sender, "vcbc.removecmd")) return;
        if (!requireArgs(sender, args, 3, "/ClickBlockCommand removecmd <name> <cmd-id|allcmd>")) return;

        String name   = args[1];
        String target = args[2];

        BlockCommand bc = getBlockOrWarn(sender, name);
        if (bc == null) return;

        ConfigManager cfg = plugin.getConfigManager();

        if (target.equalsIgnoreCase("allcmd")) {
            bc.clearCommands();
            plugin.getBlockManager().saveBlocks();
            sender.sendMessage(prefix() + cfg.format(cfg.getMsgCmdAllRemoved(), "name", name));
            return;
        }

        // Numeric ID
        try {
            int id = Integer.parseInt(target);
            if (bc.removeCommand(id)) {
                plugin.getBlockManager().saveBlocks();
                sender.sendMessage(prefix() + cfg.format(cfg.getMsgCmdRemoved(), "id", id, "name", name));
            } else {
                sender.sendMessage(prefix() + cfg.format(cfg.getMsgCmdNotFound(), "id", id, "name", name));
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(prefix() + ChatColor.RED + "Invalid argument! Provide a numeric ID or 'allcmd'.");
        }
    }

    /**
     * /ClickBlockCommand delete <name>
     * Completely removes a block command entry.
     */
    private void handleDelete(CommandSender sender, String[] args) {
        if (!requirePermission(sender, "vcbc.delete")) return;
        if (!requireArgs(sender, args, 2, "/ClickBlockCommand delete <name>")) return;

        String name = args[1];
        ConfigManager cfg = plugin.getConfigManager();

        if (plugin.getBlockManager().deleteBlock(name)) {
            sender.sendMessage(prefix() + cfg.format(cfg.getMsgBlockDeleted(), "name", name));
        } else {
            sender.sendMessage(prefix() + cfg.format(cfg.getMsgBlockNotFound(), "name", name));
        }
    }

    /**
     * /ClickBlockCommand list
     * Displays all registered block commands with their locations and command counts.
     */
    private void handleList(CommandSender sender) {
        if (!requirePermission(sender, "vcbc.list")) return;

        Collection<BlockCommand> blocks = plugin.getBlockManager().getAllBlocks();

        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        sender.sendMessage(ChatColor.YELLOW + "  V-ClickBlockCommand " + ChatColor.GRAY + "— Block List ("
                + ChatColor.WHITE + blocks.size() + ChatColor.GRAY + ")");
        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        if (blocks.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "  No block commands have been created yet.");
            sender.sendMessage(ChatColor.GRAY + "  Use " + ChatColor.YELLOW + "/cbc create <name>"
                    + ChatColor.GRAY + " to get started.");
        } else {
            for (BlockCommand bc : blocks) {
                Location loc = bc.getLocation();
                sender.sendMessage(ChatColor.YELLOW + "  " + bc.getName()
                        + ChatColor.GRAY + " | " + ChatColor.WHITE + bc.getCommands().size() + " cmd(s)"
                        + ChatColor.GRAY + " | " + loc.getBlockX() + ", " + loc.getBlockY() + ", "
                        + loc.getBlockZ() + " (" + loc.getWorld().getName() + ")");
            }
        }

        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    }

    /**
     * /ClickBlockCommand info <name>
     * Shows detailed information about a block command, including all registered commands.
     */
    private void handleInfo(CommandSender sender, String[] args) {
        if (!requirePermission(sender, "vcbc.info")) return;
        if (!requireArgs(sender, args, 2, "/ClickBlockCommand info <name>")) return;

        String name = args[1];
        BlockCommand bc = getBlockOrWarn(sender, name);
        if (bc == null) return;

        Location loc = bc.getLocation();

        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        sender.sendMessage(ChatColor.YELLOW + "  Block: " + ChatColor.WHITE + bc.getName());
        sender.sendMessage(ChatColor.GRAY + "  World: " + ChatColor.WHITE + loc.getWorld().getName());
        sender.sendMessage(ChatColor.GRAY + "  Pos:   " + ChatColor.WHITE
                + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
        sender.sendMessage(ChatColor.GRAY + "  Commands (" + bc.getCommands().size() + "):");

        if (bc.getCommands().isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "    (no commands — add with /cbc addcmd)");
        } else {
            for (CommandEntry cmd : bc.getCommands()) {
                boolean isConsole = cmd.getType() == CommandEntry.CommandType.CONSOLE;
                String typeTag = isConsole
                        ? ChatColor.AQUA + "[C]" : ChatColor.YELLOW + "[P]";
                sender.sendMessage(ChatColor.GRAY + "    #" + cmd.getId()
                        + " " + typeTag + ChatColor.WHITE + " " + cmd.getCommand());
            }
        }
        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        sender.sendMessage(ChatColor.GRAY + "  Legend: " + ChatColor.AQUA + "[C] " + ChatColor.GRAY
                + "= Console  " + ChatColor.YELLOW + "[P] " + ChatColor.GRAY + "= Player");
        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    }

    /**
     * /ClickBlockCommand reload
     * Reloads config.yml and blocks.yml.
     */
    private void handleReload(CommandSender sender) {
        if (!requirePermission(sender, "vcbc.reload")) return;

        plugin.getConfigManager().load();
        plugin.getBlockManager().loadBlocks();
        sender.sendMessage(prefix() + plugin.getConfigManager().getMsgReloaded());
    }

    // ─── Help ───────────────────────────────────────────────────────────────────

    private void sendHelp(CommandSender sender) {
        if (!hasAnyPermission(sender)) {
            sender.sendMessage(prefix() + plugin.getConfigManager().getMsgNoPermission());
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        sender.sendMessage(ChatColor.YELLOW + "  V-ClickBlockCommand " + ChatColor.GRAY + "— Help");
        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        sender.sendMessage(ChatColor.YELLOW + "  /cbc create <name>"
                + ChatColor.GRAY + " — Register a block");
        sender.sendMessage(ChatColor.YELLOW + "  /cbc addcmd <name> <-c|-p> <command>"
                + ChatColor.GRAY + " — Add a command");
        sender.sendMessage(ChatColor.YELLOW + "  /cbc removecmd <name> <id|allcmd>"
                + ChatColor.GRAY + " — Remove command(s)");
        sender.sendMessage(ChatColor.YELLOW + "  /cbc delete <name>"
                + ChatColor.GRAY + " — Delete a block command");
        sender.sendMessage(ChatColor.YELLOW + "  /cbc list"
                + ChatColor.GRAY + " — List all block commands");
        sender.sendMessage(ChatColor.YELLOW + "  /cbc info <name>"
                + ChatColor.GRAY + " — View block command details");
        sender.sendMessage(ChatColor.YELLOW + "  /cbc reload"
                + ChatColor.GRAY + " — Reload plugin data");
        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        sender.sendMessage(ChatColor.GRAY + "  Flags: " + ChatColor.AQUA + "-c"
                + ChatColor.GRAY + " = Console  " + ChatColor.YELLOW + "-p"
                + ChatColor.GRAY + " = Player");
        sender.sendMessage(ChatColor.GRAY + "  Placeholders in commands: "
                + ChatColor.WHITE + "{player} {world} {x} {y} {z}");
        sender.sendMessage(ChatColor.GOLD + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    }

    // ─── Tab Completion ─────────────────────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        // Hide all completions from players who have no vcbc permissions
        if (!hasAnyPermission(sender)) return List.of();

        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // Only show subcommands the sender actually has permission to use
            if (sender.hasPermission("vcbc.create"))    completions.add("create");
            if (sender.hasPermission("vcbc.addcmd"))    completions.add("addcmd");
            if (sender.hasPermission("vcbc.removecmd")) completions.add("removecmd");
            if (sender.hasPermission("vcbc.delete"))    completions.add("delete");
            if (sender.hasPermission("vcbc.list"))      completions.add("list");
            if (sender.hasPermission("vcbc.info"))      completions.add("info");
            if (sender.hasPermission("vcbc.reload"))    completions.add("reload");

        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "addcmd", "removecmd", "delete", "info" ->
                    completions.addAll(plugin.getBlockManager().getAllNames());
            }

        } else if (args.length == 3) {
            switch (args[0].toLowerCase()) {
                case "addcmd" -> completions.addAll(List.of("-c", "-p"));
                case "removecmd" -> {
                    BlockCommand bc = plugin.getBlockManager().getBlock(args[1]);
                    if (bc != null) {
                        completions.add("allcmd");
                        bc.getCommands().forEach(e -> completions.add(String.valueOf(e.getId())));
                    }
                }
            }

        } else if (args.length >= 4 && args[0].equalsIgnoreCase("addcmd")) {
            // Suggest placeholder tokens for the command body
            completions.addAll(List.of("{player}", "{world}", "{x}", "{y}", "{z}"));
        }

        String input = args[args.length - 1].toLowerCase();
        return completions.stream()
                .filter(c -> c.toLowerCase().startsWith(input))
                .collect(Collectors.toList());
    }

    // ─── Guard Helpers ──────────────────────────────────────────────────────────

    private boolean requirePlayer(CommandSender sender) {
        if (sender instanceof Player) return true;
        sender.sendMessage(prefix() + ChatColor.RED + "This command can only be used by players.");
        return false;
    }

    private boolean requirePermission(CommandSender sender, String perm) {
        if (sender.hasPermission(perm) || sender.hasPermission("vcbc.*")) return true;
        sender.sendMessage(prefix() + plugin.getConfigManager().getMsgNoPermission());
        return false;
    }

    private boolean requireArgs(CommandSender sender, String[] args, int min, String usage) {
        if (args.length >= min) return true;
        sender.sendMessage(prefix() + ChatColor.RED + "Usage: " + ChatColor.YELLOW + usage);
        return false;
    }

    private BlockCommand getBlockOrWarn(CommandSender sender, String name) {
        BlockCommand bc = plugin.getBlockManager().getBlock(name);
        if (bc == null) {
            sender.sendMessage(prefix() + plugin.getConfigManager().format(
                    plugin.getConfigManager().getMsgBlockNotFound(), "name", name));
        }
        return bc;
    }

    private String prefix() {
        return plugin.getConfigManager().getPrefix();
    }

    /** Returns true if the sender has at least one vcbc permission node. */
    private boolean hasAnyPermission(CommandSender sender) {
        return sender.hasPermission("vcbc.*")
                || sender.hasPermission("vcbc.create")
                || sender.hasPermission("vcbc.addcmd")
                || sender.hasPermission("vcbc.removecmd")
                || sender.hasPermission("vcbc.delete")
                || sender.hasPermission("vcbc.list")
                || sender.hasPermission("vcbc.info")
                || sender.hasPermission("vcbc.reload");
    }
}
