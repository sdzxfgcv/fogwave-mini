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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView status;
    private Button tabLive, tabHistory, primary;
    private ArrayAdapter<Stations.Station> adapter;
    private final ArrayList<Stations.Station> history = new ArrayList<Stations.Station>();
    private boolean historyMode = false;
    private int selectedLive = 0;
    private int selectedHistory = 0;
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
        title.setText("Fogwave Mini · 电台");
        title.setTextSize(18);
        title.setTextColor(Color.rgb(24, 48, 78));
        title.setPadding(16, 16, 16, 6);
        root.addView(title);

        status = new TextView(this);
        status.setTextSize(13);
        status.setTextColor(Color.rgb(80, 100, 120));
        status.setPadding(16, 0, 16, 10);
        root.addView(status);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(8, 0, 8, 8);
        root.addView(tabs);
        tabLive = tabButton("📻 电台直播");
        tabHistory = tabButton("🕘 历史播放");
        tabLive.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMode(false); }
        });
        tabHistory.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMode(true); }
        });
        tabs.addView(tabLive);
        tabs.addView(tabHistory);

        final ListView list = new ListView(this);
        list.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        list.setDividerHeight(1);
        root.addView(list);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(8, 8, 8, 12);
        root.addView(bar);
        primary = button("", new View.OnClickListener() {
            @Override public void onClick(View v) { play(); }
        });
        Button toggle = button("⏸/▶", new View.OnClickListener() {
            @Override public void onClick(View v) { command(RadioService.ACTION_TOGGLE); }
        });
        Button stop = button("停止", new View.OnClickListener() {
            @Override public void onClick(View v) { command(RadioService.ACTION_STOP); }
        });
        bar.addView(primary);
        bar.addView(toggle);
        bar.addView(stop);

        adapter = new ArrayAdapter<Stations.Station>(this,
                android.R.layout.simple_list_item_1, new ArrayList<Stations.Station>()) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView t = (TextView) super.getView(position, convertView, parent);
                Stations.Station s = getItem(position);
                int sel = historyMode ? selectedHistory : selectedLive;
                if (historyMode) {
                    File f = cacheFile(s);
                    t.setText(s.name + "\n    已缓存 " + fmt(f.length()) + " · "
                            + time(f.lastModified()) + " · 点击离线播放");
                } else {
                    t.setText(s.name + "  [" + s.bitrate + "]");
                }
                t.setTextSize(15);
                t.setTextColor(position == sel ? Color.rgb(20, 90, 190) : Color.rgb(30, 40, 50));
                t.setBackgroundColor(position == sel ? Color.rgb(225, 238, 255) : Color.TRANSPARENT);
                t.setPadding(14, 10, 10, 10);
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                if (historyMode) {
                    selectedHistory = position;
                    adapter.notifyDataSetChanged();
                    play();                       // 历史项点击即离线播放
                } else {
                    selectedLive = position;
                    adapter.notifyDataSetChanged();
                    updateStatus();
                }
            }
        });

        setContentView(root);
        switchMode(false);
        handler.postDelayed(tick, 1500);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateStatus();
            if (historyMode) adapter.notifyDataSetChanged();
            handler.postDelayed(this, 1500);
        }
    };

    @Override protected void onDestroy() {
        handler.removeCallbacks(tick);
        super.onDestroy();
    }

    private Button tabButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(2, 0, 2, 0);
        b.setLayoutParams(p);
        return b;
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(2, 0, 2, 0);
        b.setLayoutParams(p);
        return b;
    }

    private void switchMode(boolean history) {
        historyMode = history;
        if (history) refreshHistory();
        adapter.clear();
        if (history) adapter.addAll(history);
        else adapter.addAll(Arrays.asList(Stations.ALL));
        adapter.notifyDataSetChanged();
        tabLive.setBackgroundColor(history ? Color.rgb(225, 230, 236) : Color.rgb(20, 100, 210));
        tabLive.setTextColor(history ? Color.rgb(80, 90, 100) : Color.WHITE);
        tabHistory.setBackgroundColor(history ? Color.rgb(20, 100, 210) : Color.rgb(225, 230, 236));
        tabHistory.setTextColor(history ? Color.WHITE : Color.rgb(80, 90, 100));
        primary.setText(history ? "⏵ 播放缓存" : "▶ 播放直播");
        updateStatus();
    }

    private void refreshHistory() {
        history.clear();
        for (Stations.Station s : Stations.ALL) {
            File f = cacheFile(s);
            if (f.exists() && f.length() > 4096) history.add(s);
        }
        Collections.sort(history, new Comparator<Stations.Station>() {
            @Override public int compare(Stations.Station a, Stations.Station b) {
                return Long.compare(cacheFile(b).lastModified(), cacheFile(a).lastModified());
            }
        });
        if (selectedHistory >= history.size()) selectedHistory = 0;
    }

    private void play() {
        Intent i = new Intent(this, RadioService.class);
        if (historyMode) {
            if (history.isEmpty()) return;
            i.setAction(RadioService.ACTION_PLAY_CACHED);
            i.putExtra("id", history.get(selectedHistory).id);
        } else {
            i.setAction(RadioService.ACTION_PLAY_LIVE);
            i.putExtra("id", Stations.ALL[selectedLive].id);
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
        else startService(i);
        handler.postDelayed(new Runnable() {
            @Override public void run() { if (historyMode) refreshHistory(); }
        }, 1000);
    }

    private void command(String action) {
        Intent i = new Intent(this, RadioService.class);
        i.setAction(action);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
        else startService(i);
    }

    private File cacheFile(Stations.Station s) {
        return new File(getFilesDir(), "radiocache/" + s.id + ".audio");
    }

    private void updateStatus() {
        if (status == null) return;
        SharedPreferences p = getSharedPreferences("mini", MODE_PRIVATE);
        String name = p.getString("current_name", "无");
        String mode = p.getString("current_mode", "未播放");
        int count = 0;
        long total = 0;
        for (Stations.Station s : Stations.ALL) {
            long size = cacheFile(s).length();
            if (size > 4096) count++;
            total += size;
        }
        status.setText("当前：" + name + "（" + mode + "）｜历史缓存 " + count + " 个 / " + fmt(total)
                + (historyMode ? "\n点历史项即可断网播放" : "\n播放直播时自动缓存，完成后到「历史播放」收听"));
    }

    private static String fmt(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + "KB";
        return String.format(Locale.US, "%.1fMB", bytes / (1024.0 * 1024.0));
    }

    private static String time(long ms) {
        if (ms <= 0) return "";
        return new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date(ms));
    }
}
