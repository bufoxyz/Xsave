package id.dbx.download;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int CREAM = Color.rgb(255, 247, 245);
    private static final int INK = Color.rgb(58, 44, 52);
    private static final int TEAL = Color.rgb(232, 93, 138);
    private static final int AMBER = Color.rgb(255, 143, 171);
    private static final int MUTED = Color.rgb(150, 128, 138);
    private static final int LINE = Color.rgb(246, 226, 232);
    private static final int SOFT = Color.rgb(255, 240, 245);
    private static final Pattern STATUS = Pattern.compile(
            "(?:x\\.com|twitter\\.com)/(?:[^/\\s]+/)?status(?:es)?/(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern RES = Pattern.compile("/(\\d+)x(\\d+)/");

    private EditText linkInput;
    private TextView status;
    private ProgressBar progress;
    private LinearLayout results;
    private Button searchButton;
    private String currentId = "";

    static class Variant {
        String url; String label; long bitrate; int width; int height; boolean photo; int seq; String thumb;
        Variant(String url, long bitrate, boolean photo) {
            this.url = url; this.bitrate = bitrate; this.photo = photo;
            Matcher m = RES.matcher(url);
            if (m.find()) { width = Integer.parseInt(m.group(1)); height = Integer.parseInt(m.group(2)); }
            if (photo) label = "Download foto";
            else if (width > 0) label = "Download " + width + "×" + height
                    + (bitrate > 0 ? "  •  " + Math.round(bitrate / 1000.0) + " kbps" : "");
            else label = "Download video"
                    + (bitrate > 0 ? "  •  " + Math.round(bitrate / 1000.0) + " kbps" : "");
        }
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        loadFonts();
        buildUi();
        handleIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable bg(int color, int radius, int strokeColor, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke > 0) d.setStroke(dp(stroke), strokeColor);
        return d;
    }

    private Typeface inter;
    private Typeface interBold;
    private Typeface playfair;

    private void loadFonts() {
        try {
            inter = Typeface.createFromAsset(getAssets(), "fonts/Inter.ttf");
            interBold = Typeface.create(inter, Typeface.BOLD);
            playfair = Typeface.createFromAsset(getAssets(), "fonts/Playfair.ttf");
        } catch (Exception e) {
            inter = Typeface.DEFAULT; interBold = Typeface.DEFAULT_BOLD; playfair = Typeface.SERIF;
        }
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(bold ? interBold : inter);
        return t;
    }

    private Button button(String s, int color, int textColor) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(textColor); b.setTextSize(16);
        b.setTypeface(interBold);
        b.setAllCaps(false);
        b.setBackground(bg(color, 14, color, 0));
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        return b;
    }

    private GradientDrawable gradientBg(int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(255, 143, 171), Color.rgb(232, 93, 138)});
        d.setCornerRadius(dp(radius));
        return d;
    }

    private Button primaryButton(String s) {
        Button b = button(s, TEAL, Color.WHITE);
        b.setBackground(gradientBg(999));
        b.setElevation(dp(4));
        return b;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        GradientDrawable pageBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(255, 241, 245), Color.rgb(255, 247, 245), Color.rgb(250, 244, 255)});
        scroll.setBackground(pageBg);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(36), dp(24), dp(36));
        scroll.addView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(header);
        ImageView icon = new ImageView(this);
        int iconId = getResources().getIdentifier("ic_header", "drawable", getPackageName());
        if (iconId != 0) icon.setImageResource(iconId);
        icon.setElevation(dp(6));
        header.addView(icon, new LinearLayout.LayoutParams(dp(64), dp(64)));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titlesLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titlesLp.leftMargin = dp(16);
        header.addView(titles, titlesLp);
        TextView title = text("Xsavé", 38, INK, true);
        title.setTypeface(Typeface.create(playfair, Typeface.BOLD));
        titles.addView(title);
        titles.addView(text("simpan video & foto dari X ♡", 15, MUTED, false));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(bg(Color.WHITE, 28, LINE, 1));
        card.setElevation(dp(8));
        card.setPadding(dp(22), dp(24), dp(22), dp(24));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(28);
        root.addView(card, cardLp);

        card.addView(text("Link postingan", 17, INK, true));
        linkInput = new EditText(this);
        linkInput.setHint("https://x.com/nama/status/1234567890");
        linkInput.setTextSize(15);
        linkInput.setTypeface(inter);
        linkInput.setTextColor(INK);
        linkInput.setHintTextColor(Color.rgb(190, 165, 175));
        linkInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        linkInput.setSingleLine(false);
        linkInput.setMinLines(2);
        linkInput.setBackground(bg(Color.rgb(255, 248, 250), 18, LINE, 1));
        linkInput.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = dp(12);
        card.addView(linkInput, inputLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(16);
        card.addView(row, rowLp);

        Button paste = button("Tempel", SOFT, TEAL);
        paste.setBackground(bg(SOFT, 999, SOFT, 0));
        row.addView(paste, new LinearLayout.LayoutParams(0, dp(54), 1f));
        paste.setOnClickListener(v -> pasteFromClipboard());

        searchButton = primaryButton("Cari Media");
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(0, dp(54), 1.6f);
        searchLp.leftMargin = dp(12);
        row.addView(searchButton, searchLp);
        searchButton.setOnClickListener(v -> search(linkInput.getText().toString()));

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        progress.getIndeterminateDrawable().setTint(TEAL);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        progLp.gravity = Gravity.CENTER_HORIZONTAL;
        progLp.topMargin = dp(20);
        card.addView(progress, progLp);

        status = text("", 14, MUTED, false);
        status.setPadding(0, dp(16), 0, 0);
        status.setLineSpacing(0, 1.3f);
        card.addView(status);

        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        card.addView(results);

        TextView note = text("Cara cepat: di aplikasi X, ketuk Bagikan pada postingan, lalu pilih Xsavé.\n\nHanya postingan publik yang bisa diambil. Akun privat atau yang dibatasi umur tidak bisa didownload tanpa login. File tersimpan di folder Download/Xsave.", 13, MUTED, false);
        note.setLineSpacing(0, 1.35f);
        note.setPadding(dp(4), dp(24), dp(4), 0);
        root.addView(note);

        setContentView(scroll);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String shared = null;
        if (Intent.ACTION_SEND.equals(intent.getAction())) shared = intent.getStringExtra(Intent.EXTRA_TEXT);
        else if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) shared = intent.getData().toString();
        if (shared != null && !shared.trim().isEmpty()) {
            linkInput.setText(shared.trim());
            search(shared);
        }
    }

    private void pasteFromClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence t = clip.getItemAt(0).coerceToText(this);
                if (t != null) { linkInput.setText(t.toString().trim()); search(t.toString()); return; }
            }
        }
        Toast.makeText(this, "Clipboard kosong", Toast.LENGTH_SHORT).show();
    }

    private void setLoading(boolean loading, String message) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        searchButton.setEnabled(!loading);
        status.setText(message);
    }

    private void search(String raw) {
        String id = extractId(raw);
        results.removeAllViews();
        if (id == null) {
            setLoading(false, "Link-nya belum terbaca. Pastikan link postingan X/Twitter, contohnya https://x.com/nama/status/1234567890");
            return;
        }
        currentId = id;
        setLoading(true, "Mencari media…");
        new Thread(() -> {
            List<Variant> variants = new ArrayList<>();
            String error = null;
            try { variants = fetchFx(id); } catch (Exception e) { error = e.getMessage(); }
            if (variants.isEmpty()) {
                try { variants = fetchVx(id); } catch (Exception e) { error = e.getMessage(); }
            }
            if (variants.isEmpty()) {
                try { variants = fetchSyndication(id); } catch (Exception e) { error = e.getMessage(); }
            }
            List<Variant> found = dedupe(variants);
            String err = error;
            runOnUiThread(() -> showResults(found, err));
        }).start();
    }

    private String extractId(String raw) {
        if (raw == null) return null;
        Matcher m = STATUS.matcher(raw.trim());
        if (m.find()) return m.group(1);
        String digits = raw.trim();
        if (digits.matches("\\d{5,25}")) return digits;
        return null;
    }

    private String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126 Mobile Safari/537.36");
        c.setRequestProperty("Accept", "application/json");
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line; while ((line = r.readLine()) != null) sb.append(line);
        }
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return sb.toString();
    }

    private List<Variant> fetchFx(String id) throws Exception {
        JSONObject root = new JSONObject(httpGet("https://api.fxtwitter.com/status/" + id));
        List<Variant> out = new ArrayList<>();
        JSONObject tweet = root.optJSONObject("tweet");
        if (tweet == null) return out;
        JSONObject media = tweet.optJSONObject("media");
        if (media == null) return out;
        JSONArray videos = media.optJSONArray("videos");
        if (videos != null) for (int i = 0; i < videos.length(); i++) {
            JSONObject v = videos.optJSONObject(i);
            if (v == null) continue;
            String thumb = v.optString("thumbnail_url", "");
            JSONArray variants = v.optJSONArray("variants");
            boolean added = false;
            if (variants != null) for (int j = 0; j < variants.length(); j++) {
                JSONObject va = variants.optJSONObject(j);
                if (va == null) continue;
                String url = va.optString("url", "");
                if (url.contains(".mp4")) { Variant nv = new Variant(url, va.optLong("bitrate", 0), false); nv.thumb = thumb; out.add(nv); added = true; }
            }
            if (!added && v.optString("url", "").contains(".mp4")) {
                Variant nv = new Variant(v.optString("url"), 0, false); nv.thumb = thumb; out.add(nv);
            }
        }
        JSONArray photos = media.optJSONArray("photos");
        if (photos != null) for (int i = 0; i < photos.length(); i++) {
            JSONObject p = photos.optJSONObject(i);
            if (p != null && !p.optString("url", "").isEmpty()) {
                Variant nv = new Variant(p.optString("url"), 0, true);
                nv.thumb = p.optString("url");
                nv.width = p.optInt("width", 0); nv.height = p.optInt("height", 0);
                out.add(nv);
            }
        }
        return out;
    }

    private List<Variant> fetchVx(String id) throws Exception {
        JSONObject root = new JSONObject(httpGet("https://api.vxtwitter.com/Twitter/status/" + id));
        List<Variant> out = new ArrayList<>();
        JSONArray media = root.optJSONArray("media_extended");
        if (media != null) for (int i = 0; i < media.length(); i++) {
            JSONObject m = media.optJSONObject(i);
            if (m == null) continue;
            String type = m.optString("type", "");
            String url = m.optString("url", "");
            if (url.isEmpty()) continue;
            Variant nv = null;
            if ("video".equals(type) || "gif".equals(type)) nv = new Variant(url, 0, false);
            else if ("image".equals(type)) nv = new Variant(url, 0, true);
            if (nv != null) { nv.thumb = m.optString("thumbnail_url", url); out.add(nv); }
        }
        return out;
    }

    private String syndicationToken(String id) {
        double n = (Double.parseDouble(id) / 1e15) * Math.PI;
        String s = Long.toString(Double.doubleToRawLongBits(n), 36);
        // JS: ((id/1e15)*Math.PI).toString(36).replace(/(0+|\.)/g,'')
        String js = jsBase36(n);
        return js.replaceAll("(0+|\\.)", "");
    }

    private String jsBase36(double n) {
        String digits = "0123456789abcdefghijklmnopqrstuvwxyz";
        long ip = (long) n;
        double frac = n - ip;
        StringBuilder sb = new StringBuilder();
        if (ip == 0) sb.append('0');
        while (ip > 0) { sb.insert(0, digits.charAt((int) (ip % 36))); ip /= 36; }
        sb.append('.');
        for (int i = 0; i < 20; i++) {
            frac *= 36;
            int d = (int) frac;
            sb.append(digits.charAt(d));
            frac -= d;
        }
        return sb.toString();
    }

    private List<Variant> fetchSyndication(String id) throws Exception {
        String url = "https://cdn.syndication.twimg.com/tweet-result?id=" + id
                + "&lang=en&token=" + syndicationToken(id);
        JSONObject root = new JSONObject(httpGet(url));
        List<Variant> out = new ArrayList<>();
        JSONArray media = root.optJSONArray("mediaDetails");
        if (media != null) for (int i = 0; i < media.length(); i++) {
            JSONObject m = media.optJSONObject(i);
            if (m == null) continue;
            JSONObject info = m.optJSONObject("video_info");
            if (info != null) {
                JSONArray variants = info.optJSONArray("variants");
                if (variants != null) for (int j = 0; j < variants.length(); j++) {
                    JSONObject va = variants.optJSONObject(j);
                    if (va != null && va.optString("url", "").contains(".mp4")) {
                        Variant nv = new Variant(va.optString("url"), va.optLong("bitrate", 0), false);
                        nv.thumb = m.optString("media_url_https", ""); out.add(nv);
                    }
                }
            } else if (!m.optString("media_url_https", "").isEmpty()) {
                out.add(new Variant(m.optString("media_url_https"), 0, true));
            }
        }
        return out;
    }

    private List<Variant> dedupe(List<Variant> in) {
        Map<String, Variant> map = new LinkedHashMap<>();
        for (Variant v : in) if (!map.containsKey(v.url)) map.put(v.url, v);
        List<Variant> out = new ArrayList<>(map.values());
        int photoSeq = 0;
        for (Variant v : out) if (v.photo) {
            v.seq = ++photoSeq;
            v.label = "Download foto " + v.seq + (v.width > 0 ? "  •  " + v.width + "×" + v.height : "");
        }
        Collections.sort(out, (a, b) -> {
            if (a.photo != b.photo) return a.photo ? 1 : -1;
            int byPixels = Long.compare((long) b.width * b.height, (long) a.width * a.height);
            if (byPixels != 0) return byPixels;
            return Long.compare(b.bitrate, a.bitrate);
        });
        return out;
    }

    private void showResults(List<Variant> variants, String error) {
        results.removeAllViews();
        if (variants.isEmpty()) {
            setLoading(false, "Media tidak ketemu. Mungkin postingannya privat, dibatasi umur, sudah dihapus, atau memang tidak ada video/fotonya."
                    + (error != null ? " (" + error + ")" : ""));
            return;
        }
        long videos = 0;
        for (Variant v : variants) if (!v.photo) videos++;
        setLoading(false, videos > 0
                ? "Ketemu ♡ Pilih kualitasnya, paling atas yang paling jernih:"
                : "Tidak ada video, tapi fotonya bisa disimpan ♡");
        int index = 0;
        boolean videoPreviewShown = false;
        for (Variant v : variants) {
            index++;
            boolean best = index == 1 && !v.photo;
            if (v.thumb != null && !v.thumb.isEmpty() && (v.photo || !videoPreviewShown)) {
                if (!v.photo) videoPreviewShown = true;
                ImageView preview = new ImageView(this);
                preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                preview.setAdjustViewBounds(true);
                preview.setMaxHeight(dp(420));
                preview.setBackground(bg(SOFT, 22, LINE, 1));
                preview.setClipToOutline(true);
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.topMargin = dp(18);
                results.addView(preview, plp);
                loadPreview(preview, v.thumb);
            }
            Button b = best || v.photo
                    ? primaryButton((best ? "★ " : "") + v.label)
                    : button(v.label, SOFT, INK);
            if (!best && !v.photo) b.setBackground(bg(SOFT, 999, LINE, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
            lp.topMargin = dp(12);
            results.addView(b, lp);
            Variant chosen = v;
            b.setOnClickListener(view -> download(chosen));
            fetchSize(b, v);
        }
    }

    private void fetchSize(Button button, Variant v) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(v.url).openConnection();
                c.setRequestMethod("HEAD");
                c.setConnectTimeout(12000); c.setReadTimeout(12000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)");
                long len = c.getContentLengthLong();
                c.disconnect();
                if (len > 0) {
                    String size = len >= 1024 * 1024
                            ? String.format(java.util.Locale.US, "%.1f MB", len / 1048576.0)
                            : Math.max(1, len / 1024) + " KB";
                    runOnUiThread(() -> button.setText(button.getText() + "  •  " + size));
                }
            } catch (Exception ignored) { }
        }).start();
    }

    private void loadPreview(ImageView view, String url) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(20000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)");
                try (InputStream in = c.getInputStream()) {
                    Bitmap bmp = BitmapFactory.decodeStream(in);
                    if (bmp != null) runOnUiThread(() -> view.setImageBitmap(bmp));
                }
            } catch (Exception ignored) { }
        }).start();
    }

    private void download(Variant v) {
        String ext = v.photo ? ".jpg" : ".mp4";
        String res = v.photo ? "-foto" + v.seq : (v.width > 0 ? "-" + v.width + "x" + v.height : "");
        String name = "xsave-" + currentId + res + ext;
        setLoading(true, "Download jalan: " + name);
        new Thread(() -> {
            try {
                long bytes = saveFile(v.url, name, v.photo ? "image/jpeg" : "video/mp4");
                runOnUiThread(() -> {
                    setLoading(false, "Selesai: " + name + " (" + Math.max(1, bytes / 1024) + " KB)\nTersimpan di folder Download/Xsave.");
                    Toast.makeText(this, "Download selesai", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> setLoading(false,
                        "Download gagal: " + e.getMessage() + "\nCoba lagi, atau pilih kualitas yang lebih kecil."));
            }
        }).start();
    }

    private long saveFile(String url, String name, String mime) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126 Mobile Safari/537.36");
        c.setRequestProperty("Referer", "https://x.com/");
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code + " dari server video");
        long total = c.getContentLengthLong();
        Uri uri = null;
        OutputStream out;
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, name);
            values.put(MediaStore.Downloads.MIME_TYPE, mime);
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Xsave");
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("tidak bisa membuat file di folder Download");
            out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new Exception("tidak bisa membuka file tujuan");
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "Xsave");
            if (!dir.exists()) dir.mkdirs();
            out = new FileOutputStream(new File(dir, name));
        }
        long done = 0; int lastPct = -1;
        try (InputStream in = c.getInputStream(); OutputStream o = out) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                o.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    int pct = (int) (done * 100 / total);
                    if (pct != lastPct) {
                        lastPct = pct;
                        long d = done;
                        runOnUiThread(() -> status.setText("Download jalan: " + name + "  " + pct + "%"));
                    }
                }
            }
        }
        if (done == 0) throw new Exception("file kosong dari server");
        if (uri != null && Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(uri, values, null, null);
        }
        return done;
    }
}
