package com.example.soundcontrol;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MusicPlayerGui extends GuiScreen {
    private GuiTextField search;
    private final List<ResourceLocation> filtered = new ArrayList<ResourceLocation>();
    private int scroll;
    private int selected = -1;
    private int volumeDrag = -1;

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        BackgroundMusicManager.INSTANCE.refreshTracks();
        int cx = width / 2;
        search = new GuiTextField(0, fontRenderer, cx - 145, 28, 290, 18);
        search.setMaxStringLength(100);
        buttonList.clear();
        buttonList.add(new GuiButton(1, cx - 145, height - 55, 48, 20, "Play"));
        buttonList.add(new GuiButton(2, cx - 93, height - 55, 48, 20, "Stop"));
        buttonList.add(new GuiButton(3, cx - 41, height - 55, 48, 20, "Next"));
        buttonList.add(new GuiButton(4, cx + 11, height - 55, 134, 20, "Loop"));
        buttonList.add(new GuiButton(5, cx - 145, height - 30, 90, 20, "Vanilla music"));
        buttonList.add(new GuiButton(6, cx + 55, height - 30, 90, 20, "Refresh"));
        filterTracks();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private void filterTracks() {
        String q = search == null ? "" : search.getText().toLowerCase(Locale.ROOT).trim();
        filtered.clear();
        for (ResourceLocation id : BackgroundMusicManager.INSTANCE.getTracks()) {
            if (q.isEmpty() || id.toString().toLowerCase(Locale.ROOT).contains(q)
                    || id.getResourceDomain().toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(id);
            }
        }
        scroll = 0;
        selected = filtered.isEmpty() ? -1 : 0;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        BackgroundMusicManager manager = BackgroundMusicManager.INSTANCE;
        switch (button.id) {
            case 1:
                if (selected >= 0 && selected < filtered.size()) manager.play(filtered.get(selected));
                break;
            case 2: manager.stop(); break;
            case 3: manager.playNext(); break;
            case 4: manager.cycleLoopMode(); break;
            case 5: manager.toggleSuppressVanillaMusic(); break;
            case 6: manager.refreshTracks(); filterTracks(); break;
            default: break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (search.textboxKeyTyped(typedChar, keyCode)) {
            filterTracks();
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN && selected >= 0 && selected < filtered.size()) {
            BackgroundMusicManager.INSTANCE.play(filtered.get(selected));
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        search.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0 && mouseY >= height - 80 && mouseY <= height - 68) {
            setVolumeFromMouse(mouseX);
        }
        int left = width / 2 - 150;
        int top = 54;
        int bottom = height - 62;
        if (mouseButton == 0 && mouseX >= left && mouseX <= left + 300
                && mouseY >= top && mouseY < bottom) {
            int index = scroll + (mouseY - top) / 18;
            if (index >= 0 && index < filtered.size()) {
                selected = index;
                if (filtered.get(index).equals(BackgroundMusicManager.INSTANCE.getCurrentTrack())
                        && !BackgroundMusicManager.INSTANCE.isPlaying()) {
                    BackgroundMusicManager.INSTANCE.play(filtered.get(index));
                }
            }
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (clickedMouseButton == 0 && mouseY >= height - 80 && mouseY <= height - 68) {
            setVolumeFromMouse(mouseX);
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    private void setVolumeFromMouse(int mouseX) {
        int start = width / 2 - 90;
        int widthOfSlider = 235;
        float value = (mouseX - start) / (float) widthOfSlider;
        BackgroundMusicManager.INSTANCE.setVolume(Math.max(0.0F, Math.min(1.0F, value)));
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int visible = Math.max(1, (height - 62 - 54) / 18);
            int max = Math.max(0, filtered.size() - visible);
            scroll = Math.max(0, Math.min(max, scroll + (wheel > 0 ? -2 : 2)));
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int cx = width / 2;
        BackgroundMusicManager manager = BackgroundMusicManager.INSTANCE;
        String current = manager.getCurrentTrack() == null ? "Nothing playing"
                : manager.getCurrentTrack().toString();
        drawCenteredString(fontRenderer, "Music Player - " + current, cx, 10, 0xFFFFFF);
        search.drawTextBox();

        int left = cx - 150, top = 54, bottom = height - 62;
        drawRect(left, top, left + 300, bottom, 0xAA101010);
        int visible = Math.max(1, (bottom - top) / 18);
        for (int i = 0; i < visible && scroll + i < filtered.size(); i++) {
            int index = scroll + i;
            ResourceLocation id = filtered.get(index);
            int y = top + i * 18;
            if (index == selected) drawRect(left + 1, y, left + 299, y + 18, 0xAA555555);
            if (id.equals(manager.getCurrentTrack()) && manager.isPlaying()) {
                drawRect(left + 1, y, left + 3, y + 18, 0xFF55FF55);
            }
            String label = id.toString();
            fontRenderer.drawString(fontRenderer.trimStringToWidth(label, 288), left + 6, y + 5, 0xFFFFFF);
        }

        drawString(fontRenderer, "Volume", cx - 145, height - 77, 0xFFFFFF);
        int vx = cx - 90, vy = height - 76, vw = 235;
        drawRect(vx, vy, vx + vw, vy + 5, 0xFF555555);
        drawRect(vx, vy, vx + Math.round(vw * manager.getVolume()), vy + 5, 0xFF55AAFF);
        drawString(fontRenderer, Math.round(manager.getVolume() * 100) + "%", vx + vw + 5, vy - 4, 0xFFFFFF);

        buttonList.get(3).displayString = "Loop: " + manager.getLoopMode().label;
        buttonList.get(4).displayString = "Vanilla: " + (manager.isSuppressVanillaMusic() ? "Muted" : "On");
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
