package com.multikey.client.gui;

import com.multikey.client.config.MultiKeyEntry;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public class EntryEditorScreen extends Screen {
    private final Screen parent;
    private final MultiKeyEntry workingCopy;
    private final Consumer<MultiKeyEntry> onSave;
    private final Set<String> selectedIds;

    private TextFieldWidget nameField;
    private TextFieldWidget actionSearchField;
    private ButtonWidget triggerCaptureBtn;
    private ButtonWidget modeBtn;
    private ButtonWidget exactModBtn;

    private boolean capturingTrigger = false;
    private boolean showSelectedOnly = false;
    private double scrollOffset = 0;

    private int winX, winY, winW, winH;
    private int listX, listY, listW, listH;
    private static final int ROW_H = 24;

    public EntryEditorScreen(Screen parent, MultiKeyEntry workingCopy, Consumer<MultiKeyEntry> onSave) {
        super(Text.literal("Edit MultiKey Binding"));
        this.parent = parent;
        this.workingCopy = workingCopy;
        this.workingCopy.normalize();
        this.onSave = onSave;
        this.selectedIds = new LinkedHashSet<>(workingCopy.targetKeyIds);
    }

    @Override
    protected void init() {
        winW = Math.min(this.width - 36, 600);
        winH = Math.min(this.height - 32, 420);
        winX = (this.width - winW) / 2;
        winY = (this.height - winH) / 2;

        int pad = 12;
        int colW = (winW - pad * 3) / 2;

        nameField = new TextFieldWidget(
            this.textRenderer, winX + pad, winY + 46, colW, 20, Text.literal("Binding Name")
        );
        nameField.setMaxLength(40);
        nameField.setText(workingCopy.name);
        addDrawableChild(nameField);

        triggerCaptureBtn = addDrawableChild(ButtonWidget.builder(
            Text.literal(getCaptureButtonText()),
            btn -> {
                capturingTrigger = !capturingTrigger;
                btn.setMessage(Text.literal(getCaptureButtonText()));
            }
        ).dimensions(winX + pad * 2 + colW, winY + 46, colW - 54, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Clear"), btn -> {
            capturingTrigger = false;
            workingCopy.trigger.code = GLFW.GLFW_KEY_UNKNOWN;
            workingCopy.trigger.mouse = false;
            workingCopy.trigger.ctrl = false;
            workingCopy.trigger.shift = false;
            workingCopy.trigger.alt = false;
            triggerCaptureBtn.setMessage(Text.literal(getCaptureButtonText()));
        }).dimensions(winX + winW - pad - 50, winY + 46, 50, 20).build());

        modeBtn = addDrawableChild(ButtonWidget.builder(
            Text.literal("Mode: " + workingCopy.mode.name()),
            btn -> {
                workingCopy.mode = (workingCopy.mode == MultiKeyEntry.TriggerMode.HOLD)
                    ? MultiKeyEntry.TriggerMode.TAP
                    : MultiKeyEntry.TriggerMode.HOLD;
                btn.setMessage(Text.literal("Mode: " + workingCopy.mode.name()));
            }
        ).dimensions(winX + pad, winY + 74, 130, 20).build());

        exactModBtn = addDrawableChild(ButtonWidget.builder(
            Text.literal("Exact Mods: " + (workingCopy.trigger.exactModifiers ? "ON" : "OFF")),
            btn -> {
                workingCopy.trigger.exactModifiers = !workingCopy.trigger.exactModifiers;
                btn.setMessage(Text.literal("Exact Mods: " + (workingCopy.trigger.exactModifiers ? "ON" : "OFF")));
            }
        ).dimensions(winX + pad + 136, winY + 74, 130, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Selected Only: OFF"),
            btn -> {
                showSelectedOnly = !showSelectedOnly;
                btn.setMessage(Text.literal("Selected Only: " + (showSelectedOnly ? "ON" : "OFF")));
                scrollOffset = 0;
            }
        ).dimensions(winX + winW - pad - 134, winY + 74, 134, 20).build());

        actionSearchField = new TextFieldWidget(
            this.textRenderer, winX + pad, winY + 114, winW - pad * 2, 20, Text.literal("Search target actions")
        );
        actionSearchField.setPlaceholder(Text.literal("Search vanilla & modded keybinds (e.g. Sprint, Jump, Hotbar)..."));
        actionSearchField.setChangedListener(s -> scrollOffset = 0);
        addDrawableChild(actionSearchField);

        listX = winX + pad;
        listY = winY + 140;
        listW = winW - pad * 2;
        listH = winH - 184;

        int footY = winY + winH - 30;
        addDrawableChild(ButtonWidget.builder(Text.literal("Save Binding"), btn -> {
            String enteredName = nameField.getText().trim();
            workingCopy.name = enteredName.isEmpty() ? "MultiKey Binding" : enteredName;
            workingCopy.targetKeyIds = new ArrayList<>(selectedIds);
            onSave.accept(workingCopy);
            close();
        }).dimensions(winX + winW - 208, footY, 100, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), btn -> close())
            .dimensions(winX + winW - 102, footY, 90, 20).build());
    }

    private String getCaptureButtonText() {
        if (capturingTrigger) {
            return "> Press Key / Mouse... (ESC cancel) <";
        }
        return "Trigger: " + workingCopy.trigger.getDisplayName();
    }

    private List<KeyBinding> getFilteredKeyBindings() {
        List<KeyBinding> list = new ArrayList<>();
        if (this.client == null || this.client.options == null) {
            return list;
        }
        String query = actionSearchField != null ? actionSearchField.getText().trim().toLowerCase(Locale.ROOT) : "";

        for (KeyBinding kb : this.client.options.allKeys) {
            String id = kb.getId();
            if (id.startsWith("key.multikey.")) {
                continue;
            }
            if (showSelectedOnly && !selectedIds.contains(id)) {
                continue;
            }
            if (!query.isEmpty()) {
                String name = Text.translatable(id).getString().toLowerCase(Locale.ROOT);
                String cat = kb.getCategory().getLabel().getString().toLowerCase(Locale.ROOT);
                if (!name.contains(query) && !cat.contains(query) && !id.toLowerCase(Locale.ROOT).contains(query)) {
                    continue;
                }
            }
            list.add(kb);
        }

        list.sort(Comparator
            .comparing((KeyBinding kb) -> !selectedIds.contains(kb.getId()))
            .thenComparing(kb -> kb.getCategory().getLabel().getString())
            .thenComparing(kb -> Text.translatable(kb.getId()).getString()));
        return list;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, this.width, this.height, DarkTheme.BACKDROP);

        DarkTheme.drawPanel(context, winX, winY, winW, winH, DarkTheme.PANEL_BG, DarkTheme.BORDER);
        context.fill(winX + 1, winY + 1, winX + winW - 1, winY + 32, DarkTheme.HEADER_BG);
        context.fill(winX + 1, winY + 32, winX + winW - 1, winY + 33, DarkTheme.BORDER);

        context.drawTextWithShadow(this.textRenderer, "Edit MultiKey Binding", winX + 12, winY + 12, DarkTheme.TEXT_PRIMARY);
        context.drawTextWithShadow(this.textRenderer, "Name", winX + 12, winY + 36, DarkTheme.TEXT_SECONDARY);
        context.drawTextWithShadow(this.textRenderer, "Trigger Key / Combo (hold Ctrl/Shift/Alt + key)",
            winX + (winW - 36) / 2 + 24, winY + 36, DarkTheme.TEXT_SECONDARY);

        String targetHeader = "Target Client Actions (" + selectedIds.size() + " selected)";
        context.drawTextWithShadow(this.textRenderer, targetHeader, winX + 12, winY + 101, DarkTheme.TEXT_SECONDARY);

        DarkTheme.drawPanel(context, listX, listY, listW, listH, DarkTheme.HEADER_BG, DarkTheme.BORDER);
        renderActionList(context, mouseX, mouseY);

        context.drawTextWithShadow(this.textRenderer,
            workingCopy.mode == MultiKeyEntry.TriggerMode.HOLD
                ? "HOLD: Keeps target actions pressed while trigger is held."
                : "TAP: Fires target actions once per trigger press.",
            winX + 12, winY + winH - 24, DarkTheme.TEXT_MUTED);

        super.render(context, mouseX, mouseY, deltaTicks);
    }

    private void renderActionList(DrawContext ctx, int mouseX, int mouseY) {
        List<KeyBinding> keys = getFilteredKeyBindings();
        int maxScroll = Math.max(0, keys.size() * (ROW_H + 2) - (listH - 8));
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        ctx.enableScissor(listX + 2, listY + 2, listX + listW - 2, listY + listH - 2);
        for (int i = 0; i < keys.size(); i++) {
            KeyBinding kb = keys.get(i);
            int rowY = listY + 4 + i * (ROW_H + 2) - (int) scrollOffset;
            if (rowY + ROW_H < listY || rowY > listY + listH) {
                continue;
            }

            boolean selected = selectedIds.contains(kb.getId());
            boolean hovered = mouseX >= listX + 4 && mouseX <= listX + listW - 4 && mouseY >= rowY && mouseY <= rowY + ROW_H;
            int bg = selected ? DarkTheme.CARD_SELECTED : (hovered ? DarkTheme.CARD_HOVER : DarkTheme.CARD_BG);
            int border = selected ? DarkTheme.BORDER_ACCENT : DarkTheme.BORDER;

            DarkTheme.drawPanel(ctx, listX + 4, rowY, listW - 8, ROW_H, bg, border);

            int cbX = listX + 10;
            int cbY = rowY + 6;
            DarkTheme.drawPanel(ctx, cbX, cbY, 12, 12, selected ? DarkTheme.ACCENT : DarkTheme.HEADER_BG, DarkTheme.BORDER);
            if (selected) {
                ctx.fill(cbX + 3, cbY + 3, cbX + 9, cbY + 9, DarkTheme.TEXT_PRIMARY);
            }

            String actionName = Text.translatable(kb.getId()).getString();
            String categoryName = kb.getCategory().getLabel().getString();
            String boundKey = kb.getBoundKeyLocalizedText().getString();

            ctx.drawTextWithShadow(this.textRenderer, actionName, cbX + 18, rowY + 8, DarkTheme.TEXT_PRIMARY);

            String meta = categoryName + "  [" + boundKey + "]";
            int metaW = this.textRenderer.getWidth(meta);
            ctx.drawTextWithShadow(this.textRenderer, meta, listX + listW - metaW - 12, rowY + 8, DarkTheme.TEXT_SECONDARY);
        }
        ctx.disableScissor();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (capturingTrigger) {
            int key = input.key();
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                capturingTrigger = false;
                triggerCaptureBtn.setMessage(Text.literal(getCaptureButtonText()));
                return true;
            }
            if (isModifierKey(key)) {
                return true;
            }
            workingCopy.trigger.mouse = false;
            workingCopy.trigger.code = key;
            workingCopy.trigger.ctrl = input.hasCtrl();
            workingCopy.trigger.shift = input.hasShift();
            workingCopy.trigger.alt = input.hasAlt();
            capturingTrigger = false;
            triggerCaptureBtn.setMessage(Text.literal(getCaptureButtonText()));
            return true;
        }

        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (capturingTrigger) {
            workingCopy.trigger.mouse = true;
            workingCopy.trigger.code = click.button();
            if (this.client != null && this.client.getWindow() != null) {
                Window w = this.client.getWindow();
                workingCopy.trigger.ctrl = InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_CONTROL)
                    || InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_RIGHT_CONTROL);
                workingCopy.trigger.shift = InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_SHIFT)
                    || InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_RIGHT_SHIFT);
                workingCopy.trigger.alt = InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_ALT)
                    || InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_RIGHT_ALT);
            }
            capturingTrigger = false;
            triggerCaptureBtn.setMessage(Text.literal(getCaptureButtonText()));
            return true;
        }

        double mx = click.x();
        double my = click.y();
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
            && mx >= listX + 4 && mx <= listX + listW - 4 && my >= listY + 2 && my <= listY + listH - 2) {
            List<KeyBinding> keys = getFilteredKeyBindings();
            for (int i = 0; i < keys.size(); i++) {
                int rowY = listY + 4 + i * (ROW_H + 2) - (int) scrollOffset;
                if (my >= rowY && my <= rowY + ROW_H) {
                    String id = keys.get(i).getId();
                    if (!selectedIds.remove(id)) {
                        selectedIds.add(id);
                    }
                    return true;
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= listX && mouseX <= listX + listW && mouseY >= listY && mouseY <= listY + listH) {
            scrollOffset -= verticalAmount * 22;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private static boolean isModifierKey(int key) {
        return key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL
            || key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT
            || key == GLFW.GLFW_KEY_LEFT_ALT || key == GLFW.GLFW_KEY_RIGHT_ALT
            || key == GLFW.GLFW_KEY_LEFT_SUPER || key == GLFW.GLFW_KEY_RIGHT_SUPER;
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
