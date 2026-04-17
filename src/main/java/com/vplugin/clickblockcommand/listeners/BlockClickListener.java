package com.vplugin.clickblockcommand.listeners;

import com.vplugin.clickblockcommand.VClickBlockCommand;
import com.vplugin.clickblockcommand.managers.BlockManager;
import com.vplugin.clickblockcommand.managers.ConfigManager;
import com.vplugin.clickblockcommand.models.BlockCommand;
import com.vplugin.clickblockcommand.models.CommandEntry;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Listens for block clicks to:
 *  1. Register new block commands when a player is in "pending" mode.
 *  2. Execute registered block commands when a player right-clicks.
 */
public class BlockClickListener implements Listener {

    private final VClickBlockCommand plugin;

    /** Players currently waiting to click a block for registration. UUID → name */
    private final Map<UUID, String> pendingCreation = new HashMap<>();

    public BlockClickListener(VClickBlockCommand plugin) {
        this.plugin = plugin;
    }

    // ─── Pending Registration API ────────────────────────────────────────────────

    public void addPending(UUID playerId, String name) {
        pendingCreation.put(playerId, name);
    }

    public boolean hasPending(UUID playerId) {
        return pendingCreation.containsKey(playerId);
    }

    public void removePending(UUID playerId) {
        pendingCreation.remove(playerId);
    }

    // ─── Event Handlers ──────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onPlayerInteract(PlayerInteractEvent event) {
        // LEFT_CLICK_BLOCK may arrive even when cancelled by other plugins (e.g. anti-grief).
        // We still process it so both click types work reliably.
        if (event.getClickedBlock() == null) return;

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.LEFT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        UUID uid = player.getUniqueId();

        // ── 1. Block Registration (pending mode) ──────────────────────────────
        if (pendingCreation.containsKey(uid)) {
            event.setCancelled(true);
            String name = pendingCreation.remove(uid);
            Location loc = event.getClickedBlock().getLocation();

            // Check if location already taken by another block command
            BlockCommand existing = plugin.getBlockManager().getBlockByLocation(loc);
            if (existing != null) {
                player.sendMessage(plugin.getConfigManager().getPrefix()
                        + ChatColor.RED + "That block is already used by block command '"
                        + ChatColor.YELLOW + existing.getName() + ChatColor.RED + "'!");
                return;
            }

            boolean created = plugin.getBlockManager().createBlock(name, loc);
            ConfigManager cfg = plugin.getConfigManager();

            if (created) {
                player.sendMessage(cfg.getPrefix() + cfg.format(cfg.getMsgBlockCreated(),
                        "name", name,
                        "location", formatLoc(loc)));
            } else {
                player.sendMessage(cfg.getPrefix() + cfg.format(cfg.getMsgBlockNotFound(),
                        "name", name));
            }
            return;
        }

        // ── 2. Command Execution ──────────────────────────────────────────────
        // Respect trigger-action config
        String triggerAction = plugin.getConfigManager().getTriggerAction();
        boolean isRightClick = action == Action.RIGHT_CLICK_BLOCK;
        boolean isLeftClick  = action == Action.LEFT_CLICK_BLOCK;

        boolean shouldTrigger = switch (triggerAction) {
            case "RIGHT_CLICK" -> isRightClick;
            case "LEFT_CLICK"  -> isLeftClick;
            case "BOTH"        -> true;
            default            -> isRightClick;
        };

        if (!shouldTrigger) return;

        BlockManager bm = plugin.getBlockManager();
        BlockCommand bc = bm.getBlockByLocation(event.getClickedBlock().getLocation());
        if (bc == null) return;

        // Cancel event if configured
        if (plugin.getConfigManager().isCancelInteraction()) {
            event.setCancelled(true);
        }

        // Cooldown check
        if (bm.isOnCooldown(uid, bc.getName())) {
            double remaining = bm.getRemainingCooldown(uid, bc.getName());
            ConfigManager cfg = plugin.getConfigManager();

            if (cfg.isCooldownActionBar()) {
                String msg = cfg.format(cfg.getMsgCooldownActionBar(), "remaining", remaining);
                player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacy(msg));
            } else {
                player.sendMessage(cfg.getPrefix() + cfg.format(cfg.getMsgCooldownChat(), "remaining", remaining));
            }
            return;
        }

        if (bc.getCommands().isEmpty()) return;

        // Set cooldown BEFORE running commands
        bm.setCooldown(uid, bc.getName());

        // Execute all commands in order
        for (CommandEntry cmd : bc.getCommands()) {
            String command = applyPlaceholders(cmd.getCommand(), player);

            if (cmd.getType() == CommandEntry.CommandType.CONSOLE) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            } else {
                player.performCommand(command);
            }
        }
    }

    /** Clean up pending state if a player disconnects. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        pendingCreation.remove(event.getPlayer().getUniqueId());
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    /**
     * Replaces supported placeholders in a command string.
     * Supported: {player}, {world}, {x}, {y}, {z}
     */
    private String applyPlaceholders(String command, Player player) {
        return command
                .replace("{player}", player.getName())
                .replace("{world}",  player.getWorld().getName())
                .replace("{x}",      String.valueOf(player.getLocation().getBlockX()))
                .replace("{y}",      String.valueOf(player.getLocation().getBlockY()))
                .replace("{z}",      String.valueOf(player.getLocation().getBlockZ()));
    }

    private String formatLoc(Location loc) {
        return ChatColor.GRAY + "(" + loc.getBlockX() + ", " + loc.getBlockY() + ", "
                + loc.getBlockZ() + " in " + loc.getWorld().getName() + ")";
    }
}
