package com.vplugin.clickblockcommand.models;

/**
 * Represents a single command entry assigned to a block command.
 */
public class CommandEntry {

    /**
     * Determines who executes the command.
     */
    public enum CommandType {
        /** Command is run by the server console. */
        CONSOLE,
        /** Command is run by the clicking player. */
        PLAYER
    }

    private final int id;
    private final CommandType type;
    private final String command;

    public CommandEntry(int id, CommandType type, String command) {
        this.id = id;
        this.type = type;
        this.command = command;
    }

    /** Unique ID of this command within its block. */
    public int getId() {
        return id;
    }

    /** Whether this command is run as console or player. */
    public CommandType getType() {
        return type;
    }

    /** The raw command string (may contain placeholders). */
    public String getCommand() {
        return command;
    }

    @Override
    public String toString() {
        return "[" + id + "] [" + type.name() + "] " + command;
    }
}
