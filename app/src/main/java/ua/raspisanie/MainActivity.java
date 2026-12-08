package ua.raspisanie;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private final EditText[] fields = new EditText[5];

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        TextView help = new TextView(this);
        help.setText("Каждый урок с новой строки:\n08:30-09:15 Математика");
        box.addView(help);

        for (int i = 0; i < 5; i++) {
            TextView title = new TextView(this);
            title.setText(Store.DAYS[i]);
            title.setTextSize(18);
            title.setPadding(0, pad, 0, 0);
            box.addView(title);

            EditText field = new EditText(this);
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            field.setMinLines(4);
            field.setGravity(Gravity.TOP);
            field.setHint("08:30-09:15 Математика");
            field.setText(Store.get(this, i));
            fields[i] = field;
            box.addView(field);
        }

        Button save = new Button(this);
        save.setText("Сохранить");
        save.setOnClickListener(v -> save());
        box.addView(save);

        Button add = new Button(this);
        add.setText("Добавить виджет на экран");
        add.setOnClickListener(v -> {
            save();
            AppWidgetManager manager = getSystemService(AppWidgetManager.class);
            if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(
                    new ComponentName(this, LessonWidget.class), null, null)) {
                toast("Удерживай палец на рабочем столе и выбери «Виджеты»");
            }
        });
        box.addView(add);

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override
    protected void onPause() {
        super.onPause();
        store();
    }

    private void store() {
        for (int i = 0; i < 5; i++) Store.put(this, i, fields[i].getText().toString());
        LessonWidget.refresh(this);
    }

    private void save() {
        store();
        for (int i = 0; i < 5; i++) {
            List<String> bad = new ArrayList<>();
            Schedule.parse(fields[i].getText().toString(), bad);
            if (!bad.isEmpty()) {
                toast(Store.DAYS[i] + ", не понял строку: " + bad.get(0));
                return;
            }
        }
        toast("Сохранено");
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
