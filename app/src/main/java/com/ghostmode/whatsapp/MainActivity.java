package com.ghostmode.whatsapp;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(28, 30, 28, 30);
        layout.setBackgroundColor(Color.rgb(15, 25, 22));

        TextView title = new TextView(this);
        title.setText("WHATSAPP GHOST MODE");
        title.setTextSize(25);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 20, 0, 20);

        TextView subtitle = new TextView(this);
        subtitle.setText("Your privacy. Your control.");
        subtitle.setTextSize(17);
        subtitle.setTextColor(Color.rgb(50, 220, 140));
        subtitle.setGravity(Gravity.CENTER);

        TextView status = new TextView(this);
        status.setText(
            "\nVERSION 1.0\n\n" +
            "Welcome to Ghost Mode.\n\n" +
            "Privacy dashboard: Ready\n\n" +
            "Notification management: Coming soon\n\n" +
            "Unknown number approval: Coming soon\n\n" +
            "Call management: Coming soon\n\n" +
            "Mention protection: Coming soon\n\n" +
            "More privacy features are being developed."
        );
        status.setTextSize(16);
        status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER);
        status.setPadding(10, 30, 10, 30);

        layout.addView(title);
        layout.addView(subtitle);
        layout.addView(status);

        setContentView(layout);
    }
}
