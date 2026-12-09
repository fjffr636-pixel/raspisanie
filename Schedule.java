package ua.raspisanie;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Логика расписания без Android. Время хранится в минутах от начала суток. */
final class Schedule {
    static final class Lesson {
        final int start, end;
        final String name;
        /** Кабинет, например «26» или «24/27». Пустая строка, если не указан. */
        final String room;
        Lesson(int start, int end, String name, String room) {
            this.start = start;
            this.end = end;
            this.name = name;
            this.room = room == null ? "" : room;
        }
        Lesson(int start, int end, String name) {
            this(start, end, name, "");
        }
    }

    private static final Pattern LINE = Pattern.compile(
            "^(\\d{1,2})[:.](\\d{2})\\s*[-–—]\\s*(\\d{1,2})[:.](\\d{2})\\s+(.+)$");

    /** Разбирает текст дня. Непонятные строки добавляет в bad. */
    static List<Lesson> parse(String text, List<String> bad) {
        List<Lesson> out = new ArrayList<>();
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            Matcher m = LINE.matcher(line);
            if (m.matches()) {
                int start = minutes(m.group(1), m.group(2));
                int end = minutes(m.group(3), m.group(4));
                // «название | кабинет»
                String rest = m.group(5);
                String name = rest, room = "";
                int bar = rest.lastIndexOf('|');
                if (bar >= 0) {
                    name = rest.substring(0, bar).trim();
                    room = rest.substring(bar + 1).trim();
                }
                if (start >= 0 && end > start && !name.isEmpty()) {
                    out.add(new Lesson(start, end, name, room));
                    continue;
                }
            }
            if (bad != null) bad.add(line);
        }
        Collections.sort(out, (a, b) -> a.start - b.start);
        return out;
    }

    private static int minutes(String h, String m) {
        int hh = Integer.parseInt(h), mm = Integer.parseInt(m);
        return hh < 24 && mm < 60 ? hh * 60 + mm : -1;
    }

    /** Индекс идущего сейчас урока или -1. */
    static int current(List<Lesson> day, int now) {
        for (int i = 0; i < day.size(); i++) {
            if (now >= day.get(i).start && now < day.get(i).end) return i;
        }
        return -1;
    }

    /** Индекс первого урока, который ещё не начался, или -1. */
    static int next(List<Lesson> day, int now) {
        for (int i = 0; i < day.size(); i++) {
            if (day.get(i).start > now) return i;
        }
        return -1;
    }

    /** Ближайший момент, когда виджет должен измениться (1440 = полночь). */
    static int nextChange(List<Lesson> day, int now) {
        int best = 24 * 60;
        for (Lesson l : day) {
            if (l.start > now) best = Math.min(best, l.start);
            if (l.end > now) best = Math.min(best, l.end);
        }
        return best;
    }

    /** Обратно в текст: тот же формат, что понимает parse. */
    static String format(List<Lesson> day) {
        StringBuilder out = new StringBuilder();
        for (Lesson l : day) {
            out.append(time(l.start)).append('-').append(time(l.end))
                    .append(' ').append(l.name);
            if (!l.room.isEmpty()) out.append(" | ").append(l.room);
            out.append('\n');
        }
        return out.toString();
    }

    /** Во сколько заканчивается последний урок, или -1. */
    static int dayEnd(List<Lesson> day) {
        int end = -1;
        for (Lesson l : day) end = Math.max(end, l.end);
        return end;
    }

    static String count(int n) {
        int a = n % 100, b = n % 10;
        String word = a >= 11 && a <= 14 ? "уроков" : b == 1 ? "урок" : b >= 2 && b <= 4 ? "урока" : "уроков";
        return n + " " + word;
    }

    static String time(int minutes) {
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    /** « · каб. 26» или пустая строка. */
    static String roomSuffix(Lesson l) {
        return l.room.isEmpty() ? "" : " · каб. " + l.room;
    }
}
