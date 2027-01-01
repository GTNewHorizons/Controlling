package com.blamejared.controlling.api;

import net.minecraft.client.Minecraft;

/**
 * Built-in contexts. Keybindings are {@link #UNIVERSAL} by default.
 */
public enum KeyConflictContext implements IKeyConflictContext {

    /** Active everywhere, conflicts with every context. */
    UNIVERSAL,
    /** Active while a screen is open. */
    GUI,
    /** Active while no screen is open. */
    IN_GAME;

    @Override
    public boolean isActive() {
        return switch (this) {
            case UNIVERSAL -> true;
            case GUI -> Minecraft.getMinecraft().currentScreen != null;
            case IN_GAME -> Minecraft.getMinecraft().currentScreen == null;
        };
    }

    @Override
    public boolean conflicts(IKeyConflictContext other) {
        return this == UNIVERSAL || this == other;
    }
}
