package com.liquidglass.launcher;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class CrashActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String error = getIntent().getStringExtra("error");
        if (error == null || error.isEmpty()) {
            error = "Unknown error occurred.";
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#FF060E0B"));
        int pad = dp(20);
        root.setPadding(pad, dp(48), pad, dp(28));

        TextView title = new TextView(this);
        title.setText("Liquid Glass Recovery");
        title.setTextColor(Color.parseColor("#FF39F287"));
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Launcher caught an unexpected error so your phone stays safe. You can restart or reset settings below.");
        sub.setTextColor(Color.parseColor("#FFD2E3DB"));
        sub.setTextSize(14);
        sub.setPadding(0, dp(8), 0, dp(16));
        root.addView(sub);

        ScrollView scroll = new ScrollView(this);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(Color.parseColor("#33142820"));
        boxBg.setCornerRadius(dp(16));
        boxBg.setStroke(dp(1), Color.parseColor("#5540E890"));
        scroll.setBackground(boxBg);
        scroll.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView logView = new TextView(this);
        logView.setText(error);
        logView.setTextColor(Color.parseColor("#FFE8FFF2"));
        logView.setTextSize(11);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        scroll.addView(logView);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.bottomMargin = dp(16);
        root.addView(scroll, slp);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);

        final String finalError = error;
        Button copyBtn = makeBtn("Copy Error", "#33FFFFFF");
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("LiquidGlassCrash", finalError));
                Toast.makeText(this, "Error copied", Toast.LENGTH_SHORT).show();
            }
        });

        Button resetBtn = makeBtn("Reset & Open", "#FF14B85A");
        resetBtn.setOnClickListener(v -> {
            Prefs.get(this).resetAll();
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });

        Button retryBtn = makeBtn("Restart", "#FF1B6FE8");
        retryBtn.setOnClickListener(v -> {
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });

        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        blp1.rightMargin = dp(6);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        blp2.leftMargin = dp(6);
        blp2.rightMargin = dp(6);
        LinearLayout.LayoutParams blp3 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        blp3.leftMargin = dp(6);

        btnRow.addView(copyBtn, blp1);
        btnRow.addView(retryBtn, blp2);
        btnRow.addView(resetBtn, blp3);
        root.addView(btnRow);

        setContentView(root);
    }

    private Button makeBtn(String label, String colorHex) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(23));
        bg.setStroke(dp(1), Color.parseColor("#55FFFFFF"));
        b.setBackground(bg);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
