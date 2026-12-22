package pl.visuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Visuals implements ClientModInitializer {
    static final String[] MODULES = {"Watermark", "FPS", "Koordynaty", "Kierunek",
            "Klawisze", "CPS", "Zbroja", "Celownik"};
    static final Properties CONFIG = new Properties();
    private final Deque<Long> clicks = new ArrayDeque<>();
    private boolean wasAttacking;

    static boolean on(String name) {
        return Boolean.parseBoolean(CONFIG.getProperty(name, "true"));
    }

    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("visuals.properties");
    }

    static void toggle(String name) {
        CONFIG.setProperty(name, String.valueOf(!on(name)));
        try (Writer w = Files.newBufferedWriter(file())) {
            CONFIG.store(w, null);
        } catch (IOException ignored) { }
    }

    @Override
    public void onInitializeClient() {
        try (Reader r = Files.newBufferedReader(file())) {
            CONFIG.load(r);
        } catch (IOException ignored) { }

        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Menu Visuals", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Visuals"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.wasPressed()) client.setScreen(new Menu());
        });
        HudRenderCallback.EVENT.register((ctx, tick) -> hud(ctx));
    }

    private void hud(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        long now = System.currentTimeMillis();
        boolean attacking = mc.options.attackKey.isPressed();
        if (attacking && !wasAttacking) clicks.add(now);
        wasAttacking = attacking;
        while (!clicks.isEmpty() && now - clicks.peek() > 1000) clicks.poll();

        int y = 6;
        if (on("Watermark")) y = line(ctx, mc, "VISUALS", y, rainbow());
        if (on("FPS")) y = line(ctx, mc, "FPS: " + mc.getCurrentFps(), y, -1);
        if (on("Koordynaty")) y = line(ctx, mc, String.format("XYZ: %.0f %.0f %.0f",
                mc.player.getX(), mc.player.getY(), mc.player.getZ()), y, -1);
        if (on("Kierunek")) y = line(ctx, mc, "Kierunek: " + mc.player.getHorizontalFacing().asString(), y, -1);
        if (on("CPS")) y = line(ctx, mc, "CPS: " + clicks.size(), y, -1);

        if (on("Klawisze")) {
            key(ctx, mc, mc.options.forwardKey, "W", 28, y);
            key(ctx, mc, mc.options.leftKey, "A", 6, y + 22);
            key(ctx, mc, mc.options.backKey, "S", 28, y + 22);
            key(ctx, mc, mc.options.rightKey, "D", 50, y + 22);
        }

        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        if (on("Zbroja")) {
            int ay = h / 2 - 36;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack s = mc.player.getEquippedStack(slot);
                if (!s.isEmpty()) {
                    ctx.drawItem(s, w - 22, ay);
                    if (s.isDamageable()) {
                        String left = String.valueOf(s.getMaxDamage() - s.getDamage());
                        ctx.drawTextWithShadow(mc.textRenderer, left,
                                w - 26 - mc.textRenderer.getWidth(left), ay + 4, -1);
                    }
                }
                ay += 18;
            }
        }
        if (on("Celownik")) ctx.fill(w / 2 - 1, h / 2 - 1, w / 2 + 1, h / 2 + 1, rainbow());
    }

    private static int rainbow() {
        return 0xFF000000 | MathHelper.hsvToRgb((System.currentTimeMillis() % 4000L) / 4000f, 0.8f, 1f);
    }

    private static int line(DrawContext ctx, MinecraftClient mc, String s, int y, int color) {
        ctx.drawTextWithShadow(mc.textRenderer, s, 6, y, color);
        return y + 12;
    }

    private static void key(DrawContext ctx, MinecraftClient mc, KeyBinding k, String label, int x, int y) {
        ctx.fill(x, y, x + 20, y + 20, k.isPressed() ? 0xCCFFFFFF : 0x80000000);
        ctx.drawTextWithShadow(mc.textRenderer, label, x + 7, y + 6, rainbow());
    }

    static class Menu extends Screen {
        Menu() { super(Text.literal("Visuals")); }

        @Override
        protected void init() {
            for (int i = 0; i < MODULES.length; i++) {
                String name = MODULES[i];
                addDrawableChild(ButtonWidget.builder(label(name), b -> {
                    toggle(name);
                    b.setMessage(label(name));
                }).dimensions(width / 2 - 75, height / 2 - 96 + i * 24, 150, 20).build());
            }
        }

        private static Text label(String name) {
            return Text.literal(name + ": " + (on(name) ? "§aON" : "§cOFF"));
        }

        @Override
        public boolean shouldPause() { return false; }
    }
}
