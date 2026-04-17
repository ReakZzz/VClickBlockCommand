package com.vplugin.clickblockcommand.managers;

import com.vplugin.clickblockcommand.VClickBlockCommand;
import com.vplugin.clickblockcommand.models.BlockCommand;
import com.vplugin.clickblockcommand.models.CommandEntry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Manages all registered BlockCommands: CRUD operations, cooldowns, persistence.
 */
public class BlockManager {

    private final VClickBlockCommand plugin;

    /** name (lowercase) → BlockCommand */
    private final Map<String, BlockCommand> blockCommands = new LinkedHashMap<>();

    /** "uuid:blockName" → last click timestamp (ms) */
    private final Map<String, Long> cooldowns = new HashMap<>();

    private File blocksFile;
    private FileConfiguration blocksConfig;

    public BlockManager(VClickBlockCommand plugin) {
        this.plugin = plugin;
        loadBlocks();
    }

    // ─── File Setup ─────────────────────────────────────────────────────────────

    private void setupFile() {
        blocksFile = new File(plugin.getDataFolder(), "blocks.yml");
        if (!blocksFile.exists()) {
            plugin.saveResource("blocks.yml", false);
        }
        blocksConfig = YamlConfiguration.loadConfiguration(blocksFile);
    }

    // ─── Load / Save ────────────────────────────────────────────────────────────

    public void loadBlocks() {
        blockCommands.clear();
        setupFile();

        ConfigurationSection blocksSection = blocksConfig.getConfigurationSection("blocks");
        if (blocksSection == null) {
            plugin.getLogger().info("No block commands found in blocks.yml.");
            return;
        }

        for (String name : blocksSection.getKeys(false)) {
            ConfigurationSection sec = blocksSection.getConfigurationSection(name);
            if (sec == null) continue;

            String worldName = sec.getString("world", "world");
            double x = sec.getDouble("x");
            double y = sec.getDouble("y");
            double z = sec.getDouble("z");
            int nextId = sec.getInt("next-id", 1);

            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                plugin.getLogger().warning("World '" + worldName + "' not found for block '" + name
                        + "'. It will be skipped until that world loads.");
                continue;
            }

            Location location = new Location(world, x, y, z);
            List<CommandEntry> entries = new ArrayList<>();

            ConfigurationSection cmdsSection = sec.getConfigurationSection("commands");
            if (cmdsSection != null) {
                for (String idStr : cmdsSection.getKeys(false)) {
                    ConfigurationSection cmdSec = cmdsSection.getConfigurationSection(idStr);
                    if (cmdSec == null) continue;

                    try {
                        int id = Integer.parseInt(idStr);
                        String typeStr = cmdSec.getString("type", "CONSOLE");
                        CommandEntry.CommandType type = CommandEntry.CommandType.valueOf(typeStr.toUpperCase());
                        String command = cmdSec.getString("command", "");
                        entries.add(new CommandEntry(id, type, command));
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().warning("Invalid command entry '" + idStr + "' in block '" + name + "': " + e.getMessage());
                    }
                }
                entries.sort(Comparator.comparingInt(CommandEntry::getId));
            }

            blockCommands.put(name.toLowerCase(), new BlockCommand(name, location, entries, nextId));
        }

        plugin.getLogger().info("Loaded " + blockCommands.size() + " block command(s).");
    }

    public void saveBlocks() {
        if (blocksFile == null) setupFile();

        // Wipe existing blocks section and rebuild
        blocksConfig.set("blocks", null);

        for (BlockCommand bc : blockCommands.values()) {
            String base = "blocks." + bc.getName();
            Location loc = bc.getLocation();

            blocksConfig.set(base + ".world",   loc.getWorld().getName());
            blocksConfig.set(base + ".x",       loc.getBlockX());
            blocksConfig.set(base + ".y",       loc.getBlockY());
            blocksConfig.set(base + ".z",       loc.getBlockZ());
            blocksConfig.set(base + ".next-id", bc.getNextId());

            for (CommandEntry cmd : bc.getCommands()) {
                String cmdBase = base + ".commands." + cmd.getId();
                blocksConfig.set(cmdBase + ".type",    cmd.getType().name());
                blocksConfig.set(cmdBase + ".command", cmd.getCommand());
            }
        }

        try {
            blocksConfig.save(blocksFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save blocks.yml: " + e.getMessage());
        }
    }

    // ─── CRUD ───────────────────────────────────────────────────────────────────

    /**
     * Creates a new block command with the given name and location.
     * @return false if a block with that name already exists.
     */
    public boolean createBlock(String name, Location location) {
        if (blockCommands.containsKey(name.toLowerCase())) return false;
        blockCommands.put(name.toLowerCase(), new BlockCommand(name, location));
        saveBlocks();
        return true;
    }

    /**
     * Deletes a block command by name.
     * @return false if not found.
     */
    public boolean deleteBlock(String name) {
        if (blockCommands.remove(name.toLowerCase()) == null) return false;
        saveBlocks();
        return true;
    }

    /**
     * Retrieves a BlockCommand by name (case-insensitive).
     */
    public BlockCommand getBlock(String name) {
        return blockCommands.get(name.toLowerCase());
    }

    /**
     * Finds the BlockCommand registered at a given world block location.
     */
    public BlockCommand getBlockByLocation(Location loc) {
        for (BlockCommand bc : blockCommands.values()) {
            Location l = bc.getLocation();
            if (l.getWorld().equals(loc.getWorld())
                    && l.getBlockX() == loc.getBlockX()
                    && l.getBlockY() == loc.getBlockY()
                    && l.getBlockZ() == loc.getBlockZ()) {
                return bc;
            }
        }
        return null;
    }

    public Collection<BlockCommand> getAllBlocks() {
        return Collections.unmodifiableCollection(blockCommands.values());
    }

    public Set<String> getAllNames() {
        return Collections.unmodifiableSet(blockCommands.keySet());
    }

    // ─── Cooldowns ──────────────────────────────────────────────────────────────

    public boolean isOnCooldown(UUID playerId, String blockName) {
        int cd = plugin.getConfigManager().getCooldown();
        if (cd <= 0) return false;

        Long last = cooldowns.get(cdKey(playerId, blockName));
        if (last == null) return false;
        return System.currentTimeMillis() - last < cd * 1000L;
    }

    /** Returns remaining cooldown in seconds (decimal), or 0. */
    public double getRemainingCooldown(UUID playerId, String blockName) {
        Long last = cooldowns.get(cdKey(playerId, blockName));
        if (last == null) return 0;
        int cd = plugin.getConfigManager().getCooldown();
        long remainingMs = (cd * 1000L) - (System.currentTimeMillis() - last);
        if (remainingMs <= 0) return 0;
        // Round to 1 decimal place
        return Math.round(remainingMs / 100.0) / 10.0;
    }

    public void setCooldown(UUID playerId, String blockName) {
        cooldowns.put(cdKey(playerId, blockName), System.currentTimeMillis());
    }

    private String cdKey(UUID playerId, String blockName) {
        return playerId.toString() + ":" + blockName.toLowerCase();
    }
}
