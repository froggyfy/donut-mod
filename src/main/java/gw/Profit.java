package gw;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Profit {
    private static final String SUM = "\\$\\s?([\\d,]+(?:\\.\\d+)?)\\s?([KMBTkmbt]?)";
    // Строка должна совпасть целиком, поэтому "Ник: X paid you $1M" из общего чата не считается
    private static final Pattern IN = Pattern.compile("(?<name>\\.?\\w{3,16}) paid you " + SUM + "\\.?");
    private static final Pattern OUT = Pattern.compile("You paid \\.?\\w{3,16} " + SUM + "\\.?");
    private static final Pattern BUY = Pattern.compile("You bought .+ for " + SUM + "\\.?");

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("donutprofit-day.properties");
    private String day = LocalDate.now().toString();
    double in, out, total;
    int color;
    final Deque<String> recent = new ArrayDeque<>();

    Profit() {
        if (!Files.exists(file)) return;
        try (var r = Files.newBufferedReader(file)) {
            Properties p = new Properties();
            p.load(r);
            day = p.getProperty("day", day);
            in = Double.parseDouble(p.getProperty("in", "0"));
            out = Double.parseDouble(p.getProperty("out", "0"));
            total = Double.parseDouble(p.getProperty("total", "0"));
            color = Integer.parseInt(p.getProperty("color", "0"));
        } catch (IOException | NumberFormatException e) {
            System.err.println("[donutprofit] не удалось прочитать файл: " + e);
        }
    }

    // Новый день по часам компьютера: дневные цифры обнуляются
    void rollover() {
        String today = LocalDate.now().toString();
        if (today.equals(day)) return;
        day = today;
        in = out = 0;
        recent.clear();
        save();
    }

    void setColor(int index) {
        color = index;
        save();
    }

    // Команда возврата в двойном размере или null, если это не входящий платёж
    static String doublePay(String line) {
        Matcher m = IN.matcher(line.replaceAll("§.", "").trim());
        if (!m.matches()) return null;
        // value() читает группы 1 и 2, а здесь первой идёт ник
        double v = parse(m.group(2), m.group(3));
        return "/pay " + m.group("name") + " " + money(v * 2).replace("$", "");
    }

    void read(String line) {
        String text = line.replaceAll("§.", "").trim();
        Matcher m;
        if ((m = IN.matcher(text)).matches()) add(value(m), true);
        else if ((m = OUT.matcher(text)).matches() || (m = BUY.matcher(text)).matches()) add(value(m), false);
    }

    private static double value(Matcher m) {
        return parse(m.group(m.groupCount() - 1), m.group(m.groupCount()));
    }

    private static double parse(String number, String suffix) {
        double v = Double.parseDouble(number.replace(",", ""));
        return v * switch (suffix.toUpperCase(Locale.ROOT)) {
            case "K" -> 1e3;
            case "M" -> 1e6;
            case "B" -> 1e9;
            case "T" -> 1e12;
            default -> 1;
        };
    }

    private void add(double v, boolean income) {
        rollover();
        if (income) in += v; else out += v;
        total += income ? v : -v;
        recent.addFirst((income ? "+" : "-") + money(v));
        while (recent.size() > 4) recent.removeLast();
        save();
    }

    static String money(double v) {
        String sign = v < 0 ? "-" : "";
        double a = Math.abs(v);
        String[] units = {"", "K", "M", "B", "T"};
        int i = 0;
        while (a >= 1000 && i < 4) {
            a /= 1000;
            i++;
        }
        String n = String.format(Locale.ROOT, "%.2f", a).replaceAll("\\.?0+$", "");
        return sign + "$" + n + units[i];
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("day", day);
        p.setProperty("in", String.valueOf(in));
        p.setProperty("out", String.valueOf(out));
        p.setProperty("total", String.valueOf(total));
        p.setProperty("color", String.valueOf(color));
        try (var w = Files.newBufferedWriter(file)) {
            p.store(w, null);
        } catch (IOException e) {
            System.err.println("[donutprofit] не удалось сохранить: " + e);
        }
    }
}
