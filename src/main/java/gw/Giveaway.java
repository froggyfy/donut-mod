package gw;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Giveaway implements ClientModInitializer {
    // Ник в конце части до двоеточия; точка в начале бывает у Bedrock-игроков
    private static final Pattern NAME = Pattern.compile("(\\.?[A-Za-z0-9_]{3,16})[^A-Za-z0-9_]*$");
    private static final Pattern VANILLA = Pattern.compile("^<([^>]+)> (.*)$");
    private static final Pattern AMOUNT = Pattern.compile("(?i)\\d+(\\.\\d+)?[kmb]?");

    private final Set<String> players = new LinkedHashSet<>();
    private final SecureRandom random = new SecureRandom();
    Profit profit;
    private boolean open;
    private String word;
    private String amount;
    private String winner;
    String status = "Заполни поля и нажми «Запустить»";

    int count() {
        return players.size();
    }

    @Override
    public void onInitializeClient() {
        profit = new Profit();
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (overlay) return;
            profit.read(msg.getString());
            read(msg.getString());
            String pay = Profit.doublePay(msg.getString());
            if (pay != null) offerDouble(pay);
        });
        ClientReceiveMessageEvents.CHAT.register((msg, signed, sender, params, time) -> read(msg.getString()));

        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.donutgiveaway.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, KeyBinding.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            profit.rollover();
            while (key.wasPressed()) client.setScreen(new Menu(this));
        });
    }

    // Кнопка появляется под платежом; клик только вставляет команду, Enter жмёт игрок
    private void offerDouble(String pay) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.send(() -> client.inGameHud.getChatHud().addMessage(
            Text.literal("[2x] " + pay).styled(s -> s
                .withColor(Menu.COLORS[Math.floorMod(profit.color, Menu.COLORS.length)])
                .withUnderline(true)
                .withClickEvent(new ClickEvent.SuggestCommand(pay)))));
    }

    private final Set<String> entered = new java.util.HashSet<>();

    // Вход со стрима: !слово НикВМайнкрафте, одна заявка на зрителя
    void enter(String user, String message) {
        String[] parts = message.trim().split("\\s+");
        if (!open || parts.length < 2 || !parts[0].equalsIgnoreCase("!" + word.replaceFirst("^!", ""))) return;
        if (parts[1].matches("\\.?\\w{3,16}") && entered.add(user)) players.add(parts[1]);
    }

    void play(Menu menu, boolean race) {
        var list = new ArrayList<>(players);
        boolean ready = !open && !list.isEmpty();
        roll();
        if (ready) MinecraftClient.getInstance().setScreen(new Game(menu, list, winner, race));
    }

    void start(String sum, String keyword) {
        if (!AMOUNT.matcher(sum.trim()).matches()) {
            status = "Сумма должна быть вида 500k, 1m, 2.5b";
            return;
        }
        if (keyword.isBlank()) {
            status = "Впиши слово для участия";
            return;
        }
        amount = sum.trim();
        word = keyword.trim();
        winner = null;
        players.clear();
        entered.clear();
        open = true;
        status = "Приём открыт";
    }

    void stop() {
        open = false;
        status = "Приём закрыт";
    }

    void roll() {
        if (open) status = "Сначала закрой приём";
        else if (players.isEmpty()) status = "Участников нет";
        else {
            winner = new ArrayList<>(players).get(random.nextInt(players.size()));
            players.remove(winner);
            status = "Победитель: " + winner;
        }
    }

    void cancel() {
        open = false;
        winner = null;
        players.clear();
        entered.clear();
        status = "Раздача отменена";
    }

    String ad() {
        return word == null ? null : "Раздача " + amount + "! Напиши в чат: " + word;
    }

    String pay() {
        return winner == null ? null : "/pay " + winner + " " + amount;
    }

    private void read(String line) {
        if (!open) return;
        String head;
        String body;
        Matcher vanilla = VANILLA.matcher(line);
        if (vanilla.matches()) {
            head = vanilla.group(1);
            body = vanilla.group(2);
        } else {
            int colon = line.indexOf(':');
            if (colon < 0) return;
            head = line.substring(0, colon);
            body = line.substring(colon + 1);
        }
        if (head.contains("->") || head.contains("→") || !body.trim().equalsIgnoreCase(word)) return;
        Matcher name = NAME.matcher(head);
        String me = MinecraftClient.getInstance().getSession().getUsername();
        if (name.find() && !name.group(1).equalsIgnoreCase(me)) players.add(name.group(1));
    }

}
