package com.commakin.grammarchecker.spellcheck;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Plain Java on purpose: this runs outside the app's process, where Kotlin's library is not available. */
public class FieldActivity extends Activity {
    private EditText message;

    private TextView bubble(String text, int color, int ink, int side) {
        float d = getResources().getDisplayMetrics().density;
        TextView v = new TextView(this);
        v.setText(text); v.setTextSize(16); v.setTextColor(ink);
        v.setPadding((int) (16 * d), (int) (11 * d), (int) (16 * d), (int) (11 * d));
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(20 * d); v.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.gravity = side; p.setMargins((int) (14 * d), (int) (5 * d), (int) (14 * d), (int) (5 * d));
        v.setLayoutParams(p);
        return v;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR); getWindow().setStatusBarColor(Color.WHITE);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setFitsSystemWindows(true); root.setBackgroundColor(Color.WHITE);
        float d = getResources().getDisplayMetrics().density;
        TextView title = new TextView(this); title.setText("Ayesha"); title.setTextSize(22); title.setTextColor(0xFF17203A); title.setPadding((int) (20 * d), (int) (14 * d), 0, (int) (14 * d)); root.addView(title);
        root.addView(bubble("Hi! Are you joining us on Friday?", 0xFFEFF1F6, 0xFF17203A, Gravity.START));
        root.addView(bubble("Let me check and tell you", 0xFF2F6BDB, Color.WHITE, Gravity.END));
        root.addView(bubble("Sure, no rush", 0xFFEFF1F6, 0xFF17203A, Gravity.START));
        root.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        if (getIntent().getBooleanExtra("password", false)) {
            EditText secret = new EditText(this); secret.setContentDescription("secret"); secret.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); root.addView(secret); secret.requestFocus();
        }
        message = new EditText(this); message.setContentDescription("message"); message.setHint("Message"); message.setTextColor(0xFF17203A);
        message.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); root.addView(message);
        if (getIntent().getBooleanExtra("menu", false)) {
            Button b = new Button(this); b.setText("Send to checker"); root.addView(b);
            b.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_PROCESS_TEXT).setClassName("com.commakin.grammarchecker.spellcheck", "com.commakin.grammarchecker.spellcheck.CheckActivity").setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, message.getText().toString()), 1));
        }
        if (getIntent().getBooleanExtra("rich", false)) {
            message.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b, int c) {}
                public void afterTextChanged(android.text.Editable s) {
                    android.text.style.StyleSpan[] bold = s.getSpans(0, s.length(), android.text.style.StyleSpan.class);
                    title.setText("Bold: " + (bold.length == 0 ? "none" : s.subSequence(s.getSpanStart(bold[0]), s.getSpanEnd(bold[0]))));
                }
            });
            message.setText(android.text.Html.fromHtml("Hello <b>bold friend</b>, she dont know about teh report.", 0));
        }
        setContentView(root);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result == RESULT_OK && data != null) message.setText(data.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT));
    }
}
