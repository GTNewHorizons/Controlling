# Controlling

Controlling is a client-side quality-of-life mod for Minecraft 1.7.10 that replaces the vanilla controls screen with a searchable, filterable keybinding UI and built-in combo key support.

## Features

- Search keybindings by category name, keybind name, or key name.
- Highlight search matches directly in the controls list.
- Filter to only conflicting bindings or only unbound bindings.
- Sort keybindings in vanilla order, A-Z, or Z-A.
- Reset individual keybindings or confirm-reset all keybindings.
- Erase a keybind to `NONE` with the per-keybind Erase button.
- Toggle default movement keys between QWERTY and AZERTY presets.
- Use combo keybindings with modifier keys (`Ctrl`, `Shift`, `Alt`).
- Bind keys from a visual keyboard overlay with main, numpad, and auxiliary key pages.


Incompatible with ModernKeybinding (`mkb`) because combo support is now built in.

## Credits

The visual keyboard overlay includes code adapted from [Keyboard Wizard](https://github.com/VulpesStella/KeyboardWizard-Legacy), originally by MrNerdy42 and backported by TachibanaSherry. See `THIRD_PARTY_NOTICES.md` for the MIT license notice.

## API

Controlling exposes a small client-side API for combo keybindings in `com.blamejared.controlling.api.ControllingApi`.

```java
import com.blamejared.controlling.api.ComboModifier;
import com.blamejared.controlling.api.ControllingApi;
import com.blamejared.controlling.api.KeyConflictContext;
import org.lwjgl.input.Keyboard;

// Set Ctrl as the default modifier for a key whose default key code is Keyboard.KEY_G.
ControllingApi.setDefaultComboKeyBinding(myKeyBinding, ComboModifier.CONTROL);

// Set the runtime combo binding to Shift + G.
ControllingApi.setComboKeyBinding(myKeyBinding, ComboModifier.SHIFT, Keyboard.KEY_G);

// Disallow modifiers on a keybinding. Any existing modifier (including one loaded from options.txt) is removed,
// the controls list marks it with a gold "*", and the visual keyboard greys out its modifier buttons.
// A modifier key alone (e.g. Shift) can still be bound as the key itself.
// Not persisted: call it every session, e.g. during init. Passing false restores the default modifier.
ControllingApi.setModifiersDisabled(myKeyBinding, true);

// Mark a keybinding as used only while a screen is open. It no longer conflicts with IN_GAME keybindings on the
// same key, and outside a screen its combo (e.g. Shift + A) does not block other keybindings on that key
// (e.g. walking left with A while sneaking).
// Vanilla does not update keybinding state while a screen is open (unless the screen sets allowUserInput), so
// isPressed() and getIsKeyPressed() stay false: match the key in your screen's keyTyped instead,
// e.g. keyCode == myKeyBinding.getKeyCode().
// Not persisted: call it every session, e.g. during init.
ControllingApi.setConflictContext(myKeyBinding, KeyConflictContext.GUI);
```

While a keybinding's key or mouse button is held but the keybinding is not active (its modifier is not held, a binding with an active modifier takes the same key, or its context is inactive), `KeyBinding.getKeyCode()` returns `Keyboard.KEY_NONE`, unless the keybinding is still pressed. This makes checks like `keyCode == myKeyBinding.getKeyCode()` and `Keyboard.isKeyDown(myKeyBinding.getKeyCode())` respect combos and contexts.
