package com.multikey.client.engine;

import com.multikey.client.config.ConfigManager;
import com.multikey.client.config.KeybindProfile;
import com.multikey.client.config.MultiKeyConfig;
import com.multikey.client.config.MultiKeyEntry;
import com.multikey.client.mixin.KeyBindingAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class MultiKeyEngine {
    private final Map<String, Boolean> previousTriggerStates = new HashMap<>();
    private final Set<KeyBinding> managedHeldKeys = new HashSet<>();
    private final Set<KeyBinding> tapReleaseQueue = new HashSet<>();

    public void tick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            releaseAll();
            return;
        }

        if (!tapReleaseQueue.isEmpty()) {
            for (KeyBinding kb : tapReleaseQueue) {
                if (!managedHeldKeys.contains(kb)) {
                    kb.setPressed(false);
                }
            }
            tapReleaseQueue.clear();
        }

        if (client.currentScreen != null || client.getOverlay() != null) {
            releaseAll();
            return;
        }

        MultiKeyConfig config = ConfigManager.get();
        KeybindProfile activeProfile = config.getActiveProfile();
        if (!config.globalEnabled || activeProfile == null || !activeProfile.enabled) {
            releaseAll();
            return;
        }

        Set<KeyBinding> desiredHeldKeys = new HashSet<>();
        Set<String> seenEntryIds = new HashSet<>();

        for (MultiKeyEntry entry : activeProfile.entries) {
            if (!entry.enabled || entry.trigger == null || !entry.trigger.isBound() || entry.targetKeyIds.isEmpty()) {
                continue;
            }

            seenEntryIds.add(entry.id);
            boolean activeNow = entry.trigger.isActive(client);
            boolean wasActive = previousTriggerStates.getOrDefault(entry.id, false);
            boolean risingEdge = activeNow && !wasActive;
            previousTriggerStates.put(entry.id, activeNow);

            if (!activeNow) {
                continue;
            }

            for (String targetId : entry.targetKeyIds) {
                KeyBinding target = KeyBinding.byId(targetId);
                if (target == null) {
                    continue;
                }

                if (entry.mode == MultiKeyEntry.TriggerMode.HOLD) {
                    desiredHeldKeys.add(target);
                    if (risingEdge) {
                        incrementTimesPressed(target);
                    }
                    target.setPressed(true);
                } else if (entry.mode == MultiKeyEntry.TriggerMode.TAP && risingEdge) {
                    incrementTimesPressed(target);
                    target.setPressed(true);
                    tapReleaseQueue.add(target);
                }
            }
        }

        previousTriggerStates.keySet().retainAll(seenEntryIds);

        for (KeyBinding previouslyHeld : managedHeldKeys) {
            if (!desiredHeldKeys.contains(previouslyHeld)) {
                previouslyHeld.setPressed(false);
            }
        }

        managedHeldKeys.clear();
        managedHeldKeys.addAll(desiredHeldKeys);
    }

    public void releaseAll() {
        for (KeyBinding kb : managedHeldKeys) {
            kb.setPressed(false);
        }
        managedHeldKeys.clear();

        for (KeyBinding kb : tapReleaseQueue) {
            kb.setPressed(false);
        }
        tapReleaseQueue.clear();

        previousTriggerStates.clear();
    }

    private static void incrementTimesPressed(KeyBinding keyBinding) {
        KeyBindingAccessor accessor = (KeyBindingAccessor) keyBinding;
        accessor.multikey$setTimesPressed(accessor.multikey$getTimesPressed() + 1);
    }
}
