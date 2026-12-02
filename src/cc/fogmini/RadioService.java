package cc.fogmini;

import cc.fogmini.Stations.Station;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;

/** 后台播放服务：直播（边听边缓存）、缓存离线播放、暂停/停止 */
public class RadioService extends Service {
    public static final String ACTION_PLAY_LIVE = "cc.fogmini.PLAY_LIVE";
    public static final String ACTION_PLAY_CACHED = "cc.fogmini.PLAY_CACHED";
    public static final String ACTION_TOGGLE = "cc.fogmini.TOGGLE";
    public static final String ACTION_STOP = "cc.fogmini.STOP";

    private static final String CHANNEL = "fogwave_mini_radio";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private StreamProxy proxy;
    private Station current;
    private boolean live = false;

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "电台播放", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Fogwave Mini 电台后台播放");
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String a = intent.getAction();
            if (ACTION_PLAY_LIVE.equals(a)) {
                Station s = Stations.find(intent.getStringExtra("id"));
                if (s != null) playLive(s);
            } else if (ACTION_PLAY_CACHED.equals(a)) {
                Station s = Stations.find(intent.getStringExtra("id"));
                if (s != null) playCached(s);
            } else if (ACTION_TOGGLE.equals(a)) {
                toggle();
            } else if (ACTION_STOP.equals(a)) {
                stopAll();
                stopForeground(true);
                stopSelf();
            }
        }
        return START_STICKY;
    }

    private File cacheFile(Station s) {
        return new File(getFilesDir(), "radiocache/" + s.id + ".audio");
    }

    private void saveState() {
        SharedPreferences p = getSharedPreferences("mini", MODE_PRIVATE);
        p.edit().putString("current_name", current == null ? "无" : current.name)
                .putString("current_mode", live ? "直播+自动缓存" : "缓存离线播放").apply();
    }

    private void playLive(final Station s) {
        stopAll();
        current = s;
        live = true;
        saveState();
        showNotification("连接中：" + s.name);
        try {
            proxy = new StreamProxy(s.url, cacheFile(s));
        } catch (IOException e) {
            toast("无法启动缓存代理：" + e.getMessage());
            return;
        }
        player = new MediaPlayer();
        try {
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            player.setDataSource("http://127.0.0.1:" + proxy.getPort() + "/stream.mp3");
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    mp.start();
                    showNotification("直播+缓存：" + s.name);
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    toast("直播连接失败，改播已缓存内容");
                    playCached(s);
                    return true;
                }
            });
            player.prepareAsync();
        } catch (Exception e) {
            toast("播放失败：" + e.getMessage());
            playCached(s);
        }
    }

    private void playCached(Station s) {
        stopAll();
        current = s;
        live = false;
        saveState();
        File f = cacheFile(s);
        if (!f.exists() || f.length() < 4096) {
            toast("这个电台还没有缓存，请先联网播放一会儿");
            showNotification("暂无缓存：" + s.name);
            return;
        }
        showNotification("离线播放：" + s.name);
        player = new MediaPlayer();
        try {
            player.setDataSource(f.getAbsolutePath());
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) { mp.start(); }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    toast("缓存文件无法解码，可能未缓存完整");
                    return true;
                }
            });
            player.prepareAsync();
        } catch (Exception e) {
            toast("离线播放失败：" + e.getMessage());
        }
    }

    private void toggle() {
        if (player != null) {
            try {
                if (player.isPlaying()) {
                    player.pause();
                    showNotification("已暂停：" + (current == null ? "" : current.name));
                } else {
                    player.start();
                    showNotification((live ? "直播+缓存：" : "离线播放：") + (current == null ? "" : current.name));
                }
                return;
            } catch (Throwable ignored) {}
        }
        if (current != null) playCached(current);
    }

    private void stopAll() {
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (Throwable ignored) {}
            try { player.release(); } catch (Throwable ignored) {}
            player = null;
        }
        if (proxy != null) {
            proxy.stopProxy();
            proxy = null;
        }
    }

    @Override public void onDestroy() {
        stopAll();
        super.onDestroy();
    }

    private void showNotification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(this, RadioService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent spi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CHANNEL);
        else b = new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Fogwave Mini")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true);
        b.addAction(android.R.drawable.ic_media_pause, "停止", spi);
        try { startForeground(1, b.build()); } catch (Throwable ignored) {}
    }

    private void toast(final String msg) {
        ui.post(new Runnable() {
            @Override public void run() { Toast.makeText(RadioService.this, msg, Toast.LENGTH_SHORT).show(); }
        });
    }
}
