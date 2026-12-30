package com.blamejared.controlling.mixins.early;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.blamejared.controlling.api.IKeyConflictContext;
import com.blamejared.controlling.api.KeyConflictContext;
import com.blamejared.controlling.keybinding.ComboKeyBinding;
import com.blamejared.controlling.keybinding.KeyModifier;
import com.google.common.collect.ArrayListMultimap;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(KeyBinding.class)
public abstract class MixinKeyBinding implements ComboKeyBinding {

    @Final
    @Shadow
    private static List<KeyBinding> keybindArray;
    @Shadow
    private int keyCode;
    @Final
    @Shadow
    private int keyCodeDefault;
    @Shadow
    private boolean pressed;
    @Shadow
    private int pressTime;

    @Unique
    private static final ArrayListMultimap<Integer, KeyBinding> controlling$bindingsByKeyCode = ArrayListMultimap
            .create();
    @Unique
    private KeyModifier controlling$keyModifier = KeyModifier.NONE;
    @Unique
    private KeyModifier controlling$defaultKeyModifier = KeyModifier.NONE;
    @Unique
    private boolean controlling$modifiersDisabled;
    @Unique
    private KeyModifier controlling$disabledDefaultKeyModifier = KeyModifier.NONE;
    @Unique
    private IKeyConflictContext controlling$conflictContext = KeyConflictContext.UNIVERSAL;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void controlling$indexNewBinding(CallbackInfo ci) {
        controlling$bindingsByKeyCode.put(this.keyCode, (KeyBinding) (Object) this);
    }

    @Inject(method = "resetKeyBindingArrayAndHash", at = @At("RETURN"))
    private static void controlling$rebuildBindingsByKeyCode(CallbackInfo ci) {
        controlling$bindingsByKeyCode.clear();
        for (final KeyBinding keyBinding : keybindArray) {
            controlling$bindingsByKeyCode.put(((MixinKeyBinding) (Object) keyBinding).keyCode, keyBinding);
        }
    }

    @Inject(method = "setKeyBindState", at = @At("HEAD"), cancellable = true)
    private static void controlling$setKeyBindState(int keyCode, boolean pressed, CallbackInfo ci) {
        if (keyCode != 0) {
            for (final KeyBinding keyBinding : controlling$bindingsByKeyCode.get(keyCode)) {
                ((MixinKeyBinding) (Object) keyBinding).pressed = pressed
                        && controlling$isBindingActiveWithModifier(keyBinding, keyCode);
            }
        }
        ci.cancel();
    }

    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true)
    private static void controlling$onTick(int keyCode, CallbackInfo ci) {
        if (keyCode != 0) {
            for (final KeyBinding keyBinding : controlling$bindingsByKeyCode.get(keyCode)) {
                if (controlling$isBindingActiveWithModifier(keyBinding, keyCode)) {
                    ((MixinKeyBinding) (Object) keyBinding).pressTime++;
                }
            }
        }
        ci.cancel();
    }

    // Mods match bindings via `eventKey == binding.getKeyCode()` or `isKeyDown(binding.getKeyCode())`, so hide bindings
    // the held input does not trigger. Saving and the Controls screen need the stored key code and are excluded.
    // A binding still pressed keeps its key code, so `setKeyBindState(binding.getKeyCode(), false)` can release it.
    @ModifyReturnValue(method = "getKeyCode", at = @At("RETURN"))
    private int controlling$getKeyCode(int keyCode) {
        final KeyBinding keyBinding = (KeyBinding) (Object) this;
        if (controlling$isHeldInput(keyCode) && !keyBinding.getIsKeyPressed()
                && !controlling$isControlsScreenOpen()
                && !controlling$isBindingActiveWithModifier(keyBinding, keyCode)) {
            return Keyboard.KEY_NONE;
        }
        return keyCode;
    }

    @Inject(method = "getIsKeyPressed", at = @At("HEAD"), cancellable = true)
    private void controlling$getIsKeyPressed(CallbackInfoReturnable<Boolean> cir) {
        if (!this.controlling$conflictContext.isActive() || !this.controlling$isModifierActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isPressed", at = @At("HEAD"), cancellable = true)
    private void controlling$isPressed(CallbackInfoReturnable<Boolean> cir) {
        if (!this.controlling$conflictContext.isActive() || !this.controlling$isModifierActive()) {
            this.pressTime = 0;
            cir.setReturnValue(false);
        }
    }

    @Override
    public KeyModifier controlling$getKeyModifier() {
        return this.controlling$keyModifier;
    }

    @Override
    public KeyModifier controlling$getDefaultKeyModifier() {
        return this.controlling$defaultKeyModifier;
    }

    @Override
    public void controlling$setKeyModifier(KeyModifier keyModifier) {
        this.controlling$keyModifier = keyModifier == null || this.controlling$modifiersDisabled ? KeyModifier.NONE
                : keyModifier;
    }

    @Override
    public void controlling$setDefaultKeyModifier(KeyModifier keyModifier) {
        final KeyModifier modifier = keyModifier == null ? KeyModifier.NONE : keyModifier;
        if (this.controlling$modifiersDisabled) {
            // stash default for restore on re-enable
            this.controlling$disabledDefaultKeyModifier = modifier;
        } else {
            this.controlling$defaultKeyModifier = modifier;
        }
    }

    @Override
    public void controlling$setKeyModifierAndCode(KeyModifier keyModifier, int keyCode) {
        this.controlling$setKeyModifier(keyModifier);
        this.keyCode = keyCode;
    }

    @Override
    public int controlling$getRawKeyCode() {
        return this.keyCode;
    }

    @Override
    public String controlling$getDisplayName() {
        final String keyName = GameSettings.getKeyDisplayString(this.keyCode);
        if (this.controlling$keyModifier == KeyModifier.NONE || this.keyCode == Keyboard.KEY_NONE) {
            return keyName;
        }
        return this.controlling$keyModifier.getDisplayName() + " + " + keyName;
    }

    @Override
    public boolean controlling$conflicts(KeyBinding other) {
        if (other == null) {
            return false;
        }
        final MixinKeyBinding mixinKey = (MixinKeyBinding) (Object) other;
        if (this.keyCode == Keyboard.KEY_NONE || this.keyCode != mixinKey.keyCode) {
            return false;
        }
        return this.controlling$keyModifier == mixinKey.controlling$keyModifier
                && controlling$contextsConflict(this.controlling$conflictContext, mixinKey.controlling$conflictContext);
    }

    @Override
    public boolean controlling$hasKeyCodeModifierConflict(KeyBinding other) {
        if (!this.controlling$conflicts(other)) {
            return false;
        }
        return this.controlling$keyModifier != ((MixinKeyBinding) (Object) other).controlling$keyModifier;
    }

    @Override
    public boolean controlling$isSetToDefaultValue() {
        return this.keyCode == this.keyCodeDefault
                && this.controlling$keyModifier == this.controlling$defaultKeyModifier;
    }

    @Override
    public void controlling$setToDefault() {
        this.keyCode = this.keyCodeDefault;
        this.controlling$keyModifier = this.controlling$defaultKeyModifier;
    }

    @Override
    public boolean controlling$isModifierActive() {
        if (this.controlling$keyModifier == KeyModifier.NONE) {
            if (KeyModifier.isKeyCodeModifier(this.keyCode)) {
                return KeyModifier.fromKeyCode(this.keyCode).isActive();
            }
            return true;
        }
        return this.controlling$keyModifier.isActive();
    }

    @Override
    public boolean controlling$areModifiersDisabled() {
        return this.controlling$modifiersDisabled;
    }

    @Override
    public void controlling$setModifiersDisabled(boolean disabled) {
        if (disabled == this.controlling$modifiersDisabled) {
            return;
        }
        this.controlling$modifiersDisabled = disabled;
        if (disabled) {
            this.controlling$disabledDefaultKeyModifier = this.controlling$defaultKeyModifier;
            this.controlling$keyModifier = KeyModifier.NONE;
            this.controlling$defaultKeyModifier = KeyModifier.NONE;
        } else {
            this.controlling$defaultKeyModifier = this.controlling$disabledDefaultKeyModifier;
            this.controlling$disabledDefaultKeyModifier = KeyModifier.NONE;
            if (this.keyCode == this.keyCodeDefault) {
                this.controlling$keyModifier = this.controlling$defaultKeyModifier;
            }
        }
    }

    @Override
    public IKeyConflictContext controlling$getConflictContext() {
        return this.controlling$conflictContext;
    }

    @Override
    public void controlling$setConflictContext(IKeyConflictContext context) {
        this.controlling$conflictContext = context == null ? KeyConflictContext.UNIVERSAL : context;
    }

    @Unique
    private static boolean controlling$isBindingActiveWithModifier(KeyBinding keyBinding, int inputKeyCode) {
        final MixinKeyBinding mixinKey = (MixinKeyBinding) (Object) keyBinding;
        if (!mixinKey.controlling$conflictContext.isActive()) {
            return false;
        }
        if (mixinKey.controlling$keyModifier == KeyModifier.NONE && mixinKey.keyCode == inputKeyCode
                && KeyModifier.isKeyCodeModifier(inputKeyCode)) {
            return true;
        }
        if (mixinKey.controlling$keyModifier == KeyModifier.NONE && !mixinKey.controlling$modifiersDisabled
                && controlling$hasActiveModifiedSiblingBinding(keyBinding, inputKeyCode)) {
            return false;
        }
        return mixinKey.controlling$isModifierActive();
    }

    @Unique
    private static boolean controlling$hasActiveModifiedSiblingBinding(KeyBinding keyBinding, int inputKeyCode) {
        for (final KeyBinding otherBinding : controlling$bindingsByKeyCode.get(inputKeyCode)) {
            if (otherBinding == keyBinding) {
                continue;
            }
            final MixinKeyBinding mixinKey = (MixinKeyBinding) (Object) otherBinding;
            if (mixinKey.controlling$keyModifier != KeyModifier.NONE && mixinKey.controlling$keyModifier.isActive()
                    && mixinKey.controlling$conflictContext.isActive()) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static boolean controlling$contextsConflict(IKeyConflictContext a, IKeyConflictContext b) {
        return a.conflicts(b) || b.conflicts(a);
    }

    // The event check catches taps already released by the time the event is handled.
    @Unique
    private static boolean controlling$isHeldInput(int keyCode) {

        if (keyCode == Keyboard.KEY_NONE) {
            return false;
        }

        if (keyCode < 0) {
            final int button = keyCode + 100;

            if (button == Mouse.getEventButton() && Mouse.getEventButtonState()) {
                return true;
            }

            return Mouse.isCreated() && Mouse.isButtonDown(button);
        }

        if (keyCode == Keyboard.getEventKey() && Keyboard.getEventKeyState()) {
            return true;
        }

        return Keyboard.isCreated() && keyCode < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(keyCode);
    }

    @Unique
    private static boolean controlling$isControlsScreenOpen() {
        return Minecraft.getMinecraft().currentScreen instanceof GuiControls;
    }
}
