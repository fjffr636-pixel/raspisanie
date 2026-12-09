package ua.raspisanie;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF08090B,
            GREY = 0xFF8F96A6, CARD = 0xFF14161C, LINE = 0x2EFFFFFF;
    private static final String[] SUBJECTS = {
            "Алгебра", "Геометрия", "Математика", "Украинский язык", "Украинская литература",
            "Английский язык", "Зарубежная литература", "История Украины", "Всемирная история",
            "Физика", "Химия", "Биология", "География", "Информатика", "Физкультура",
            "Технологии", "Искусство", "Защита Украины", "Правоведение"};

    private final TextView[] tabs = new TextView[5];
    private LinearLayout list;
    private TextView summary;
    private int day;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int today = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7;
        day = state != null ? state.getInt("day") : today < 5 ? today : 0;

        LinearLayout box = column();
        box.setPadding(dp(18), dp(24), dp(18), dp(24));

        TextView header = text("РАСПИСАНИЕ", 32, WHITE, true);
        header.setLetterSpacing(0.08f);
        box.addView(header);
        box.addView(text("Выбери день и добавь уроки", 14, GREY, false));

        LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < 5; i++) {
            final int d = i;
            tabs[i] = text(Store.SHORT[i], 15, WHITE, true);
            tabs[i].setGravity(Gravity.CENTER);
            tabs[i].setOnClickListener(v -> show(d));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(44), 1);
            if (i > 0) p.leftMargin = dp(6);
            row.addView(tabs[i], p);
        }
        box.addView(row, spaced(18));

        summary = text("", 14, GREY, true);
        box.addView(summary, spaced(14));
        list = column();
        box.addView(list);

        box.addView(button("+  ДОБАВИТЬ УРОК", true, v -> edit(-1)), spaced(14));
        box.addView(button("СКОПИРОВАТЬ ИЗ ДРУГОГО ДНЯ", false, v -> copy()), spaced(8));
        box.addView(button("ВИДЖЕТ НА ГЛАВНЫЙ ЭКРАН", false, v -> pin()), spaced(8));

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);
        show(day);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("day", day);
    }

    private List<Schedule.Lesson> lessons(int d) {
        return Schedule.parse(Store.get(this, d), null);
    }

    private void save(List<Schedule.Lesson> lessons) {
        Store.put(this, day, Schedule.format(lessons));
        LessonWidget.refresh(this);
        show(day);
    }

    private void show(int d) {
        day = d;
        for (int i = 0; i < 5; i++) {
            tabs[i].setBackground(shape(i == d ? WHITE : CARD, i == d ? WHITE : LINE));
            tabs[i].setTextColor(i == d ? BLACK : WHITE);
        }
        List<Schedule.Lesson> lessons = lessons(d);
        summary.setText(lessons.isEmpty() ? Store.DAYS[d] + ": уроков пока нет"
                : Store.DAYS[d] + " · " + Schedule.count(lessons.size()) + " · с "
                + Schedule.time(lessons.get(0).start) + " до " + Schedule.time(Schedule.dayEnd(lessons)));

        list.removeAllViews();
        for (int i = 0; i < lessons.size(); i++) {
            Schedule.Lesson l = lessons.get(i);
            final int index = i;
            LinearLayout card = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            card.setBackground(shape(CARD, LINE));
            card.setOnClickListener(v -> edit(index));
            card.addView(text(String.valueOf(i + 1), 22, GREY, true),
                    new LinearLayout.LayoutParams(dp(34), -2));
            LinearLayout info = column();
            info.addView(text(l.name, 18, WHITE, true));
            info.addView(text(Schedule.time(l.start) + " – " + Schedule.time(l.end)
                    + Schedule.roomSuffix(l), 14, GREY, false));
            card.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            list.addView(card, spaced(8));

            // Карточки выезжают по очереди.
            card.setAlpha(0);
            card.setTranslationX(dp(32));
            card.animate().alpha(1).translationX(0).setStartDelay(i * 40L).setDuration(280)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    /** index = -1 для нового урока. */
    private void edit(int index) {
        List<Schedule.Lesson> lessons = lessons(day);
        String name = "";
        String room = "";
        int[] time = {8 * 60 + 30, 9 * 60 + 15};
        if (index >= 0) {
            Schedule.Lesson l = lessons.get(index);
            name = l.name;
            room = l.room;
            time[0] = l.start;
            time[1] = l.end;
        } else if (!lessons.isEmpty()) {
            // Новый урок: через 10 минут после последнего и такой же длины.
            Schedule.Lesson last = lessons.get(lessons.size() - 1);
            time[0] = Math.min(last.end + 10, 23 * 60);
            time[1] = Math.min(time[0] + last.end - last.start, 23 * 60 + 59);
        }

        LinearLayout form = column();
        form.setPadding(dp(20), dp(8), dp(20), 0);
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        field.setHint("Название урока");
        field.setText(name);
        form.addView(field);
        form.addView(button("ВЫБРАТЬ ПРЕДМЕТ", false, v -> pickSubject(field)), spaced(6));

        EditText roomField = new EditText(this);
        roomField.setSingleLine(true);
        roomField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(10)});
        roomField.setHint("Кабинет (например 26 или 24/27)");
        roomField.setText(room);
        form.addView(roomField, spaced(10));

        TextView start = button("", false, null);
        TextView end = button("", false, null);
        Runnable labels = () -> {
            start.setText("НАЧАЛО   " + Schedule.time(time[0]));
            end.setText("КОНЕЦ   " + Schedule.time(time[1]));
        };
        labels.run();
        start.setOnClickListener(v -> pickTime(time[0], value -> {
            // Конец сдвигаем вместе с началом, длина урока сохраняется.
            time[1] = Math.min(value + Math.max(1, time[1] - time[0]), 23 * 60 + 59);
            time[0] = value;
            labels.run();
        }));
        end.setOnClickListener(v -> pickTime(time[1], value -> {
            time[1] = value;
            labels.run();
        }));
        form.addView(start, spaced(14));
        form.addView(end, spaced(8));

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(index < 0 ? "Новый урок" : "Урок " + (index + 1))
                .setView(form)
                .setPositiveButton("Сохранить", null)
                .setNegativeButton("Отмена", null);
        if (index >= 0) {
            builder.setNeutralButton("Удалить", (d, w) -> {
                lessons.remove(index);
                save(lessons);
            });
        }
        AlertDialog dialog = builder.show();
        // Свой обработчик, чтобы окно не закрывалось при ошибке.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = field.getText().toString().replace('\n', ' ').replace('|', ' ').trim();
            String cabinet = roomField.getText().toString().replace('\n', ' ').replace('|', ' ').trim();
            if (title.isEmpty()) {
                toast("Выбери предмет или впиши название");
            } else if (time[1] <= time[0]) {
                toast("Урок должен кончаться позже, чем начинается");
            } else {
                if (index >= 0) lessons.remove(index);
                lessons.add(new Schedule.Lesson(time[0], time[1], title, cabinet));
                lessons.sort((a, b) -> a.start - b.start);
                save(lessons);
                dialog.dismiss();
            }
        });
    }

    private void pickSubject(EditText field) {
        // Сначала то, что уже есть в расписании, потом общий список.
        Set<String> names = new LinkedHashSet<>();
        for (int d = 0; d < 5; d++) for (Schedule.Lesson l : lessons(d)) names.add(l.name);
        for (String s : SUBJECTS) names.add(s);
        String[] items = names.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Предмет")
                .setItems(items, (d, i) -> field.setText(items[i])).show();
    }

    private interface TimeResult {
        void set(int minutes);
    }

    private void pickTime(int value, TimeResult result) {
        new TimePickerDialog(this, R.style.Picker, (v, h, m) -> result.set(h * 60 + m),
                value / 60, value % 60, true).show();
    }

    private void copy() {
        List<Integer> from = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int d = 0; d < 5; d++) {
            if (d != day && !lessons(d).isEmpty()) {
                from.add(d);
                names.add(Store.DAYS[d]);
            }
        }
        if (from.isEmpty()) {
            toast("В других днях пока нет уроков");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Откуда копировать")
                .setItems(names.toArray(new String[0]), (d, i) -> {
                    Runnable go = () -> save(lessons(from.get(i)));
                    if (lessons(day).isEmpty()) {
                        go.run();
                    } else {
                        new AlertDialog.Builder(this)
                                .setMessage("Заменить уроки в этом дне (" + Store.DAYS[day] + ")?")
                                .setPositiveButton("Заменить", (a, b) -> go.run())
                                .setNegativeButton("Отмена", null).show();
                    }
                }).show();
    }

    private void pin() {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(
                new ComponentName(this, LessonWidget.class), null, null)) {
            toast("Удерживай палец на рабочем столе и выбери «Виджеты»");
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout.LayoutParams spaced(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif-condensed",
                bold ? Typeface.BOLD_ITALIC : Typeface.NORMAL));
        return view;
    }

    private TextView button(String label, boolean filled, View.OnClickListener click) {
        TextView view = text(label, 15, filled ? BLACK : WHITE, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(14), dp(12), dp(14));
        view.setBackground(shape(filled ? WHITE : CARD, filled ? WHITE : LINE));
        view.setOnClickListener(click);
        return view;
    }

    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(dp(1), stroke);
        d.setCornerRadius(dp(12));
        return d;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
