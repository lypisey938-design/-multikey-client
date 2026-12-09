package com.multikey.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.multikey.client.config.ConfigManager;
import com.multikey.client.config.KeybindProfile;
import com.multikey.client.config.MultiKeyConfig;
import com.multikey.client.engine.MultiKeyEngine;
import com.multikey.client.gui.MultiKeyScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class MultiKeyClientMod implements ClientModInitializer {
    public static final String MOD_ID = "multikey";
    public static final MultiKeyEngine ENGINE = new MultiKeyEngine();

    private static final KeyBinding.Category CATEGORY =
        KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));

    private static KeyBinding openGuiKey;
    private static KeyBinding nextProfileKey;
    private static KeyBinding toggleModKey;

    @Override
    public void onInitializeClient() {
        ConfigManager.load();

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.multikey.open_gui",
            GLFW.GLFW_KEY_K,
            CATEGORY
        ));

        nextProfileKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.multikey.next_profile",
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
        ));

        toggleModKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.multikey.toggle_mod",
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onEndClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ENGINE.releaseAll());
        registerClientCommands();
    }

    private void onEndClientTick(MinecraftClient client) {
        while (openGuiKey.wasPressed()) {
            client.setScreen(new MultiKeyScreen(client.currentScreen));
        }

        while (nextProfileKey.wasPressed()) {
            cycleProfile(client);
        }

        while (toggleModKey.wasPressed()) {
            MultiKeyConfig cfg = ConfigManager.get();
            cfg.globalEnabled = !cfg.globalEnabled;
            ConfigManager.save();
            if (!cfg.globalEnabled) {
                ENGINE.releaseAll();
            }
            if (client.player != null) {
                client.player.sendMessage(
                    Text.literal("[MultiKey] " + (cfg.globalEnabled ? "Enabled" : "Paused")),
                    true
                );
            }
        }

        ENGINE.tick(client);
    }

    private void cycleProfile(MinecraftClient client) {
        MultiKeyConfig cfg = ConfigManager.get();
        if (cfg.profiles.isEmpty()) {
            return;
        }
        int currentIndex = 0;
        for (int i = 0; i < cfg.profiles.size(); i++) {
            if (cfg.profiles.get(i).id.equals(cfg.activeProfileId)) {
                currentIndex = i;
                break;
            }
        }
        KeybindProfile next = cfg.profiles.get((currentIndex + 1) % cfg.profiles.size());
        cfg.activeProfileId = next.id;
        ConfigManager.save();
        ENGINE.releaseAll();

        if (client.player != null) {
            client.player.sendMessage(
                Text.literal("[MultiKey] Profile: " + next.name + (next.enabled ? "" : " (Disabled)")),
                true
            );
        }
    }

    private void registerClientCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("multikey")
                .executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    client.send(() -> client.setScreen(new MultiKeyScreen(null)));
                    return 1;
                })
                .then(ClientCommandManager.literal("toggle").executes(ctx -> {
                    MultiKeyConfig cfg = ConfigManager.get();
                    cfg.globalEnabled = !cfg.globalEnabled;
                    ConfigManager.save();
                    if (!cfg.globalEnabled) {
                        ENGINE.releaseAll();
                    }
                    ctx.getSource().sendFeedback(Text.literal(
                        "[MultiKey] Mod is now " + (cfg.globalEnabled ? "ENABLED" : "PAUSED") + "."
                    ));
                    return 1;
                }))
                .then(ClientCommandManager.literal("list").executes(ctx -> {
                    MultiKeyConfig cfg = ConfigManager.get();
                    KeybindProfile active = cfg.getActiveProfile();
                    StringBuilder sb = new StringBuilder("[MultiKey] Profiles: ");
                    for (int i = 0; i < cfg.profiles.size(); i++) {
                        KeybindProfile p = cfg.profiles.get(i);
                        if (i > 0) {
                            sb.append(", ");
                        }
                        if (active != null && active.id.equals(p.id)) {
                            sb.append("*").append(p.name).append("*");
                        } else {
                            sb.append(p.name);
                        }
                    }
                    ctx.getSource().sendFeedback(Text.literal(sb.toString()));
                    return 1;
                }))
                .then(ClientCommandManager.literal("profile")
                    .then(ClientCommandManager.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String requested = StringArgumentType.getString(ctx, "name");
                            MultiKeyConfig cfg = ConfigManager.get();
                            for (KeybindProfile p : cfg.profiles) {
                                if (p.name.equalsIgnoreCase(requested)) {
                                    cfg.activeProfileId = p.id;
                                    ConfigManager.save();
                                    ENGINE.releaseAll();
                                    ctx.getSource().sendFeedback(Text.literal(
                                        "[MultiKey] Switched to profile: " + p.name
                                    ));
                                    return 1;
                                }
                            }
                            ctx.getSource().sendError(Text.literal(
                                "[MultiKey] Profile not found: " + requested
                            ));
                            return 0;
                        })))
            )
        );
    }
}
