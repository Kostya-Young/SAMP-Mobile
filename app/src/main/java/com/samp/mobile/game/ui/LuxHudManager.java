package com.samp.mobile.game.ui;

import android.app.Activity;
import android.graphics.Color;
import android.view.Choreographer;
import android.view.View;
import android.widget.ImageButton;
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
    private final TextView tvHudFps;
    private final TextView tvHudPlayerInfo;

    private int frameCount = 0;
    private long lastTimeNanos = 0;
    private boolean micEnabled = false;

    public LuxHudManager(Activity activity) {
        this.activity = activity;

        hudLayout = (ConstraintLayout) activity.getLayoutInflater().inflate(R.layout.layout_lux_hud, null);
        activity.addContentView(hudLayout, new ConstraintLayout.LayoutParams(-1, -1));

        tvHudMoney = hudLayout.findViewById(R.id.tvHudMoney);
        tvHudFps = hudLayout.findViewById(R.id.tvHudFps);
        tvHudPlayerInfo = hudLayout.findViewById(R.id.tvHudPlayerInfo);

        View radarClickZone = hudLayout.findViewById(R.id.radarClickZone);
        ImageButton btnInventory = hudLayout.findViewById(R.id.btnHudInventory);
        ImageButton btnMic = hudLayout.findViewById(R.id.btnHudMic);

        // Нажатие на круглый радар открывает Карту (где будет кнопка Настроек)
        radarClickZone.setOnClickListener(v ->
                Toast.makeText(activity, "Карта мира и Настройки (скоро на следующем шаге)", Toast.LENGTH_SHORT).show()
        );

        // Кнопка Инвентаря
        btnInventory.setOnClickListener(v ->
                Toast.makeText(activity, "Инвентарь (скоро на следующем шаге)", Toast.LENGTH_SHORT).show()
        );

        // Переключение микрофона
        btnMic.setOnClickListener(v -> {
            micEnabled = !micEnabled;
            btnMic.setColorFilter(micEnabled ? Color.parseColor("#4CAF50") : Color.WHITE);
            Toast.makeText(activity, micEnabled ? "Микрофон включён" : "Микрофон выключен", Toast.LENGTH_SHORT).show();
        });

        startFpsCounter();
    }

    public void show() {
        activity.runOnUiThread(() -> hudLayout.setVisibility(View.VISIBLE));
    }

    public void hide() {
        activity.runOnUiThread(() -> hudLayout.setVisibility(View.GONE));
    }

    public void updateFromNative(int money, int playerId, String nickname) {
        activity.runOnUiThread(() -> {
            DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
            symbols.setGroupingSeparator(' ');
            DecimalFormat formatter = new DecimalFormat("#,###", symbols);
            tvHudMoney.setText(formatter.format(money));
            tvHudPlayerInfo.setText("ID: " + playerId + " • " + nickname);
        });
    }

    private void startFpsCounter() {
        Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() {
            @Override
            public void doFrame(long frameTimeNanos) {
                if (lastTimeNanos > 0) {
                    frameCount++;
                    long diff = frameTimeNanos - lastTimeNanos;
                    if (diff >= 1_000_000_000L) {
                        int fps = (int) Math.round((frameCount * 1_000_000_000.0) / diff);
                        frameCount = 0;
                        lastTimeNanos = frameTimeNanos;
                        if (hudLayout.getVisibility() == View.VISIBLE) {
                            tvHudFps.setText("FPS: " + fps);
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
