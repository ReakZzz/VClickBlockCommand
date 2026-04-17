package com.vplugin.clickblockcommand.models;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a registered block command — a world location tied to a list
 * of commands that execute when a player clicks that block.
 */
public class BlockCommand {

    private final String name;
    private final Location location;
    private final List<CommandEntry> commands;
    private int nextId;

    /**
     * Constructs a brand-new BlockCommand with no commands.
     */
    public BlockCommand(String name, Location location) {
        this.name = name;
        this.location = location;
        this.commands = new ArrayList<>();
        this.nextId = 1;
    }

    /**
     * Reconstructs a BlockCommand from saved data (e.g. blocks.yml).
     */
    public BlockCommand(String name, Location location, List<CommandEntry> commands, int nextId) {
        this.name = name;
        this.location = location;
        this.commands = new ArrayList<>(commands);
        this.nextId = nextId;
    }

    /**
     * Adds a new command and returns the assigned ID.
     */
    public int addCommand(CommandEntry.CommandType type, String command) {
        int id = nextId++;
        commands.add(new CommandEntry(id, type, command));
        return id;
    }

    /**
     * Removes the command with the given ID.
     * @return true if a command was removed, false if none matched.
     */
    public boolean removeCommand(int id) {
        return commands.removeIf(e -> e.getId() == id);
    }

    /**
     * Removes all commands from this block.
     * NOTE: nextId is NOT reset to preserve unique IDs if commands were previously saved.
     */
    public void clearCommands() {
        commands.clear();
    }

    // ─── Getters ────────────────────────────────────────────────────────────────

    public String getName() {
        return name;
    }

    public Location getLocation() {
        return location;
    }

    /** Returns a defensive copy of the commands list. */
    public List<CommandEntry> getCommands() {
        return new ArrayList<>(commands);
    }

    public int getNextId() {
        return nextId;
    }

    public void setNextId(int nextId) {
        this.nextId = nextId;
    }
}
