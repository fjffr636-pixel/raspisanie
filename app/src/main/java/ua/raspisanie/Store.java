package ua.raspisanie;

import android.content.Context;
import android.content.SharedPreferences;

/** Тексты уроков по дням: 0 = понедельник, 4 = пятница. */
final class Store {
    static final String[] DAYS = {"Понедельник", "Вторник", "Среда", "Четверг", "Пятница"};

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("schedule", Context.MODE_PRIVATE);
    }

    static String get(Context c, int day) {
        return prefs(c).getString("day" + day, "");
    }

    static void put(Context c, int day, String text) {
        prefs(c).edit().putString("day" + day, text).apply();
    }
}
