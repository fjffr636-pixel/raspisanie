package ua.raspisanie;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class LessonWidget extends AppWidgetProvider {
    private static final String TICK = "ua.raspisanie.TICK";

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        // Системные события и наш будильник: перерисовать.
        if (!AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(action)
                && !AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED.equals(action)) {
            refresh(context);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        refresh(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                          int id, Bundle options) {
        refresh(context);
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, LessonWidget.class));
        if (ids.length == 0) return;

        Calendar cal = Calendar.getInstance();
        int day = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7; // 0 = понедельник
        int now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        List<Schedule.Lesson> lessons = day < 5
                ? Schedule.parse(Store.get(context, day), null)
                : new ArrayList<>();

        for (int id : ids) {
            int height = manager.getAppWidgetOptions(id)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 200);
            manager.updateAppWidget(id, build(context, day, now, lessons, height));
        }
        // Во время урока раз в минуту двигаем полосу прогресса.
        int tick = Schedule.nextChange(lessons, now);
        if (Schedule.current(lessons, now) >= 0) tick = Math.min(tick, now + 1);
        scheduleTick(context, tick);
    }

    private static RemoteViews build(Context context, int day, int now,
                                     List<Schedule.Lesson> lessons, int height) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        views.setTextViewText(R.id.title,
                (day < 5 ? Store.DAYS[day] : (day == 5 ? "Суббота" : "Воскресенье")).toUpperCase());

        int cur = Schedule.current(lessons, now);
        int next = Schedule.next(lessons, now);
        String after = "";

        if (cur >= 0) {
            countdown(views, lessons.get(cur).end, "До конца урока");
            Schedule.Lesson l = lessons.get(cur);
            views.setProgressBar(R.id.progress, 100, (now - l.start) * 100 / (l.end - l.start), false);
            views.setViewVisibility(R.id.progress, View.VISIBLE);
            after = next >= 0 ? "Дальше: " + label(lessons.get(next)) : "Это последний урок";
        } else if (next >= 0) {
            countdown(views, lessons.get(next).start,
                    next == 0 ? "До начала уроков" : "Перемена");
            after = "Дальше: " + label(lessons.get(next));
        } else {
            views.setViewVisibility(R.id.timer, View.GONE);
            views.setTextViewText(R.id.status,
                    day >= 5 ? "Выходной" : lessons.isEmpty() ? "Уроков нет" : "Уроки закончились");
            for (int step = 1; step <= 7; step++) {
                int d = (day + step) % 7;
                if (d >= 5) continue;
                List<Schedule.Lesson> list = Schedule.parse(Store.get(context, d), null);
                if (!list.isEmpty()) {
                    after = (step == 1 ? "Завтра" : Store.DAYS[d]) + ": " + label(list.get(0));
                    break;
                }
            }
        }
        views.setTextViewText(R.id.after, after);
        int remaining = 0;
        for (Schedule.Lesson l : lessons) if (l.start > now) remaining++;
        views.setTextViewText(R.id.left, lessons.isEmpty() ? after
                : remaining > 0 ? "Впереди уроков: " + remaining : "Всего уроков сегодня: " + lessons.size());

        // Если все уроки не помещаются, прокручиваем к текущему.
        int fit = Math.max(1, (height - 135) / 25);
        int focus = cur >= 0 ? cur : (next >= 0 ? next : lessons.size() - 1);
        int first = Math.max(0, Math.min(focus - 1, lessons.size() - fit));
        if (fit == 1) first = Math.max(0, focus);

        views.removeAllViews(R.id.list);
        for (int i = first; i < Math.min(lessons.size(), first + fit); i++) {
            Schedule.Lesson l = lessons.get(i);
            int layout = i == cur ? R.layout.row_current
                    : l.end <= now ? R.layout.row_done : R.layout.row;
            RemoteViews row = new RemoteViews(context.getPackageName(), layout);
            row.setTextViewText(R.id.row,
                    Schedule.time(l.start) + "–" + Schedule.time(l.end) + "  " + l.name);
            views.addView(R.id.list, row);
        }

        views.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        return views;
    }

    private static String label(Schedule.Lesson l) {
        return l.name + " в " + Schedule.time(l.start);
    }

    /** Живой обратный отсчёт: Android сам обновляет его каждую секунду. */
    private static void countdown(RemoteViews views, int target, String caption) {
        long left = at(target) - System.currentTimeMillis();
        views.setTextViewText(R.id.status, caption);
        views.setViewVisibility(R.id.timer, View.VISIBLE);
        views.setChronometerCountDown(R.id.timer, true);
        views.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + left, null, true);
    }

    private static long at(int minutes) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, minutes / 60);
        c.set(Calendar.MINUTE, minutes % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static void scheduleTick(Context context, int minutes) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent tick = PendingIntent.getBroadcast(context, 0,
                new Intent(context, LessonWidget.class).setAction(TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        long when = at(minutes) + 500; // 24:00 Calendar переносит на следующий день
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC, when, tick);
        } catch (SecurityException e) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC, when, tick);
        }
    }
}
