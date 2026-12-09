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

import java.util.Calendar;
import java.util.List;

public class LessonWidget extends AppWidgetProvider {
    private static final String TICK = "ua.raspisanie.TICK";
    private static final String SHOW_DAY = "ua.raspisanie.SHOW_DAY";
    private static final int[] TABS = {R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4};
    /** Сколько держим выбранный день, прежде чем вернуться к сегодняшнему. */
    private static final long PREVIEW_MS = 60_000;
    /**
     * Таймер считает до момента на 1,5 с позже границы урока: именно столько нужно,
     * чтобы будильник сработал и лаунчер успел перерисовать виджет. Иначе на секунду-две
     * мелькает «-00:01».
     */
    private static final long TIMER_SLACK_MS = 1500;

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (SHOW_DAY.equals(action)) {
            int day = intent.getIntExtra("day", 0);
            Store.preview(context, day == today() ? -1 : day, System.currentTimeMillis() + PREVIEW_MS);
        }
        // Системные события (в том числе разблокировка экрана), нажатие на день
        // и наш будильник: перерисовать.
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

    /** 0 = понедельник, 6 = воскресенье. */
    private static int today() {
        return (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, LessonWidget.class));
        if (ids.length == 0) return;

        Calendar cal = Calendar.getInstance();
        int day = today();
        int now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        List<Schedule.Lesson> lessons = lessons(context, day);
        int preview = Store.previewDay(context, System.currentTimeMillis());

        for (int id : ids) {
            int height = manager.getAppWidgetOptions(id)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 300);
            manager.updateAppWidget(id, build(context, day, now, preview, height));
        }
        // Во время урока и перемены раз в минуту двигаем полосу прогресса.
        int tick = Schedule.nextChange(lessons, now);
        boolean between = Schedule.next(lessons, now) > 0;
        if (Schedule.current(lessons, now) >= 0 || between) tick = Math.min(tick, now + 1);
        long when = at(tick) + 500; // 24:00 Calendar переносит на следующий день
        if (preview >= 0) when = Math.min(when, Store.previewUntil(context) + 500);
        scheduleTick(context, when);
    }

    private static List<Schedule.Lesson> lessons(Context context, int day) {
        return Schedule.parse(day < 5 ? Store.get(context, day) : "", null);
    }

    private static RemoteViews build(Context context, int today, int now, int preview, int height) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        int shown = preview >= 0 ? preview : today;
        List<Schedule.Lesson> lessons = lessons(context, shown);
        boolean live = preview < 0;

        views.setTextViewText(R.id.title,
                (shown < 5 ? Store.DAYS[shown] : shown == 5 ? "Суббота" : "Воскресенье").toUpperCase());
        int end = Schedule.dayEnd(lessons);
        views.setViewVisibility(R.id.ends, end < 0 ? View.GONE : View.VISIBLE);
        if (end >= 0) views.setTextViewText(R.id.ends, "ДО " + Schedule.time(end));

        for (int i = 0; i < 5; i++) {
            boolean selected = i == shown;
            views.setInt(TABS[i], "setBackgroundResource", selected ? R.drawable.tab_selected
                    : i == today ? R.drawable.tab_today : R.drawable.tab);
            views.setTextColor(TABS[i], selected ? 0xFF08090B : 0xFFAEB4C0);
            views.setOnClickPendingIntent(TABS[i], PendingIntent.getBroadcast(context, 10 + i,
                    new Intent(context, LessonWidget.class).setAction(SHOW_DAY).putExtra("day", i),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }

        int cur = live ? Schedule.current(lessons, now) : -1;
        int next = live ? Schedule.next(lessons, now) : -1;
        views.setViewVisibility(R.id.live, cur >= 0 ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.timer, View.GONE);
        views.setViewVisibility(R.id.progress, View.GONE);
        String after = "";

        if (!live) {
            views.setTextViewText(R.id.status,
                    lessons.isEmpty() ? "РАСПИСАНИЕ" : Schedule.count(lessons.size()).toUpperCase());
            views.setTextViewText(R.id.subject, lessons.isEmpty() ? "Уроков нет"
                    : "С " + Schedule.time(lessons.get(0).start) + " до " + Schedule.time(end));
            if (today < 5) after = "Сегодня — кнопка " + Store.SHORT[today];
        } else if (cur >= 0) {
            Schedule.Lesson l = lessons.get(cur);
            views.setTextViewText(R.id.status, ("ИДЁТ УРОК · ДО " + Schedule.time(l.end)
                    + Schedule.roomSuffix(l)).toUpperCase());
            views.setTextViewText(R.id.subject, l.name);
            countdown(views, l.end);
            progress(views, l.start, l.end, now);
            after = next >= 0 ? "Дальше: " + label(lessons.get(next)) : "Это последний урок";
        } else if (next >= 0) {
            Schedule.Lesson l = lessons.get(next);
            views.setTextViewText(R.id.status, ((next == 0 ? "ДО НАЧАЛА УРОКОВ" : "ПЕРЕМЕНА")
                    + " · В " + Schedule.time(l.start) + Schedule.roomSuffix(l)).toUpperCase());
            views.setTextViewText(R.id.subject, l.name);
            countdown(views, l.start);
            if (next > 0) progress(views, lessons.get(next - 1).end, l.start, now);
            after = next + 1 < lessons.size()
                    ? "Потом: " + label(lessons.get(next + 1)) : "Это последний урок";
        } else {
            views.setTextViewText(R.id.status, today >= 5 ? "ОТДЫХАЕМ" : "СЕГОДНЯ");
            views.setTextViewText(R.id.subject,
                    today >= 5 ? "Выходной" : lessons.isEmpty() ? "Уроков нет" : "Уроки закончились");
            for (int step = 1; step <= 7; step++) {
                int d = (today + step) % 7;
                List<Schedule.Lesson> list = lessons(context, d);
                if (!list.isEmpty()) {
                    after = (step == 1 ? "Завтра" : Store.DAYS[d]) + ": " + label(list.get(0));
                    break;
                }
            }
        }
        views.setTextViewText(R.id.after, after);

        // Если все уроки не помещаются, прокручиваем к текущему.
        int fit = Math.max(0, (height - 170) / 28);
        int focus = !live ? 0 : cur >= 0 ? cur : next >= 0 ? next : lessons.size() - 1;
        int first = Math.max(0, Math.min(focus - (fit > 1 ? 1 : 0), lessons.size() - fit));

        views.removeAllViews(R.id.list);
        for (int i = first; i < Math.min(lessons.size(), first + fit); i++) {
            Schedule.Lesson l = lessons.get(i);
            int layout = i == cur ? R.layout.row_current
                    : i == next ? R.layout.row_next
                    : live && l.end <= now ? R.layout.row_done : R.layout.row;
            RemoteViews row = new RemoteViews(context.getPackageName(), layout);
            row.setTextViewText(R.id.num, String.valueOf(i + 1));
            row.setTextViewText(R.id.name, l.name);
            row.setTextViewText(R.id.time, (l.room.isEmpty() ? "" : "к" + l.room + " · ")
                    + Schedule.time(l.start) + "–" + Schedule.time(l.end));
            views.addView(R.id.list, row);
        }

        views.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        return views;
    }

    private static String label(Schedule.Lesson l) {
        return l.name + " в " + Schedule.time(l.start) + Schedule.roomSuffix(l);
    }

    private static void progress(RemoteViews views, int from, int to, int now) {
        if (to <= from) return;
        views.setViewVisibility(R.id.progress, View.VISIBLE);
        views.setProgressBar(R.id.progress, 1000, Math.max(0, (now - from) * 1000 / (to - from)), false);
    }

    /** Живой обратный отсчёт: Android сам обновляет его каждую секунду. */
    private static void countdown(RemoteViews views, int target) {
        long left = at(target) - System.currentTimeMillis();
        if (left <= 0) return; // время уже вышло, таймер не показываем, чтобы не было минуса
        views.setViewVisibility(R.id.timer, View.VISIBLE);
        views.setChronometerCountDown(R.id.timer, true);
        views.setChronometer(R.id.timer,
                SystemClock.elapsedRealtime() + left + TIMER_SLACK_MS, null, true);
    }

    private static long at(int minutes) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, minutes / 60);
        c.set(Calendar.MINUTE, minutes % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static void scheduleTick(Context context, long when) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        // Основной будильник и запасной через 4 секунды: если система отложила
        // или потеряла первый, виджет всё равно перерисуется и таймер не уйдёт в минус.
        set(context, alarms, 0, when);
        set(context, alarms, 1, when + 4000);
    }

    private static void set(Context context, AlarmManager alarms, int code, long when) {
        PendingIntent tick = PendingIntent.getBroadcast(context, code,
                new Intent(context, LessonWidget.class).setAction(TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC, when, tick);
        } catch (SecurityException e) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC, when, tick);
        }
    }
}
