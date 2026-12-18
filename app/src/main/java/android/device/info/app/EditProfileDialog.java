package android.device.info.app;

import android.app.Activity;
import android.app.Dialog;
import android.device.info.app.util.Prefs;
import android.device.info.app.util.UI;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Edit the dummy profile: avatar, name, tag and the three stats. */
public class EditProfileDialog extends Dialog {

    public interface OnSaved {
        void onSaved();
    }

    private static final int[] AVATARS = {R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3, R.drawable.avatar_4};

    private final Activity activity;
    private final Prefs prefs;
    private final OnSaved callback;
    private int selected;
    private final View[] rings = new View[4];

    public EditProfileDialog(Activity a, Prefs p, OnSaved cb) {
        super(a, R.style.GateDialog);
        activity = a;
        prefs = p;
        callback = cb;
        selected = p.avatar();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_edit_profile);
        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        final EditText name = findViewById(R.id.editName);
        final EditText handle = findViewById(R.id.editHandle);
        final EditText rating = findViewById(R.id.editRating);
        final EditText posts = findViewById(R.id.editPosts);
        final EditText followers = findViewById(R.id.editFollowers);
        name.setText(prefs.name());
        handle.setText(prefs.handle());
        rating.setText(prefs.rating());
        posts.setText(prefs.posts());
        followers.setText(prefs.followers());

        LinearLayout row = findViewById(R.id.avatarRow);
        int size = UI.dpi(activity, 60);
        for (int i = 0; i < AVATARS.length; i++) {
            FrameLayout cell = new FrameLayout(activity);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(UI.dpi(activity, 5), 0, UI.dpi(activity, 5), 0);
            cell.setLayoutParams(lp);
            ImageView img = new ImageView(activity);
            img.setImageResource(AVATARS[i]);
            int pad = UI.dpi(activity, 4);
            img.setPadding(pad, pad, pad, pad);
            cell.addView(img, new FrameLayout.LayoutParams(size, size));
            View ring = new View(activity);
            ring.setBackgroundResource(R.drawable.bg_avatar_select);
            ring.setAlpha(i == selected ? 1f : 0f);
            cell.addView(ring, new FrameLayout.LayoutParams(size, size));
            rings[i] = ring;
            final int idx = i;
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(final View v) {
                    UI.haptic(v);
                    select(idx);
                    v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120).withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            v.animate().scaleX(1f).scaleY(1f).setDuration(200).start();
                        }
                    }).start();
                }
            });
            cells[i] = cell;
            row.addView(cell);
        }

        View save = findViewById(R.id.editSave);
        UI.pressScale(save);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = name.getText().toString().trim();
                String h = handle.getText().toString().trim();
                if (n.isEmpty()) {
                    UI.shake(name);
                    return;
                }
                if (h.isEmpty()) {
                    UI.shake(handle);
                    return;
                }
                if (!h.startsWith("@")) h = "@" + h;
                prefs.saveProfile(n, h, orDefault(rating, "4.9"), orDefault(posts, "0"), orDefault(followers, "0"), selected);
                dismiss();
                if (callback != null) callback.onSaved();
            }
        });
        View cancel = findViewById(R.id.editCancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
    }

    private final View[] cells = new View[4];

    private static String orDefault(EditText e, String def) {
        String s = e.getText().toString().trim();
        return s.isEmpty() ? def : s;
    }

    private void select(int idx) {
        selected = idx;
        for (int i = 0; i < rings.length; i++) {
            rings[i].animate().alpha(i == idx ? 1f : 0f).setDuration(200).start();
        }
    }

    @Override
    public void show() {
        super.show();
        View card = findViewById(R.id.editCard);
        card.setScaleX(0.85f);
        card.setScaleY(0.85f);
        card.setAlpha(0f);
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(420).setInterpolator(new OvershootInterpolator(1.2f)).start();
    }
}
