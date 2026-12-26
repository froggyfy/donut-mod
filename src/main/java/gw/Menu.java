package gw;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.time.Duration;
import java.time.LocalDateTime;

public class Menu extends Screen {
    private static String sum = "1m";
    private static String word = "го";
    static final int[] COLORS = {0xFF8FB1, 0xFF5555, 0x55DD77, 0x55AAFF, 0xFFD24A, 0xB57BFF};
    private static final String[] NAMES = {"Розовый", "Красный", "Зелёный", "Синий", "Жёлтый", "Фиолетовый"};
    private static int tab;
    private final Giveaway gw;

    public Menu(Giveaway gw) {
        super(Text.literal("Donut Panel"));
        this.gw = gw;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 115;
        button("Профит", x - 50, y + 14, 72, () -> tab(0));
        button("Раздача", x + 26, y + 14, 72, () -> tab(1));
        button("Цвет", x + 102, y + 14, 72, () -> tab(2));
        button("Стрим", x + 178, y + 14, 72, () -> tab(3));
        if (tab == 3) {
            field(x, y + 52, Stream.twitch, v -> Stream.twitch = v);
            field(x, y + 86, "", v -> { if (!v.isBlank()) Stream.key = v; });
            field(x, y + 120, Stream.video, v -> Stream.video = v);
            button("TikTok через TikFinity: " + (Stream.tiktok ? "вкл" : "выкл"), x, y + 144, 200, () -> {
                Stream.tiktok = !Stream.tiktok;
                clearAndInit();
            });
            button("Подключить", x, y + 168, 98, () -> Stream.connect(gw));
            button("Отключить", x + 102, y + 168, 98, Stream::disconnect);
        }
        if (tab == 2) {
            for (int i = 0; i < COLORS.length; i++) {
                int index = i;
                addDrawableChild(ButtonWidget.builder(
                        Text.literal(NAMES[i]).styled(st -> st.withColor(COLORS[index])),
                        b -> gw.profit.setColor(index))
                    .dimensions(x, y + 46 + i * 24, 200, 20).build());
            }
        }
        if (tab != 1) return;

        TextFieldWidget sumField = new TextFieldWidget(textRenderer, x, y + 50, 200, 20, Text.literal("Сумма"));
        sumField.setText(sum);
        sumField.setChangedListener(v -> sum = v);
        addDrawableChild(sumField);

        TextFieldWidget wordField = new TextFieldWidget(textRenderer, x, y + 86, 200, 20, Text.literal("Слово"));
        wordField.setText(word);
        wordField.setChangedListener(v -> word = v);
        addDrawableChild(wordField);

        button("Запустить", x, y + 114, 98, () -> gw.start(sum, word));
        button("Закрыть приём", x + 102, y + 114, 98, gw::stop);
        button("Выбрать победителя", x, y + 138, 200, gw::roll);
        button("Объявление в чат", x, y + 162, 98, () -> toChat(gw.ad()));
        button("/pay в чат", x + 102, y + 162, 98, () -> toChat(gw.pay()));
        button("Отменить", x, y + 186, 64, gw::cancel);
        button("Гонка", x + 68, y + 186, 64, () -> gw.play(this, true));
        button("Рулетка", x + 136, y + 186, 64, () -> gw.play(this, false));
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
            .dimensions(x, y, w, 20).build());
    }

    // Только вставляет текст в строку чата, Enter жмёт игрок
    private void toChat(String text) {
        if (text != null) client.setScreen(new ChatScreen(text, false));
    }

    private void field(int x, int y, String value, java.util.function.Consumer<String> save) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, 200, 20, Text.empty());
        f.setMaxLength(100);
        f.setText(value);
        f.setChangedListener(save);
        addDrawableChild(f);
    }

    private void tab(int index) {
        tab = index;
        clearAndInit();
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        int mid = width / 2;
        int x = mid - 150;
        int y = height / 2 - 115;
        int accent = 0xFF000000 | COLORS[Math.floorMod(gw.profit.color, COLORS.length)];
        c.fill(x - 10, y - 8, x + 310, y + 238, 0xEE141821);
        c.fill(x - 10, y - 8, x + 310, y - 6, accent);
        if (tab == 0) {
            card(c, x, y + 40, 300, 62);
            card(c, x, y + 106, 148, 36);
            card(c, x + 152, y + 106, 148, 36);
        }
        super.render(c, mouseX, mouseY, delta);
        c.drawCenteredTextWithShadow(textRenderer, title, mid, y, accent);
        if (tab == 2) return;
        if (tab == 3) {
            label(c, "Канал Twitch", mid - 100, y + 41);
            label(c, Stream.key.isBlank() ? "Ключ YouTube API" : "Ключ YouTube API (введён, скрыт)", mid - 100, y + 75);
            label(c, "ID видео YouTube", mid - 100, y + 109);
            c.drawCenteredTextWithShadow(textRenderer, Stream.status, mid, y + 196, 0xFFFFFF55);
            c.drawCenteredTextWithShadow(textRenderer, "Участников: " + gw.count(), mid, y + 210, 0xFFFFFFFF);
            return;
        }
        if (tab == 1) {
            c.drawTextWithShadow(textRenderer, "Сумма", mid - 100, y + 39, 0xFFAAAAAA);
            c.drawTextWithShadow(textRenderer, "Слово для участия", mid - 100, y + 75, 0xFFAAAAAA);
            c.drawCenteredTextWithShadow(textRenderer, gw.status, mid, y + 210, 0xFFFFFF55);
            c.drawCenteredTextWithShadow(textRenderer, "Участников: " + gw.count(), mid, y + 224, 0xFFFFFFFF);
            return;
        }
        Profit p = gw.profit;
        p.rollover();
        double day = p.in - p.out;
        label(c, "ПРОФИТ ЗА СЕГОДНЯ", x + 8, y + 46);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x + 8, y + 60);
        c.getMatrices().scale(2.5f, 2.5f);
        c.drawTextWithShadow(textRenderer, Profit.money(day), 0, 0, day < 0 ? 0xFFFF6B6B : 0xFF6BE38F);
        c.getMatrices().popMatrix();
        LocalDateTime now = LocalDateTime.now();
        Duration left = Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay());
        label(c, "До сброса: " + left.toHours() + " ч " + left.toMinutesPart() + " мин", x + 8, y + 88);
        label(c, "Получено", x + 8, y + 112);
        label(c, "Потрачено", x + 160, y + 112);
        c.drawTextWithShadow(textRenderer, Profit.money(p.in), x + 8, y + 126, 0xFFFFFFFF);
        c.drawTextWithShadow(textRenderer, Profit.money(p.out), x + 160, y + 126, 0xFFFFFFFF);
        label(c, "За всё время: " + Profit.money(p.total), x + 8, y + 150);
        label(c, "Последние операции:", x + 8, y + 168);
        int row = y + 182;
        for (String line : p.recent) {
            c.drawTextWithShadow(textRenderer, line, x + 8, row, line.startsWith("+") ? 0xFF6BE38F : 0xFFFF6B6B);
            row += 12;
        }
    }

    private void card(DrawContext c, int x, int y, int w, int h) {
        c.fill(x, y, x + w, y + h, 0xFF222837);
        c.fill(x, y, x + 2, y + h, 0xFF000000 | COLORS[Math.floorMod(gw.profit.color, COLORS.length)]);
    }

    private void label(DrawContext c, String text, int x, int y) {
        c.drawTextWithShadow(textRenderer, text, x, y, 0xFFAAB0C0);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
