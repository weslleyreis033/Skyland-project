package com.readaptado.skyfire;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import org.mozilla.geckoview.*;

public class MainActivity extends Activity {
    private static final String HOME = "https://www.google.com";
    private static GeckoRuntime runtime;
    private GeckoSession session;
    private EditText address;
    private ProgressBar progress;
    private boolean canBack, loading;
    private LinearLayout chrome;
    private ImageButton reload;
    private String current = HOME;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFFF2F2F7);
        root.setOnApplyWindowInsetsListener((v, i) -> {
            v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(),
                    i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
            return i;
        });
        GeckoView view = new GeckoView(this);
        root.addView(view, -1, -1);

        chrome = new LinearLayout(this);
        chrome.setOrientation(LinearLayout.VERTICAL);

        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(16);
        address.setTextColor(0xFF1C1C1E);
        address.setHintTextColor(0xFF6C6C70);
        address.setHint("Pesquisar ou digitar endereço");
        address.setGravity(Gravity.CENTER);
        address.setSelectAllOnFocus(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setOnEditorActionListener((v, a, e) -> { go(address.getText().toString()); return true; });
        address.setBackground(glass());
        address.setPadding(dp(20), 0, dp(20), 0);
        address.setElevation(dp(6));
        chrome.addView(address, -1, dp(48));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(0xFF007AFF));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, dp(4));
        pp.setMargins(dp(28), dp(2), dp(28), dp(2));
        chrome.addView(progress, pp);

        LinearLayout bar = new LinearLayout(this);
        bar.setBackground(glass());
        bar.setElevation(dp(6));
        button(bar, R.drawable.ic_back, "Voltar", () -> session.goBack());
        button(bar, R.drawable.ic_forward, "Avançar", () -> session.goForward());
        button(bar, R.drawable.ic_home, "Início", () -> session.loadUri(HOME));
        reload = button(bar, R.drawable.ic_reload, "Recarregar ou parar", () -> {
            if (loading) session.stop(); else session.reload();
        });
        button(bar, R.drawable.ic_star, "Favoritos", this::favorites);
        button(bar, R.drawable.ic_share, "Compartilhar", () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, current), null)));
        chrome.addView(bar, -1, dp(60));

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        cp.setMargins(dp(12), 0, dp(12), dp(10));
        root.addView(chrome, cp);
        setContentView(root);

        if (runtime == null) runtime = GeckoRuntime.create(getApplicationContext());
        session = new GeckoSession();
        session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override public void onPageStart(GeckoSession s, String url) {
                current = url;
                loading = true;
                reload.setImageResource(R.drawable.ic_stop);
                showChrome(true);
                address.setText(url);
                progress.setVisibility(View.VISIBLE);
            }
            @Override public void onProgressChange(GeckoSession s, int p) { progress.setProgress(p); }
            @Override public void onPageStop(GeckoSession s, boolean ok) {
                loading = false;
                reload.setImageResource(R.drawable.ic_reload);
                progress.setVisibility(View.INVISIBLE);
            }
        });
        session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override public void onCanGoBack(GeckoSession s, boolean can) { canBack = can; }
        });
        session.setScrollDelegate(new GeckoSession.ScrollDelegate() {
            private int last;
            @Override public void onScrollChanged(GeckoSession s, int x, int y) {
                if (Math.abs(y - last) < dp(8)) return;
                showChrome(y < last || address.hasFocus());
                last = y;
            }
        });
        session.open(runtime);
        view.setSession(session);
        Uri link = getIntent().getData();
        session.loadUri(link != null ? link.toString() : HOME);

        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, () -> {
                if (canBack) session.goBack(); else finish();
            });
        }
    }

    @Override public void onBackPressed() {
        if (canBack) session.goBack(); else super.onBackPressed();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.getData() != null) session.loadUri(i.getData().toString());
    }

    @Override protected void onDestroy() {
        session.close();
        super.onDestroy();
    }

    private void go(String text) {
        String t = text.trim();
        if (t.isEmpty()) return;
        if (!t.contains("://")) {
            t = t.contains(".") && !t.contains(" ") ? "https://" + t
                    : "https://www.google.com/search?q=" + Uri.encode(t);
        }
        session.loadUri(t);
        address.clearFocus();
        getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(address.getWindowToken(), 0);
    }

    private void favorites() {
        SharedPreferences prefs = getPreferences(MODE_PRIVATE);
        Set<String> set = new TreeSet<>(prefs.getStringSet("fav", new HashSet<>()));
        String[] items = set.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Favoritos")
                .setItems(items, (d, i) -> session.loadUri(items[i]))
                .setPositiveButton("Salvar página atual", (d, w) -> {
                    set.add(current);
                    prefs.edit().putStringSet("fav", set).apply();
                })
                .setNegativeButton("Fechar", null).show();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable glass() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xEBFFFFFF, 0xC7EDEFF5});
        g.setCornerRadius(dp(30));
        g.setStroke(dp(1), 0xB3FFFFFF);
        return g;
    }

    private void showChrome(boolean show) {
        chrome.animate().translationY(show ? 0 : chrome.getHeight() + dp(20)).setDuration(220).start();
    }

    private ImageButton button(LinearLayout bar, int icon, String label, Runnable action) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(icon);
        b.setContentDescription(label);
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
        b.setBackgroundResource(ripple.resourceId);
        b.setOnClickListener(v -> action.run());
        bar.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
        return b;
    }
}
