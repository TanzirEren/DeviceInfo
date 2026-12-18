package android.device.info.app;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.device.info.app.util.UI;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

/** Shared header handling for the tool screens. */
public abstract class ToolBase extends Activity {

    protected final Handler handler = new Handler(Looper.getMainLooper());

    protected void setupHeader(String title, int iconRes) {
        UI.edgeToEdge(this, false);
        UI.statusSpacer(this, findViewById(R.id.hdrStatus));
        ((TextView) findViewById(R.id.hdrTitle)).setText(title);
        ImageView icon = findViewById(R.id.hdrIcon);
        icon.setImageResource(iconRes);
        UI.popIn(icon, 200);
        View back = findViewById(R.id.hdrBack);
        UI.pressScale(back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
