
package com.blade.aipro;

import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

public class FloatingService extends Service {

    private WindowManager wm;
    private View panel;
    private TextView result;
    private TextView historyView;
    private TextView prediction;
    private BroadcastReceiver receiver;
    private boolean registered = false;

    private int small = 0;
    private int big = 0;

    @Override
    public void onCreate() {
        super.onCreate();

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(18, 18, 18, 18);
        box.setBackgroundColor(Color.DKGRAY);

        TextView title = new TextView(this);
        title.setText("BLADE AI PRO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);

        EditText number = new EditText(this);
        number.setHint("Enter digit 0-9");
        number.setTextColor(Color.WHITE);
        number.setHintTextColor(Color.LTGRAY);
        number.setInputType(2);

        Button add = new Button(this);
        add.setText("ANALYZE");

        result = new TextView(this);
        result.setTextColor(Color.WHITE);
        result.setText("Small: 0 | Big: 0");

        historyView = new TextView(this);
        historyView.setTextColor(Color.WHITE);
        historyView.setText("History: Waiting...");

        prediction = new TextView(this);
        prediction.setTextColor(Color.YELLOW);
        prediction.setTextSize(17);
        prediction.setText("Estimated next: Waiting...");

        Button hide = new Button(this);
        hide.setText("CLOSE");

        box.addView(title);
        box.addView(number);
        box.addView(add);
        box.addView(result);
        box.addView(historyView);
        box.addView(prediction);
        box.addView(hide);

        add.setOnClickListener(v -> {
            String s = number.getText().toString();

            if (s.length() == 1) {
                int n = Integer.parseInt(s);

                if (n >= 0 && n <= 9) {
                    if (n <= 4) small++;
                    else big++;

                    result.setText(
                        "Small: " + small + " | Big: " + big
                    );

                    number.setText("");
                }
            }
        });

        hide.setOnClickListener(v -> stopSelf());

        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String digits = intent.getStringExtra("digits");

                if (digits != null && !digits.isEmpty()) {
                    analyzeHistory(digits);
                }
            }
        };

        IntentFilter filter =
            new IntentFilter("com.blade.aipro.HISTORY_READ");

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                receiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            );
        } else {
            registerReceiver(receiver, filter);
        }

        registered = true;

        int flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;

        WindowManager.LayoutParams params =
            new WindowManager.LayoutParams(
                300,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
            );

        params.gravity = Gravity.TOP | Gravity.RIGHT;
        params.x = 20;
        params.y = 200;
        params.softInputMode =
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

        panel = box;
        wm.addView(panel, params);
    }

    private void analyzeHistory(String data) {

        String[] digits = data.split(",");

        int smallCount = 0;
        int bigCount = 0;
        int total = 0;
        int lastNumber = -1;

        ArrayList<Integer> recent = new ArrayList<>();

        for (String item : digits) {
            try {
                int n = Integer.parseInt(item.trim());

                if (n >= 0 && n <= 9) {
                    recent.add(n);
                }
            } catch (Exception e) {
                // Ignore invalid text
            }
        }

        int start = Math.max(0, recent.size() - 10);

        StringBuilder lastDigits = new StringBuilder();

        for (int i = start; i < recent.size(); i++) {
            int n = recent.get(i);

            lastNumber = n;
            total++;

            if (n <= 4) smallCount++;
            else bigCount++;

            if (lastDigits.length() > 0) {
                lastDigits.append(" ");
            }

            lastDigits.append(n);
        }

        if (total == 0) return;

        historyView.setText("Last digits: " + lastDigits);

        result.setText(
            "Small: " + smallCount + " | Big: " + bigCount
        );

        if (smallCount > bigCount) {
            prediction.setText(
                "Estimated next: SMALL"
            );
        } else if (bigCount > smallCount) {
            prediction.setText(
                "Estimated next: BIG"
            );
        } else if (lastNumber >= 0 && lastNumber <= 4) {
            prediction.setText(
                "Estimated next: SMALL (tie)"
            );
        } else {
            prediction.setText(
                "Estimated next: BIG (tie)"
            );
        }
    }

    @Override
    public void onDestroy() {

        if (registered && receiver != null) {
            unregisterReceiver(receiver);
        }

        if (panel != null) {
            wm.removeView(panel);
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
