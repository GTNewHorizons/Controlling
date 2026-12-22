package com.blamejared.controlling.api;

/**
 * Where a keybinding is used. Implement it for custom contexts, e.g. "my screen is open".
 */
public interface IKeyConflictContext {

    /**
     * @return true while keybindings with this context can be pressed.
     */
    boolean isActive();

    /**
     * @return true if keybindings of the other context can conflict with this one. Called on both contexts.
     */
    boolean conflicts(IKeyConflictContext other);
}
