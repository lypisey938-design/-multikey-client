package com.multikey.client.gui;

import net.minecraft.client.gui.DrawContext;

public final class DarkTheme {
    public static final int BACKDROP = 0xCC0B0E14;
    public static final int PANEL_BG = 0xF0131722;
    public static final int CARD_BG = 0xFF1A202E;
    public static final int CARD_HOVER = 0xFF222A3D;
    public static final int CARD_SELECTED = 0xFF26334D;
    public static final int HEADER_BG = 0xFF0F131C;

    public static final int BORDER = 0xFF2B354B;
    public static final int BORDER_ACCENT = 0xFF3B82F6;

    public static final int ACCENT = 0xFF3B82F6;
    public static final int ACCENT_SOFT = 0x443B82F6;
    public static final int SUCCESS = 0xFF22C55E;
    public static final int DANGER = 0xFFEF4444;
    public static final int WARNING = 0xFFF59E0B;

    public static final int TEXT_PRIMARY = 0xFFF8FAFC;
    public static final int TEXT_SECONDARY = 0xFF94A3B8;
    public static final int TEXT_MUTED = 0xFF64748B;

    private DarkTheme() {
    }

    public static void drawPanel(DrawContext ctx, int x, int y, int width, int height, int bgColor, int borderColor) {
        ctx.fill(x, y, x + width, y + height, bgColor);
        ctx.drawStrokedRectangle(x, y, width, height, borderColor);
    }

    public static void drawBadge(DrawContext ctx, net.minecraft.client.font.TextRenderer tr,
                                 String label, int x, int y, int bgColor, int textColor) {
        int padX = 5;
        int w = tr.getWidth(label) + padX * 2;
        int h = 13;
        ctx.fill(x, y, x + w, y + h, bgColor);
        ctx.drawTextWithShadow(tr, label, x + padX, y + 3, textColor);
    }
}
