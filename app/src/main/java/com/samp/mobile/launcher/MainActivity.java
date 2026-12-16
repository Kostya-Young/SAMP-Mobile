package com.samp.mobile.launcher;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.samp.mobile.R;
import com.samp.mobile.game.SAMP;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    // Укажи здесь ссылку на свой manifest.json, когда поднимешь хостинг файлов
    private static final String MANIFEST_URL = "https://example.com";

    private EditText etNickname;
    private Spinner spinnerServers;
    private TextView tvStatus, tvServerInfo, tvCachePath;
    private ProgressBar progressBar;
    private Button btnPlay, btnRepair;

    private final List<ServerItem> servers = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean isDownloading = false;

    static class ServerItem {
        String name;
        String ip;
        int port;

        ServerItem(String name, String ip, int port) {
            this.name = name;
            this.ip = ip;
            this.port = port;
        }

        @Override
        public String toString() {
            return name + " (" + ip + ":" + port + ")";
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etNickname = findViewById(R.id.etNickname);
        spinnerServers = findViewById(R.id.spinnerServers);
        tvStatus = findViewById(R.id.tvStatus);
        tvServerInfo = findViewById(R.id.tvServerInfo);
        tvCachePath = findViewById(R.id.tvCachePath);
        progressBar = findViewById(R.id.progressBar);
        btnPlay = findViewById(R.id.btnPlay);
        btnRepair = findViewById(R.id.btnRepair);

        SharedPreferences prefs = getSharedPreferences("lux_prefs", MODE_PRIVATE);
        etNickname.setText(prefs.getString("nickname", ""));

        File externalDir = getExternalFilesDir(null);
        if (externalDir != null) {
            tvCachePath.setText("Путь: " + externalDir.getAbsolutePath());
        }

        requestPermissionsIfNeeded();
        loadDefaultServers();
        checkCacheAndManifest(false);

        btnPlay.setOnClickListener(v -> onPlayClicked());
        btnRepair.setOnClickListener(v -> checkCacheAndManifest(true));
    }

    private void requestPermissionsIfNeeded() {
        List<String> perms = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
        if (!perms.isEmpty()) {
            ActivityCompat.requestPermissions(this, perms.toArray(new String[0]), 100);
        }
    }

    private void loadDefaultServers() {
        servers.clear();
        servers.add(new ServerItem("Lux Mobile #1 | RED", "127.0.0.1", 7777));
        servers.add(new ServerItem("Lux Mobile #2 | GOLD", "127.0.0.1", 7778));
        updateServerSpinner();
    }

    private void updateServerSpinner() {
        ArrayAdapter<ServerItem> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, servers);
        spinnerServers.setAdapter(adapter);
    }

    private void checkCacheAndManifest(boolean forceRepair) {
        if (isDownloading) return;
        isDownloading = true;
        btnPlay.setEnabled(false);
        tvStatus.setText("Сверка файлов кэша...");
        progressBar.setProgress(0);

        executor.execute(() -> {
            File baseDir = getExternalFilesDir(null);
            if (baseDir == null) {
                runOnUiThread(() -> {
                    tvStatus.setText("Ошибка доступа к памяти устройства");
                    isDownloading = false;
                });
                return;
            }

            try {
                // Пытаемся загрузить manifest.json с сервера
                String jsonStr = downloadString(MANIFEST_URL);
                JSONObject manifest = new JSONObject(jsonStr);

                if (manifest.has("servers")) {
                    JSONArray srvArr = manifest.getJSONArray("servers");
                    List<ServerItem> loaded = new ArrayList<>();
                    for (int i = 0; i < srvArr.length(); i++) {
                        JSONObject s = srvArr.getJSONObject(i);
                        loaded.add(new ServerItem(s.getString("name"), s.getString("ip"), s.getInt("port")));
                    }
                    if (!loaded.isEmpty()) {
                        runOnUiThread(() -> {
                            servers.clear();
                            servers.addAll(loaded);
                            updateServerSpinner();
                        });
                    }
                }

                if (manifest.has("files")) {
                    JSONArray files = manifest.getJSONArray("files");
                    for (int i = 0; i < files.length(); i++) {
                        JSONObject fObj = files.getJSONObject(i);
                        String relPath = fObj.getString("path");
                        String fileUrl = fObj.getString("url");
                        String expectedSha = fObj.optString("sha256", "");

                        File targetFile = new File(baseDir, relPath);
                        boolean needDownload = forceRepair || !targetFile.exists();

                        if (!needDownload && !expectedSha.isEmpty()) {
                            String actualSha = calculateSHA256(targetFile);
                            if (!expectedSha.equalsIgnoreCase(actualSha)) {
                                needDownload = true;
                            }
                        }

                        if (needDownload) {
                            final int index = i + 1;
                            final int total = files.length();
                            runOnUiThread(() -> tvStatus.setText("Загрузка (" + index + "/" + total + "): " + relPath));
                            downloadFile(fileUrl, targetFile, i, total);
                        }
                    }
                }

                runOnUiThread(() -> {
                    progressBar.setProgress(100);
                    tvStatus.setText("Кэш проверен. Можно играть!");
                    btnPlay.setEnabled(true);
                    isDownloading = false;
                });

            } catch (Exception e) {
                // Если manifest.json пока не настроен на хостинге — разрешаем локальный запуск для тестов
                runOnUiThread(() -> {
                    progressBar.setProgress(100);
                    tvStatus.setText("Локальный режим (манифест не подключён)");
                    btnPlay.setEnabled(true);
                    isDownloading = false;
                });
            }
        });
    }

    private void onPlayClicked() {
        String nick = etNickname.getText().toString().trim();
        if (!nick.matches("^[A-Za-z0-9_\\[\\]\\(\\)\\$\\.@=]{3,24}$")) {
            Toast.makeText(this, "Введите корректный ник (3–24 символа, например Ivan_Ivanov)", Toast.LENGTH_LONG).show();
            return;
        }

        getSharedPreferences("lux_prefs", MODE_PRIVATE)
                .edit()
                .putString("nickname", nick)
                .apply();

        ServerItem selected = (ServerItem) spinnerServers.getSelectedItem();
        if (selected == null) return;

        if (!writeSettingsIni(nick, selected.ip, selected.port)) {
            Toast.makeText(this, "Не удалось записать settings.ini", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, SAMP.class);
        startActivity(intent);
    }

    private boolean writeSettingsIni(String nick, String host, int port) {
        try {
            File baseDir = getExternalFilesDir(null);
            if (baseDir == null) return false;

            File sampDir = new File(baseDir, "SAMP");
            if (!sampDir.exists()) sampDir.mkdirs();

            File iniFile = new File(sampDir, "settings.ini");
            String content = "[client]\n" +
                    "name = " + nick + "\n" +
                    "host = " + host + "\n" +
                    "port = " + port + "\n" +
                    "password = \n" +
                    "version = 0.3.7\n" +
                    "autoaim = false\n\n" +
                    "[debug]\n" +
                    "debug = false\n" +
                    "online = true\n\n" +
                    "[gui]\n" +
                    "Font = arial.ttf\n" +
                    "FontSize = 30.0\n" +
                    "FontOutline = 2\n" +
                    "VoiceChatEnable = true\n" +
                    "FPSLimit = 60\n";
try (FileWriter writer = new FileWriter(iniFile, false)) {
writer.write(content);
}
return true;
} catch (Exception e) {
e.printStackTrace();
return false;
}
}
private String downloadString(String urlStr) throws Exception {
HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
conn.setConnectTimeout(5000);
conn.setReadTimeout(5000);
try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
StringBuilder sb = new StringBuilder();
String line;
while ((line = reader.readLine()) != null) sb.append(line);
return sb.toString();
}
}
private void downloadFile(String urlStr, File dest, int fileIdx, int totalFiles) throws Exception {
File parent = dest.getParentFile();
if (parent != null && !parent.exists()) parent.mkdirs();
File tmpFile = new File(dest.getAbsolutePath() + ".tmp");
HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
conn.setConnectTimeout(10000);
conn.setReadTimeout(15000);
int fileLength = conn.getContentLength();
try (InputStream input = new BufferedInputStream(conn.getInputStream());
FileOutputStream output = new FileOutputStream(tmpFile)) {
byte[] data = new byte[8192];
long total = 0;
int count;
while ((count = input.read(data)) != -1) {
total += count;
output.write(data, 0, count);
if (fileLength > 0) {
int filePct = (int) (total * 100 / fileLength);
int overall = ((fileIdx * 100) + filePct) / totalFiles;
runOnUiThread(() -> progressBar.setProgress(overall));
}
}
}
if (dest.exists()) dest.delete();
tmpFile.renameTo(dest);
}
private String calculateSHA256(File file) {
try (InputStream fis = new FileInputStream(file)) {
MessageDigest digest = MessageDigest.getInstance("SHA-256");
byte[] buffer = new byte[8192];
int n;
while ((n = fis.read(buffer)) != -1) {
digest.update(buffer, 0, n);
}
StringBuilder hex = new StringBuilder();
for (byte b : digest.digest()) {
hex.append(String.format("%02x", b));
}
return hex.toString();
} catch (Exception e) {
return "";
}
}
}
