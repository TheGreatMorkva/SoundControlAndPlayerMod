package com.example.soundcontrol;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.resources.I18n;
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
    private boolean draggingScrollbar;

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        BackgroundMusicManager.INSTANCE.refreshTracks();
        int cx = width / 2;
        search = new GuiTextField(0, fontRenderer, cx - 145, 28, 290, 18);
        search.setMaxStringLength(100);
        buttonList.clear();
        buttonList.add(new GuiButton(1, cx - 145, height - 55, 48, 20, tr("gui.soundcontrolplayer.play", "Play")));
        buttonList.add(new GuiButton(2, cx - 93, height - 55, 48, 20, tr("gui.soundcontrolplayer.stop", "Stop")));
        buttonList.add(new GuiButton(3, cx - 41, height - 55, 48, 20, tr("gui.soundcontrolplayer.next", "Next")));
        buttonList.add(new GuiButton(4, cx + 11, height - 55, 134, 20, tr("gui.soundcontrolplayer.loop", "Loop")));
        buttonList.add(new GuiButton(5, cx - 145, height - 30, 90, 20, tr("gui.soundcontrolplayer.vanilla_music", "Vanilla music")));
        buttonList.add(new GuiButton(6, cx + 55, height - 30, 90, 20, tr("gui.soundcontrolplayer.refresh", "Refresh")));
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
        if (keyCode == Keyboard.KEY_PRIOR) {
            scrollByPages(-1);
            return;
        }
        if (keyCode == Keyboard.KEY_NEXT) {
            scrollByPages(1);
            return;
        }
        if (keyCode == Keyboard.KEY_HOME) {
            scroll = 0;
            return;
        }
        if (keyCode == Keyboard.KEY_END) {
            scroll = maxScroll();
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
        int barX = width / 2 + 153;
        int listTop = 54;
        int listBottom = height - 92;
        if (mouseButton == 0 && mouseX >= barX - 3 && mouseX <= barX + 9
                && mouseY >= listTop && mouseY < listBottom) {
            draggingScrollbar = true;
            setScrollFromMouse(mouseY);
            return;
        }
        int left = width / 2 - 150;
        int top = 54;
        int bottom = height - 92;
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
        if (draggingScrollbar && clickedMouseButton == 0) setScrollFromMouse(mouseY);
        if (clickedMouseButton == 0 && mouseY >= height - 80 && mouseY <= height - 68) {
            setVolumeFromMouse(mouseX);
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingScrollbar = false;
        super.mouseReleased(mouseX, mouseY, state);
    }

    private int maxScroll() {
        int visible = Math.max(1, (height - 92 - 54) / 18);
        return Math.max(0, filtered.size() - visible);
    }

    private void scrollByPages(int pages) {
        int visible = Math.max(1, (height - 92 - 54) / 18);
        scroll = Math.max(0, Math.min(maxScroll(), scroll + pages * visible));
    }

    private void setScrollFromMouse(int mouseY) {
        int top = 54, bottom = height - 92;
        int trackHeight = Math.max(1, bottom - top);
        int visible = Math.max(1, trackHeight / 18);
        int thumbHeight = Math.max(18, trackHeight * visible / Math.max(1, filtered.size()));
        thumbHeight = Math.min(trackHeight, thumbHeight);
        float fraction = (mouseY - top - thumbHeight / 2.0F) / Math.max(1.0F, trackHeight - thumbHeight);
        scroll = Math.max(0, Math.min(maxScroll(), Math.round(maxScroll() * fraction)));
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
            scroll = Math.max(0, Math.min(maxScroll(), scroll + (wheel > 0 ? -2 : 2)));
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int cx = width / 2;
        BackgroundMusicManager manager = BackgroundMusicManager.INSTANCE;
        String current = manager.getCurrentTrack() == null ? tr("gui.soundcontrolplayer.nothing_playing", "Nothing playing")
                : displayTrackName(manager.getCurrentTrack());
        drawCenteredString(fontRenderer, tr("gui.soundcontrolplayer.title", "Music Player") + " - " + current, cx, 10, 0xFFFFFF);
        search.drawTextBox();

        int left = cx - 150, top = 54, bottom = height - 92;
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
            String label = displayTrackName(id);
            fontRenderer.drawString(fontRenderer.trimStringToWidth(label, 288), left + 6, y + 5, 0xFFFFFF);
        }

        int barX = cx + 153;
        int trackHeight = Math.max(1, bottom - top);
        drawRect(barX, top, barX + 5, bottom, 0xFF444444);
        if (filtered.size() > visible) {
            int thumbHeight = Math.max(18, trackHeight * visible / filtered.size());
            int thumbY = top + (trackHeight - thumbHeight) * scroll / Math.max(1, maxScroll());
            drawRect(barX - 1, thumbY, barX + 6, thumbY + thumbHeight, 0xFFBBBBBB);
        } else {
            drawRect(barX - 1, top, barX + 6, bottom, 0xFF888888);
        }
        drawString(fontRenderer, tr("gui.soundcontrolplayer.volume", "Volume"), cx - 145, height - 77, 0xFFFFFF);
        int vx = cx - 90, vy = height - 76, vw = 235;
        drawRect(vx, vy, vx + vw, vy + 5, 0xFF555555);
        drawRect(vx, vy, vx + Math.round(vw * manager.getVolume()), vy + 5, 0xFF55AAFF);
        drawString(fontRenderer, Math.round(manager.getVolume() * 100) + "%", vx + vw + 5, vy - 4, 0xFFFFFF);

        buttonList.get(3).displayString = tr("gui.soundcontrolplayer.loop", "Loop") + ": "
                + tr("gui.soundcontrolplayer.loop." + manager.getLoopMode().name().toLowerCase(Locale.ROOT), manager.getLoopMode().label);
        buttonList.get(4).displayString = tr("gui.soundcontrolplayer.vanilla", "Vanilla") + ": "
                + tr(manager.isSuppressVanillaMusic() ? "gui.soundcontrolplayer.muted" : "gui.soundcontrolplayer.on", manager.isSuppressVanillaMusic() ? "Muted" : "On");
        super.drawScreen(mouseX, mouseY, partialTicks);
    }


    private String tr(String key, String fallback) {
        return I18n.hasKey(key) ? I18n.format(key) : fallback;
    }

    private String displayTrackName(ResourceLocation id) {
        java.io.File custom = BackgroundMusicManager.INSTANCE.getCustomFile(id);
        if (custom != null) return "[Custom] " + custom.getName();
        String path = id.getResourcePath();
        if ("minecraft".equals(id.getResourceDomain())) {
            if (path.startsWith("music.")) {
                String name = path.substring("music.".length());
                switch (name) {
                    case "game": return tr("gui.soundcontrolplayer.track.game", "In-game music");
                    case "menu": return tr("gui.soundcontrolplayer.track.menu", "Main menu music");
                    case "creative": return tr("gui.soundcontrolplayer.track.creative", "Creative mode music");
                    case "credits": return tr("gui.soundcontrolplayer.track.credits", "Credits music");
                    case "dragon": return tr("gui.soundcontrolplayer.track.dragon", "Ender Dragon music");
                    case "end": return tr("gui.soundcontrolplayer.track.end", "The End music");
                    case "nether": return tr("gui.soundcontrolplayer.track.nether", "Nether music");
                    default: break;
                }
            }
            if (path.startsWith("record.")) {
                return tr("gui.soundcontrolplayer.track.record", "Record") + ": "
                        + titleCase(path.substring("record.".length()));
            }
        }
        return titleCase(id.getResourceDomain() + " / " + path.replace('.', ' ').replace('/', ' '));
    }

    private String titleCase(String value) {
        StringBuilder result = new StringBuilder();
        boolean upper = true;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            result.append(upper ? Character.toUpperCase(c) : c);
            upper = Character.isWhitespace(c) || c == '_' || c == '-';
        }
        return result.toString().replace('_', ' ').replace('-', ' ');
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
