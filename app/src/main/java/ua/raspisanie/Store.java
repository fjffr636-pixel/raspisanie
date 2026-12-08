package ua.raspisanie;

import android.content.Context;
import android.content.SharedPreferences;

/** Тексты уроков по дням: 0 = понедельник, 4 = пятница. */
final class Store {
    static final String[] DAYS = {"Понедельник", "Вторник", "Среда", "Четверг", "Пятница"};
    static final String[] SHORT = {"ПН", "ВТ", "СР", "ЧТ", "ПТ"};

    /** Увеличь число, чтобы при обновлении расписание заменилось заново. */
    private static final int SEED_VERSION = 1;

    private static final String[] DEFAULTS = {
        // Понедельник
        "08:30-09:15 Історія України\n"
      + "09:20-10:05 Біологія і екологія\n"
      + "10:10-10:55 Основи трудового законодавства\n"
      + "11:05-11:50 Основи ринкової галузевої економіки\n"
      + "11:55-12:40 Інформатика\n"
      + "13:40-14:25 Спецтехнологія\n",
        // Вторник
        "08:10-08:55 Спецтехнологія\n"
      + "09:00-09:45 Англійська мова\n"
      + "09:50-10:35 Основи трудового законодавства\n"
      + "10:45-11:30 Українська мова\n"
      + "11:35-12:20 Громадянська освіта\n"
      + "13:20-14:05 Українська література\n"
      + "14:10-14:55 Фізична культура\n"
      + "15:00-15:45 Географія\n",
        // Среда
        "08:10-08:55 Англійська мова\n"
      + "09:00-09:45 Хімія\n"
      + "09:50-10:35 Хімія\n"
      + "10:45-11:30 Математика\n"
      + "11:35-12:20 Математика\n"
      + "12:30-13:15 Фізика і астрономія\n"
      + "14:10-14:55 Фізика і астрономія\n"
      + "15:00-15:45 Біологія і екологія\n",
        // Четверг
        "08:10-08:55 Географія\n"
      + "09:00-09:45 Технології\n"
      + "09:50-10:35 Фізична культура\n"
      + "10:45-11:30 Захист України\n"
      + "11:35-12:20 Охорона праці\n"
      + "13:20-14:05 Біологія і екологія\n"
      + "14:10-14:55 Основи енергозбереження\n"
      + "15:00-15:45 Виховна година\n",
        // Пятница
        "08:10-08:55 Історія Всесвітня\n"
      + "09:00-09:45 Українська література\n"
      + "09:50-10:35 Громадянська освіта\n"
      + "10:45-11:30 Технології\n"
      + "11:35-12:20 Спецтехнологія\n"
      + "12:30-13:15 Географія\n"
      + "13:20-14:05 Фізична культура\n"
    };

    private static SharedPreferences prefs(Context c) {
        SharedPreferences p = c.getSharedPreferences("schedule", Context.MODE_PRIVATE);
        if (p.getInt("seed", 0) < SEED_VERSION) {
            SharedPreferences.Editor e = p.edit();
            for (int i = 0; i < DEFAULTS.length; i++) e.putString("day" + i, DEFAULTS[i]);
            e.putInt("seed", SEED_VERSION).apply();
        }
        return p;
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
