package com.multikey.client.gui;

import com.multikey.client.MultiKeyClientMod;
import com.multikey.client.config.ConfigManager;
import com.multikey.client.config.KeybindProfile;
import com.multikey.client.config.MultiKeyConfig;
import com.multikey.client.config.MultiKeyEntry;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class MultiKeyScreen extends Screen {
    private enum FilterMode {
        ALL("All"),
        ENABLED("Enabled"),
        DISABLED("Disabled");

        final String label;
        FilterMode(String label) { this.label = label; }
        FilterMode next() {
            FilterMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private final Screen parent;
    private TextFieldWidget searchField;
    private TextFieldWidget profileNameField;
    private ButtonWidget globalToggleBtn;
    private ButtonWidget profileToggleBtn;
    private ButtonWidget filterBtn;

    private FilterMode filterMode = FilterMode.ALL;
    private double profileScroll = 0;
    private double entryScroll = 0;

    private String statusToast = null;
    private long statusToastUntil = 0L;
    private int statusToastColor = DarkTheme.ACCENT;

    private int winX, winY, winW, winH;
    private int sideX, sideY, sideW, sideH;
    private int mainX, mainY, mainW, mainH;
    private int listTop, listBottom;

    private static final int PROFILE_ROW_H = 26;
    private static final int ENTRY_CARD_H = 52;
    private static final int ENTRY_GAP = 6;

    public MultiKeyScreen(Screen parent) {
        super(Text.literal("MultiKey Client"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        MultiKeyClientMod.ENGINE.releaseAll();

        winW = Math.min(this.width - 28, 760);
        winH = Math.min(this.height - 28, 440);
        winX = (this.width - winW) / 2;
        winY = (this.height - winH) / 2;

        int headerH = 38;
        int footerH = 34;

        sideX = winX + 10;
        sideY = winY + headerH + 8;
        sideW = Math.min(185, winW / 3 - 10);
        sideH = winH - headerH - footerH - 16;

        mainX = sideX + sideW + 10;
        mainY = sideY;
        mainW = (winX + winW - 10) - mainX;
        mainH = sideH;

        listTop = mainY + 32;
        listBottom = mainY + mainH - 8;

        MultiKeyConfig cfg = ConfigManager.get();
        KeybindProfile active = cfg.getActiveProfile();

        globalToggleBtn = addDrawableChild(ButtonWidget.builder(
            Text.literal(cfg.globalEnabled ? "Mod: ON" : "Mod: OFF"),
            btn -> {
                cfg.globalEnabled = !cfg.globalEnabled;
                btn.setMessage(Text.literal(cfg.globalEnabled ? "Mod: ON" : "Mod: OFF"));
                ConfigManager.save();
                toast(cfg.globalEnabled ? "MultiKey enabled" : "MultiKey paused",
                    cfg.globalEnabled ? DarkTheme.SUCCESS : DarkTheme.WARNING);
            }
        ).dimensions(winX + winW - 178, winY + 9, 82, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Close"), btn -> close())
            .dimensions(winX + winW - 90, winY + 9, 80, 20).build());

        profileNameField = new TextFieldWidget(
            this.textRenderer, sideX + 8, sideY + 24, sideW - 16, 18, Text.literal("Profile Name")
        );
        profileNameField.setMaxLength(32);
        profileNameField.setText(active != null ? active.name : "Default");
        profileNameField.setChangedListener(text -> {
            KeybindProfile current = ConfigManager.get().getActiveProfile();
            if (current != null && !text.isBlank()) {
                current.name = text.trim();
                ConfigManager.save();
            }
        });
        addDrawableChild(profileNameField);

        int halfSideBtn = (sideW - 20) / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("+ Profile"), btn -> {
            KeybindProfile created = new KeybindProfile("Profile " + (cfg.profiles.size() + 1));
            cfg.profiles.add(created);
            cfg.activeProfileId = created.id;
            ConfigManager.save();
            profileNameField.setText(created.name);
            refreshProfileToggleLabel();
            entryScroll = 0;
            toast("Created profile \"" + created.name + "\"", DarkTheme.SUCCESS);
        }).dimensions(sideX + 8, sideY + sideH - 52, halfSideBtn, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Delete"), btn -> {
            if (cfg.profiles.size() <= 1) {
                toast("Cannot delete the last profile", DarkTheme.DANGER);
                return;
            }
            KeybindProfile current = cfg.getActiveProfile();
            if (current != null) {
                cfg.profiles.remove(current);
                cfg.activeProfileId = cfg.profiles.get(0).id;
                ConfigManager.save();
                profileNameField.setText(cfg.getActiveProfile().name);
                refreshProfileToggleLabel();
                entryScroll = 0;
                toast("Deleted profile \"" + current.name + "\"", DarkTheme.WARNING);
            }
        }).dimensions(sideX + 12 + halfSideBtn, sideY + sideH - 52, halfSideBtn, 20).build());

        profileToggleBtn = addDrawableChild(ButtonWidget.builder(
            Text.literal(getProfileToggleText()),
            btn -> {
                KeybindProfile current = ConfigManager.get().getActiveProfile();
                if (current != null) {
                    current.enabled = !current.enabled;
                    ConfigManager.save();
                    refreshProfileToggleLabel();
                    toast("Profile \"" + current.name + "\" " + (current.enabled ? "enabled" : "disabled"),
                        current.enabled ? DarkTheme.SUCCESS : DarkTheme.WARNING);
                }
            }
        ).dimensions(sideX + 8, sideY + sideH - 28, sideW - 16, 20).build());

        int addBtnW = 92;
        int filterBtnW = 78;
        int searchW = Math.max(80, mainW - addBtnW - filterBtnW - 24);

        searchField = new TextFieldWidget(
            this.textRenderer, mainX + 8, mainY + 6, searchW, 20, Text.literal("Search keybinds")
        );
        searchField.setPlaceholder(Text.literal("Search name, trigger, or action..."));
        searchField.setChangedListener(s -> entryScroll = 0);
        addDrawableChild(searchField);

        filterBtn = addDrawableChild(ButtonWidget.builder(
            Text.literal("Filter: " + filterMode.label),
            btn -> {
                filterMode = filterMode.next();
                btn.setMessage(Text.literal("Filter: " + filterMode.label));
                entryScroll = 0;
            }
        ).dimensions(mainX + 12 + searchW, mainY + 6, filterBtnW, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("+ Add Bind"), btn -> {
            KeybindProfile current = ConfigManager.get().getActiveProfile();
            if (current != null && this.client != null) {
                MultiKeyEntry fresh = new MultiKeyEntry();
                this.client.setScreen(new EntryEditorScreen(this, fresh, saved -> {
                    current.entries.add(saved);
                    ConfigManager.save();
                    toast("Added \"" + saved.name + "\"", DarkTheme.SUCCESS);
                }));
            }
        }).dimensions(mainX + mainW - addBtnW - 8, mainY + 6, addBtnW, 20).build());

        int footY = winY + winH - 27;
        addDrawableChild(ButtonWidget.builder(Text.literal("Copy JSON"), btn -> {
            if (this.client != null) {
                this.client.keyboard.setClipboard(ConfigManager.exportToJsonString());
                toast("Copied full configuration JSON to clipboard", DarkTheme.SUCCESS);
            }
        }).dimensions(winX + 10, footY, 84, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Paste JSON"), btn -> {
            if (this.client != null) {
                String clip = this.client.keyboard.getClipboard();
                if (ConfigManager.importFromJsonString(clip)) {
                    syncUiFromConfig();
                    toast("Imported configuration from clipboard", DarkTheme.SUCCESS);
                } else {
                    toast("Clipboard does not contain valid MultiKey JSON", DarkTheme.DANGER);
                }
            }
        }).dimensions(winX + 98, footY, 86, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Export File"), btn -> {
            Optional<Path> exported = ConfigManager.exportToFile();
            if (exported.isPresent()) {
                toast("Saved: " + exported.get().getFileName(), DarkTheme.SUCCESS);
            } else {
                toast("Failed to export file", DarkTheme.DANGER);
            }
        }).dimensions(winX + 188, footY, 86, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Import Latest"), btn -> {
            Optional<Path> imported = ConfigManager.importLatestExportFile();
            if (imported.isPresent()) {
                syncUiFromConfig();
                toast("Imported: " + imported.get().getFileName(), DarkTheme.SUCCESS);
            } else {
                toast("No JSON found in config/multikey-exports/", DarkTheme.WARNING);
            }
        }).dimensions(winX + 278, footY, 96, 20).build());
    }

    private void syncUiFromConfig() {
        MultiKeyConfig cfg = ConfigManager.get();
        globalToggleBtn.setMessage(Text.literal(cfg.globalEnabled ? "Mod: ON" : "Mod: OFF"));
        KeybindProfile active = cfg.getActiveProfile();
        profileNameField.setText(active != null ? active.name : "Default");
        refreshProfileToggleLabel();
        profileScroll = 0;
        entryScroll = 0;
    }

    private String getProfileToggleText() {
        KeybindProfile current = ConfigManager.get().getActiveProfile();
        return (current != null && current.enabled) ? "Profile: Active" : "Profile: Disabled";
    }

    private void refreshProfileToggleLabel() {
        if (profileToggleBtn != null) {
            profileToggleBtn.setMessage(Text.literal(getProfileToggleText()));
        }
    }

    private void toast(String message, int color) {
        this.statusToast = message;
        this.statusToastColor = color;
        this.statusToastUntil = System.currentTimeMillis() + 3500L;
    }

    private List<MultiKeyEntry> getFilteredEntries() {
        List<MultiKeyEntry> result = new ArrayList<>();
        KeybindProfile active = ConfigManager.get().getActiveProfile();
        if (active == null) {
            return result;
        }
        String query = searchField != null ? searchField.getText().trim().toLowerCase(Locale.ROOT) : "";

        for (MultiKeyEntry entry : active.entries) {
            if (filterMode == FilterMode.ENABLED && !entry.enabled) {
                continue;
            }
            if (filterMode == FilterMode.DISABLED && entry.enabled) {
                continue;
            }
            if (!query.isEmpty() && !matchesQuery(entry, query)) {
                continue;
            }
            result.add(entry);
        }
        return result;
    }

    private boolean matchesQuery(MultiKeyEntry entry, String query) {
        if (entry.name.toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (entry.trigger != null && entry.trigger.getDisplayName().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (String keyId : entry.targetKeyIds) {
            if (keyId.toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
            if (Text.translatable(keyId).getString().toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, this.width, this.height, DarkTheme.BACKDROP);

        DarkTheme.drawPanel(context, winX, winY, winW, winH, DarkTheme.PANEL_BG, DarkTheme.BORDER);
        context.fill(winX + 1, winY + 1, winX + winW - 1, winY + 38, DarkTheme.HEADER_BG);
        context.fill(winX + 1, winY + 38, winX + winW - 1, winY + 39, DarkTheme.BORDER);

        context.drawTextWithShadow(this.textRenderer, "MultiKey Client", winX + 14, winY + 10, DarkTheme.TEXT_PRIMARY);
        context.drawTextWithShadow(this.textRenderer, "1.21.11 Fabric  |  Client-Side", winX + 14, winY + 23, DarkTheme.TEXT_MUTED);

        DarkTheme.drawPanel(context, sideX, sideY, sideW, sideH, DarkTheme.HEADER_BG, DarkTheme.BORDER);
        context.drawTextWithShadow(this.textRenderer, "PROFILES", sideX + 8, sideY + 9, DarkTheme.TEXT_SECONDARY);
        renderProfileList(context, mouseX, mouseY);

        DarkTheme.drawPanel(context, mainX, mainY, mainW, mainH, DarkTheme.HEADER_BG, DarkTheme.BORDER);
        renderEntryList(context, mouseX, mouseY);

        String exportHint = "Exports: config/multikey-exports/";
        int hintW = this.textRenderer.getWidth(exportHint);
        if (winX + winW - hintW - 12 > winX + 380) {
            context.drawTextWithShadow(this.textRenderer, exportHint, winX + winW - hintW - 12, winY + winH - 21, DarkTheme.TEXT_MUTED);
        }

        super.render(context, mouseX, mouseY, deltaTicks);

        if (statusToast != null && System.currentTimeMillis() < statusToastUntil) {
            int toastW = this.textRenderer.getWidth(statusToast) + 20;
            int tx = (this.width - toastW) / 2;
            int ty = winY - 24;
            if (ty < 6) {
                ty = winY + 42;
            }
            DarkTheme.drawPanel(context, tx, ty, toastW, 20, DarkTheme.CARD_BG, statusToastColor);
            context.drawTextWithShadow(this.textRenderer, statusToast, tx + 10, ty + 6, DarkTheme.TEXT_PRIMARY);
        }
    }

    private void renderProfileList(DrawContext ctx, int mouseX, int mouseY) {
        int listY = sideY + 50;
        int listH = sideH - 108;
        int listX = sideX + 8;
        int listW = sideW - 16;

        MultiKeyConfig cfg = ConfigManager.get();
        KeybindProfile active = cfg.getActiveProfile();

        int maxScroll = Math.max(0, cfg.profiles.size() * (PROFILE_ROW_H + 4) - listH);
        profileScroll = Math.max(0, Math.min(profileScroll, maxScroll));

        ctx.enableScissor(listX, listY, listX + listW, listY + listH);
        for (int i = 0; i < cfg.profiles.size(); i++) {
            KeybindProfile p = cfg.profiles.get(i);
            int rowY = listY + i * (PROFILE_ROW_H + 4) - (int) profileScroll;
            if (rowY + PROFILE_ROW_H < listY || rowY > listY + listH) {
                continue;
            }

            boolean selected = active != null && active.id.equals(p.id);
            boolean hovered = mouseX >= listX && mouseX <= listX + listW && mouseY >= rowY && mouseY <= rowY + PROFILE_ROW_H;
            int bg = selected ? DarkTheme.CARD_SELECTED : (hovered ? DarkTheme.CARD_HOVER : DarkTheme.CARD_BG);
            int border = selected ? DarkTheme.BORDER_ACCENT : DarkTheme.BORDER;

            DarkTheme.drawPanel(ctx, listX, rowY, listW, PROFILE_ROW_H, bg, border);

            int dotColor = p.enabled ? DarkTheme.SUCCESS : DarkTheme.TEXT_MUTED;
            ctx.fill(listX + 6, rowY + 10, listX + 11, rowY + 15, dotColor);

            String trimmedName = this.textRenderer.trimToWidth(p.name, listW - 44);
            ctx.drawTextWithShadow(this.textRenderer, trimmedName, listX + 16, rowY + 9, DarkTheme.TEXT_PRIMARY);

            String countText = String.valueOf(p.entries.size());
            int countW = this.textRenderer.getWidth(countText);
            ctx.drawTextWithShadow(this.textRenderer, countText, listX + listW - countW - 8, rowY + 9, DarkTheme.TEXT_SECONDARY);
        }
        ctx.disableScissor();
    }

    private void renderEntryList(DrawContext ctx, int mouseX, int mouseY) {
        int listX = mainX + 8;
        int listW = mainW - 16;
        int listH = listBottom - listTop;

        List<MultiKeyEntry> entries = getFilteredEntries();
        int totalH = entries.size() * (ENTRY_CARD_H + ENTRY_GAP);
        int maxScroll = Math.max(0, totalH - listH);
        entryScroll = Math.max(0, Math.min(entryScroll, maxScroll));

        ctx.enableScissor(listX, listTop, listX + listW, listBottom);
        if (entries.isEmpty()) {
            String emptyMsg = "No keybinds match. Click \"+ Add Bind\" to create one.";
            int msgW = this.textRenderer.getWidth(emptyMsg);
            ctx.drawTextWithShadow(this.textRenderer, emptyMsg, listX + (listW - msgW) / 2, listTop + 36, DarkTheme.TEXT_MUTED);
        } else {
            for (int i = 0; i < entries.size(); i++) {
                MultiKeyEntry entry = entries.get(i);
                int cardY = listTop + i * (ENTRY_CARD_H + ENTRY_GAP) - (int) entryScroll;
                if (cardY + ENTRY_CARD_H < listTop || cardY > listBottom) {
                    continue;
                }

                boolean hovered = mouseX >= listX && mouseX <= listX + listW && mouseY >= cardY && mouseY <= cardY + ENTRY_CARD_H;
                int bg = hovered ? DarkTheme.CARD_HOVER : DarkTheme.CARD_BG;
                int border = entry.enabled ? DarkTheme.BORDER : 0xFF232836;
                DarkTheme.drawPanel(ctx, listX, cardY, listW, ENTRY_CARD_H, bg, border);

                ctx.fill(listX + 1, cardY + 1, listX + 4, cardY + ENTRY_CARD_H - 1,
                    entry.enabled ? DarkTheme.ACCENT : DarkTheme.TEXT_MUTED);

                int textX = listX + 12;
                int maxNameW = Math.max(60, listW - 290);
                String name = this.textRenderer.trimToWidth(entry.name, maxNameW);
                ctx.drawTextWithShadow(this.textRenderer, name, textX, cardY + 9,
                    entry.enabled ? DarkTheme.TEXT_PRIMARY : DarkTheme.TEXT_MUTED);

                String triggerText = entry.trigger != null ? entry.trigger.getDisplayName() : "Unbound";
                int badgeX = textX + this.textRenderer.getWidth(name) + 8;
                DarkTheme.drawBadge(ctx, this.textRenderer, triggerText, badgeX, cardY + 7,
                    DarkTheme.ACCENT_SOFT, DarkTheme.TEXT_PRIMARY);

                int modeBadgeX = badgeX + this.textRenderer.getWidth(triggerText) + 15;
                DarkTheme.drawBadge(ctx, this.textRenderer, entry.mode.name(), modeBadgeX, cardY + 7,
                    0xFF283145, DarkTheme.TEXT_SECONDARY);

                String targetsSummary = formatTargetsSummary(entry.targetKeyIds);
                String trimmedTargets = this.textRenderer.trimToWidth(targetsSummary, listW - 170);
                ctx.drawTextWithShadow(this.textRenderer, trimmedTargets, textX, cardY + 29, DarkTheme.TEXT_SECONDARY);

                int btnY = cardY + 16;
                int delX = listX + listW - 36;
                int editX = delX - 44;
                int togX = editX - 46;

                drawMiniButton(ctx, togX, btnY, 42, 20, entry.enabled ? "ON" : "OFF",
                    entry.enabled ? DarkTheme.SUCCESS : DarkTheme.TEXT_MUTED, mouseX, mouseY);
                drawMiniButton(ctx, editX, btnY, 40, 20, "Edit", DarkTheme.ACCENT, mouseX, mouseY);
                drawMiniButton(ctx, delX, btnY, 28, 20, "X", DarkTheme.DANGER, mouseX, mouseY);
            }
        }
        ctx.disableScissor();
    }

    private void drawMiniButton(DrawContext ctx, int x, int y, int w, int h, String label, int accentColor, int mx, int my) {
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        DarkTheme.drawPanel(ctx, x, y, w, h, hov ? DarkTheme.CARD_SELECTED : DarkTheme.HEADER_BG, hov ? accentColor : DarkTheme.BORDER);
        int tw = this.textRenderer.getWidth(label);
        ctx.drawTextWithShadow(this.textRenderer, label, x + (w - tw) / 2, y + 6, accentColor);
    }

    private String formatTargetsSummary(List<String> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return "No target actions selected";
        }
        StringBuilder sb = new StringBuilder("Triggers: ");
        for (int i = 0; i < targetIds.size(); i++) {
            if (i > 0) {
                sb.append(" + ");
            }
            String id = targetIds.get(i);
            KeyBinding kb = KeyBinding.byId(id);
            sb.append(kb != null ? Text.translatable(kb.getId()).getString() : id);
        }
        return sb.toString();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();

        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int pListX = sideX + 8;
            int pListY = sideY + 50;
            int pListW = sideW - 16;
            int pListH = sideH - 108;
            if (mx >= pListX && mx <= pListX + pListW && my >= pListY && my <= pListY + pListH) {
                MultiKeyConfig cfg = ConfigManager.get();
                for (int i = 0; i < cfg.profiles.size(); i++) {
                    int rowY = pListY + i * (PROFILE_ROW_H + 4) - (int) profileScroll;
                    if (my >= rowY && my <= rowY + PROFILE_ROW_H) {
                        KeybindProfile chosen = cfg.profiles.get(i);
                        cfg.activeProfileId = chosen.id;
                        ConfigManager.save();
                        profileNameField.setText(chosen.name);
                        refreshProfileToggleLabel();
                        entryScroll = 0;
                        return true;
                    }
                }
            }

            int eListX = mainX + 8;
            int eListW = mainW - 16;
            if (mx >= eListX && mx <= eListX + eListW && my >= listTop && my <= listBottom) {
                List<MultiKeyEntry> entries = getFilteredEntries();
                KeybindProfile active = ConfigManager.get().getActiveProfile();
                for (int i = 0; i < entries.size(); i++) {
                    MultiKeyEntry entry = entries.get(i);
                    int cardY = listTop + i * (ENTRY_CARD_H + ENTRY_GAP) - (int) entryScroll;
                    if (my < cardY || my > cardY + ENTRY_CARD_H) {
                        continue;
                    }
                    int btnY = cardY + 16;
                    int delX = eListX + eListW - 36;
                    int editX = delX - 44;
                    int togX = editX - 46;

                    if (inRect(mx, my, togX, btnY, 42, 20)) {
                        entry.enabled = !entry.enabled;
                        ConfigManager.save();
                        return true;
                    }
                    if (inRect(mx, my, editX, btnY, 40, 20) && this.client != null) {
                        this.client.setScreen(new EntryEditorScreen(this, entry.copy(), updated -> {
                            if (active != null) {
                                int idx = active.entries.indexOf(entry);
                                if (idx >= 0) {
                                    active.entries.set(idx, updated);
                                }
                                ConfigManager.save();
                                toast("Updated \"" + updated.name + "\"", DarkTheme.SUCCESS);
                            }
                        }));
                        return true;
                    }
                    if (inRect(mx, my, delX, btnY, 28, 20) && active != null) {
                        active.entries.remove(entry);
                        ConfigManager.save();
                        toast("Removed \"" + entry.name + "\"", DarkTheme.WARNING);
                        return true;
                    }
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= sideX && mouseX <= sideX + sideW && mouseY >= sideY && mouseY <= sideY + sideH) {
            profileScroll -= verticalAmount * 18;
            return true;
        }
        if (mouseX >= mainX && mouseX <= mainX + mainW && mouseY >= listTop && mouseY <= listBottom) {
            entryScroll -= verticalAmount * 24;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        ConfigManager.save();
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
