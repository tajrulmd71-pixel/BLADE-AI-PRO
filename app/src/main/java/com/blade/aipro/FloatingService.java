package com.blade.aipro;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingService extends Service {

    private WindowManager wm;
    private View panel;
    private TextView result;
    private EditText number;
    private int small = 0, big = 0;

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

        number = new EditText(this);
        number.setHint("Enter digit 0-9");
        number.setTextColor(Color.WHITE);
        number.setHintTextColor(Color.LTGRAY);
        number.setInputType(2);
        number.setFocusable(true);
        number.setFocusableInTouchMode(true);

        Button add = new Button(this);
        add.setText("ANALYZE");

        result = new TextView(this);
        result.setTextColor(Color.WHITE);
        result.setText("Small: 0 | Big: 0");

        Button hide = new Button(this);
        hide.setText("CLOSE");

        box.addView(title);
        box.addView(number);
        box.addView(add);
        box.addView(result);
        box.addView(hide);

        number.setOnClickListener(v -> {
            number.requestFocus();
            InputMethodManager imm =
                (InputMethodManager) getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            imm.showSoftInput(number, InputMethodManager.SHOW_IMPLICIT);
        });

        add.setOnClickListener(v -> {
            String s = number.getText().toString();
            if (s.length() == 1) {
                int n = Integer.parseInt(s);
                if (n <= 4) small++;
                else if (n <= 9) big++;

                result.setText("Small: " + small + " | Big: " + big);
                number.setText("");
            }
        });

        hide.setOnClickListener(v -> stopSelf());

        LayoutParams params = new LayoutParams(
            300,
            LayoutParams.WRAP_CONTENT,
            LayoutParams.TYPE_APPLICATION_OVERLAY,
            LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        );

        params.gravity = Gravity.TOP | Gravity.RIGHT;
        params.x = 20;
        params.y = 200;
        params.softInputMode =
            LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

        panel = box;
        wm.addView(panel, params);
    }

    @Override
    public void onDestroy() {
        if (panel != null) wm.removeView(panel);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
