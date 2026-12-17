package com.samp.mobile.game.ui;

import android.app.Activity;
import android.view.Choreographer;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.constraintlayout.widget.ConstraintLayout;

import com.samp.mobile.R;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class LuxHudManager {

    private final Activity activity;
    private final ConstraintLayout hudLayout;
    private final TextView tvHudMoney;
    private final TextView tvHudInfo;

    private int frameCount = 0;
    private long lastTimeNanos = 0;
    private int currentFps = 60;
    private int playerId = 0;

    public LuxHudManager(Activity activity) {
        this.activity = activity;

        hudLayout = (ConstraintLayout) activity.getLayoutInflater().inflate(R.layout.layout_lux_hud, null);
        activity.addContentView(hudLayout, new ConstraintLayout.LayoutParams(-1, -1));

        tvHudMoney = hudLayout.findViewById(R.id.tvHudMoney);
        tvHudInfo = hudLayout.findViewById(R.id.tvHudInfo);

        Button btnInventory = hudLayout.findViewById(R.id.btnHudInventory);
        Button btnMap = hudLayout.findViewById(R.id.btnHudMap);
        Button btnSettings = hudLayout.findViewById(R.id.btnHudSettings);

        btnInventory.setOnClickListener(v ->
                Toast.makeText(activity, "Инвентарь (скоро на Этапе 3)", Toast.LENGTH_SHORT).show()
        );

        btnMap.setOnClickListener(v ->
                Toast.makeText(activity, "Карта мира (скоро на Этапе 4)", Toast.LENGTH_SHORT).show()
        );

        btnSettings.setOnClickListener(v ->
                Toast.makeText(activity, "Настройки Lux Mobile (скоро на Этапе 5)", Toast.LENGTH_SHORT).show()
        );

        startFpsCounter();
    }

    public void show() {
        activity.runOnUiThread(() -> hudLayout.setVisibility(View.VISIBLE));
    }

    public void hide() {
        activity.runOnUiThread(() -> hudLayout.setVisibility(View.GONE));
    }

    public void updateMoney(long money) {
        activity.runOnUiThread(() -> {
            DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
            symbols.setGroupingSeparator(' ');
            DecimalFormat formatter = new DecimalFormat("#,###", symbols);
            tvHudMoney.setText(formatter.format(money));
        });
    }

    public void setPlayerId(int id) {
        this.playerId = id;
    }

    private void startFpsCounter() {
        Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() {
            @Override
            public void doFrame(long frameTimeNanos) {
                if (lastTimeNanos > 0) {
                    frameCount++;
                    long diff = frameTimeNanos - lastTimeNanos;
                    if (diff >= 1_000_000_000L) {
                        currentFps = (int) Math.round((frameCount * 1_000_000_000.0) / diff);
                        frameCount = 0;
                        lastTimeNanos = frameTimeNanos;
                        if (hudLayout.getVisibility() == View.VISIBLE) {
                            tvHudInfo.setText("ID: " + playerId + " • FPS: " + currentFps);
                        }
                    }
                } else {
                    lastTimeNanos = frameTimeNanos;
                }
                Choreographer.getInstance().postFrameCallback(this);
            }
        });
    }
}
