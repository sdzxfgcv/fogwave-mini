package cc.fogmini;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;

public class MainActivity extends Activity {
    private TextView status;
    private ArrayAdapter<Stations.Station> adapter;
    private int selected = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 7);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(244, 248, 252));

        TextView title = new TextView(this);
        title.setText("Fogwave Mini · 14 个电台（边听边缓存）");
        title.setTextSize(18);
        title.setTextColor(Color.rgb(24, 48, 78));
        title.setPadding(16, 18, 16, 6);
        root.addView(title);

        status = new TextView(this);
        status.setTextSize(13);
        status.setTextColor(Color.rgb(80, 100, 120));
        status.setPadding(16, 0, 16, 12);
        root.addView(status);

        final ListView list = new ListView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        list.setLayoutParams(lp);
        list.setDividerHeight(1);
        root.addView(list);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(8, 8, 8, 12);
        root.addView(bar);

        bar.addView(button("▶ 直播+缓存", new View.OnClickListener() {
            @Override public void onClick(View v) { play(true); }
        }));
        bar.addView(button("⏵ 离线缓存", new View.OnClickListener() {
            @Override public void onClick(View v) { play(false); }
        }));
        bar.addView(button("⏸/▶", new View.OnClickListener() {
            @Override public void onClick(View v) { command(RadioService.ACTION_TOGGLE); }
        }));
        bar.addView(button("停止", new View.OnClickListener() {
            @Override public void onClick(View v) { command(RadioService.ACTION_STOP); }
        }));

        adapter = new ArrayAdapter<Stations.Station>(this, android.R.layout.simple_list_item_1, Stations.ALL) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView t = (TextView) super.getView(position, convertView, parent);
                Stations.Station s = getItem(position);
                long size = cacheSize(s);
                t.setText(s.name + "  [" + s.bitrate + "]\n    缓存 " + fmt(size)
                        + (size > 0 ? " · 可离线听" : " · 播放后自动生成"));
                t.setTextSize(15);
                t.setTextColor(position == selected ? Color.rgb(20, 90, 190) : Color.rgb(30, 40, 50));
                t.setBackgroundColor(position == selected ? Color.rgb(225, 238, 255) : Color.TRANSPARENT);
                t.setPadding(14, 10, 10, 10);
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                selected = position;
                adapter.notifyDataSetChanged();
                updateStatus();
            }
        });

        setContentView(root);
        updateStatus();
        handler.postDelayed(tick, 1500);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateStatus();
            handler.postDelayed(this, 1500);
        }
    };

    @Override protected void onDestroy() {
        handler.removeCallbacks(tick);
        super.onDestroy();
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(2, 0, 2, 0);
        b.setLayoutParams(p);
        return b;
    }

    private void play(boolean live) {
        Stations.Station s = Stations.ALL[selected];
        Intent i = new Intent(this, RadioService.class);
        i.setAction(live ? RadioService.ACTION_PLAY_LIVE : RadioService.ACTION_PLAY_CACHED);
        i.putExtra("id", s.id);
        start(i);
    }

    private void command(String action) {
        Intent i = new Intent(this, RadioService.class);
        i.setAction(action);
        start(i);
    }

    private void start(Intent i) {
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
        else startService(i);
    }

    private long cacheSize(Stations.Station s) {
        File f = new File(getFilesDir(), "radiocache/" + s.id + ".audio");
        return f.exists() ? f.length() : 0L;
    }

    private void updateStatus() {
        if (status == null) return;
        SharedPreferences p = getSharedPreferences("mini", MODE_PRIVATE);
        String name = p.getString("current_name", "无");
        String mode = p.getString("current_mode", "未播放");
        long total = 0;
        for (Stations.Station s : Stations.ALL) total += cacheSize(s);
        status.setText("当前：" + name + "（" + mode + "）｜总缓存 " + fmt(total)
                + "\n选中电台后点「直播+缓存」；以后可点「离线缓存」断网收听");
    }

    private static String fmt(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + "KB";
        return String.format(java.util.Locale.US, "%.1fMB", bytes / (1024.0 * 1024.0));
    }
}
