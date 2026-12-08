package ua.raspisanie;

import android.content.Context;
import android.content.SharedPreferences;

/** Тексты уроков по дням: 0 = понедельник, 4 = пятница. */
final class Store {
    static final String[] DAYS = {"Понедельник", "Вторник", "Среда", "Четверг", "Пятница"};
    static final String[] SHORT = {"ПН", "ВТ", "СР", "ЧТ", "ПТ"};

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("schedule", Context.MODE_PRIVATE);
    }

    static String get(Context c, int day) {
        return prefs(c).getString("day" + day, "");
    }

    static void put(Context c, int day, String text) {
        prefs(c).edit().putString("day" + day, text).apply();
    }

    /** Запоминает день, выбранный на виджете (-1 = вернуться к сегодняшнему). */
    static void preview(Context c, int day, long until) {
        prefs(c).edit().putInt("preview", day).putLong("previewUntil", until).apply();
    }

    static int previewDay(Context c, long now) {
        return now < previewUntil(c) ? prefs(c).getInt("preview", -1) : -1;
    }

    static long previewUntil(Context c) {
        return prefs(c).getLong("previewUntil", 0);
    }
}
