package com.vplugin.clickblockcommand.managers;

import com.vplugin.clickblockcommand.VClickBlockCommand;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Reads and caches values from config.yml.
 */
public class ConfigManager {

    private final VClickBlockCommand plugin;

    // Cached values
    private int cooldown;
    private String triggerAction;
    private boolean cancelInteraction;
    private boolean cooldownActionBar;
    private String prefix;

    // Messages
    private String msgBlockCreated;
    private String msgBlockDeleted;
    private String msgBlockNotFound;
    private String msgCmdAdded;
    private String msgCmdRemoved;
    private String msgCmdAllRemoved;
    private String msgCmdNotFound;
    private String msgCooldownChat;
    private String msgCooldownActionBar;
    private String msgClickToRegister;
    private String msgNoPermission;
    private String msgReloaded;

    public ConfigManager(VClickBlockCommand plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        cooldown          = cfg.getInt("cooldown", 3);
        triggerAction     = cfg.getString("trigger-action", "RIGHT_CLICK").toUpperCase();
        cancelInteraction = cfg.getBoolean("cancel-interaction", true);
        cooldownActionBar = cfg.getBoolean("cooldown-actionbar", true);
        prefix            = color(cfg.getString("prefix", "&6[V-CBC] &r"));

        msgBlockCreated      = color(cfg.getString("messages.block-created",    "&aBlock command &e{name} &acreated at {location}!"));
        msgBlockDeleted      = color(cfg.getString("messages.block-deleted",    "&aBlock command &e{name} &ahas been deleted!"));
        msgBlockNotFound     = color(cfg.getString("messages.block-not-found",  "&cBlock command &e{name} &cdoes not exist!"));
        msgCmdAdded          = color(cfg.getString("messages.cmd-added",        "&aAdded &e{type} &acommand (ID: &2{id}&a) to block &e{name}&a!"));
        msgCmdRemoved        = color(cfg.getString("messages.cmd-removed",      "&aRemoved command ID &e{id} &afrom block &e{name}&a!"));
        msgCmdAllRemoved     = color(cfg.getString("messages.cmd-all-removed",  "&aRemoved all commands from block &e{name}&a!"));
        msgCmdNotFound       = color(cfg.getString("messages.cmd-not-found",    "&cCommand ID &e{id} &cnot found in block &e{name}&c!"));
        msgCooldownChat      = color(cfg.getString("messages.cooldown-chat",    "&cPlease wait &e{remaining}s &cbefore clicking this block again!"));
        msgCooldownActionBar = color(cfg.getString("messages.cooldown-actionbar","&cCooldown: &e{remaining}s"));
        msgClickToRegister   = color(cfg.getString("messages.click-to-register","&aPlease &eright-click or left-click &aa block to register &e{name}&a!"));
        msgNoPermission      = color(cfg.getString("messages.no-permission",    "&cYou don't have permission to do that!"));
        msgReloaded          = color(cfg.getString("messages.plugin-reloaded",  "&aPlugin reloaded successfully!"));
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private String color(String s) {
        return s == null ? "" : ChatColor.translateAlternateColorCodes('&', s);
    }

    // ─── Getters ────────────────────────────────────────────────────────────────

    public int getCooldown()            { return cooldown; }
    public String getTriggerAction()    { return triggerAction; }
    public boolean isCancelInteraction(){ return cancelInteraction; }
    public boolean isCooldownActionBar(){ return cooldownActionBar; }
    public String getPrefix()           { return prefix; }

    public String getMsgBlockCreated()      { return msgBlockCreated; }
    public String getMsgBlockDeleted()      { return msgBlockDeleted; }
    public String getMsgBlockNotFound()     { return msgBlockNotFound; }
    public String getMsgCmdAdded()          { return msgCmdAdded; }
    public String getMsgCmdRemoved()        { return msgCmdRemoved; }
    public String getMsgCmdAllRemoved()     { return msgCmdAllRemoved; }
    public String getMsgCmdNotFound()       { return msgCmdNotFound; }
    public String getMsgCooldownChat()      { return msgCooldownChat; }
    public String getMsgCooldownActionBar() { return msgCooldownActionBar; }
    public String getMsgClickToRegister()   { return msgClickToRegister; }
    public String getMsgNoPermission()      { return msgNoPermission; }
    public String getMsgReloaded()          { return msgReloaded; }

    /** Formats a message string by replacing common placeholders. */
    public String format(String template, Object... pairs) {
        String result = template;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result = result.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
        }
        return result;
    }
}
