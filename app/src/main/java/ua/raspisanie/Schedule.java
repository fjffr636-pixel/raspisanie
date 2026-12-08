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
        Lesson(int start, int end, String name) {
            this.start = start;
            this.end = end;
            this.name = name;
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
                if (start >= 0 && end > start) {
                    out.add(new Lesson(start, end, m.group(5).trim()));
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

    static String time(int minutes) {
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }
}
