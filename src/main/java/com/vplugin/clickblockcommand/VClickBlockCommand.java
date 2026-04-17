package com.vplugin.clickblockcommand;

import com.vplugin.clickblockcommand.commands.ClickBlockCommandHandler;
import com.vplugin.clickblockcommand.listeners.BlockClickListener;
import com.vplugin.clickblockcommand.managers.BlockManager;
import com.vplugin.clickblockcommand.managers.ConfigManager;
import org.bukkit.ChatColor;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * V-ClickBlockCommand — Main plugin class.
 *
 * Assign commands to any block in the world. When a player clicks
 * the block, the configured commands fire (console or player context).
 *
 * Author : VPlugin
 * Version: 1.0.0
 * API    : Spigot 1.21.1
 */
public class VClickBlockCommand extends JavaPlugin {

    private static VClickBlockCommand instance;

    private ConfigManager configManager;
    private BlockManager blockManager;
    private BlockClickListener blockClickListener;

    // ─── Lifecycle ───────────────────────────────────────────────────────────────

    @Override
    public void onEnable() {
        instance = this;

        // Save default resource files if absent
        saveDefaultConfig();
        saveResourceIfAbsent("blocks.yml");

        // Managers
        configManager      = new ConfigManager(this);
        blockManager       = new BlockManager(this);

        // Listener
        blockClickListener = new BlockClickListener(this);
        getServer().getPluginManager().registerEvents(blockClickListener, this);

        // Command
        ClickBlockCommandHandler handler = new ClickBlockCommandHandler(this);
        getCommand("ClickBlockCommand").setExecutor(handler);
        getCommand("ClickBlockCommand").setTabCompleter(handler);

        log(ChatColor.GREEN + "Plugin enabled! Version " + getDescription().getVersion());
        log(ChatColor.GRAY  + "Loaded " + blockManager.getAllBlocks().size() + " block command(s).");
        log(ChatColor.GRAY  + "Cooldown: " + configManager.getCooldown() + "s | "
                + "Trigger: " + configManager.getTriggerAction());
    }

    @Override
    public void onDisable() {
        if (blockManager != null) {
            blockManager.saveBlocks();
        }
        log(ChatColor.RED + "Plugin disabled.");
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────────

    private void saveResourceIfAbsent(String resourceName) {
        if (!new java.io.File(getDataFolder(), resourceName).exists()) {
            saveResource(resourceName, false);
        }
    }

    private void log(String message) {
        getLogger().info(ChatColor.stripColor(message));
    }

    // ─── Static Access ───────────────────────────────────────────────────────────

    public static VClickBlockCommand getInstance() {
        return instance;
    }

    // ─── Getters ─────────────────────────────────────────────────────────────────

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public BlockManager getBlockManager() {
        return blockManager;
    }

    public BlockClickListener getBlockClickListener() {
        return blockClickListener;
    }
}
