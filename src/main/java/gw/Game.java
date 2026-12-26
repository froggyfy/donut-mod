package gw;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Победитель уже выбран случайно, игра только показывает результат
final class Game extends Screen {
    private final Screen parent;
    private final boolean race;
    private final String winner;
    private final List<String> shown;
    private final long start = System.currentTimeMillis();

    Game(Screen parent, List<String> players, String winner, boolean race) {
        super(Text.literal(race ? "Гонка" : "Рулетка"));
        this.parent = parent;
        this.race = race;
        this.winner = winner;
        List<String> others = new ArrayList<>(players);
        others.remove(winner);
        Collections.shuffle(others);
        shown = new ArrayList<>(others.subList(0, Math.min(others.size(), race ? 5 : 9)));
        shown.add(winner);
        Collections.shuffle(shown);
    }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> close())
            .dimensions(width / 2 - 50, height - 26, 100, 20).build());
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        float t = Math.min(1f, (System.currentTimeMillis() - start) / 6000f);
        int n = shown.size();
        c.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFFFFFFF);
        if (race) {
            int step = Math.min(34, (height - 70) / n);
            int finish = width - 60;
            c.fill(finish + 12, 24, finish + 14, 24 + n * step, 0xFFFFFFFF);
            for (int i = 0; i < n; i++) {
                String name = shown.get(i);
                float speed = name.equals(winner) ? 1f : 0.6f + Math.floorMod(name.hashCode(), 35) / 100f;
                float wobble = (float) Math.sin(t * 12 + i) * 0.03f * (1 - t);
                int x = 40 + (int) ((finish - 40) * Math.max(0, t * speed + wobble));
                person(c, x, 26 + i * step, name, t < 1);
            }
        } else {
            int total = n * 4 + shown.indexOf(winner);
            int current = (int) (total * (1 - Math.pow(1 - t, 3))) % n;
            for (int i = 0; i < n; i++) {
                int x = width / 2 - 160 + (i % 5) * 70;
                int y = 40 + (i / 5) * 60;
                if (i == current) c.fill(x - 4, y - 4, x + 44, y + 40, 0x88FFD24A);
                person(c, x + 14, y, shown.get(i), false);
            }
        }
        if (t >= 1) c.drawCenteredTextWithShadow(textRenderer, "Победитель: " + winner, width / 2, height - 40, 0xFFFFD24A);
    }

    private void person(DrawContext c, int x, int y, String name, boolean running) {
        int shirt = 0xFF000000 | (name.hashCode() & 0xFFFFFF) | 0x404040;
        int swing = running && System.currentTimeMillis() / 150 % 2 == 0 ? 2 : 0;
        c.fill(x + 2, y, x + 10, y + 8, 0xFFE0AC7E);
        c.fill(x + 4, y + 3, x + 5, y + 4, 0xFF000000);
        c.fill(x + 7, y + 3, x + 8, y + 4, 0xFF000000);
        c.fill(x + 1, y + 8, x + 11, y + 17, shirt);
        c.fill(x + 2 - swing, y + 17, x + 5 - swing, y + 23, 0xFF34406B);
        c.fill(x + 7 + swing, y + 17, x + 10 + swing, y + 23, 0xFF34406B);
        c.drawCenteredTextWithShadow(textRenderer, name, x + 6, y + 25, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
