package com.multikey.client.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyBinding.class)
public interface KeyBindingAccessor {
    @Accessor("timesPressed")
    int multikey$getTimesPressed();

    @Accessor("timesPressed")
    void multikey$setTimesPressed(int timesPressed);
}
