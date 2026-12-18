package android.device.info.app;

import android.device.info.app.util.Prefs;
import android.device.info.app.util.UI;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Editable dummy profile - the same data shown on a white card and on an aurora card. */
public class ProfilePage {

    private static final int[] AVATARS = {R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3, R.drawable.avatar_4};

    private final MainActivity act;
    private final View root;
    private final Prefs prefs;
    private final View light, aurora;

    public ProfilePage(MainActivity a, View root) {
        this.act = a;
        this.root = root;
        this.prefs = new Prefs(a);
        this.light = root.findViewById(R.id.cardLight);
        this.aurora = root.findViewById(R.id.cardAurora);
        UI.statusSpacer(a, root.findViewById(R.id.profileStatus));

        View edit = root.findViewById(R.id.profileEdit);
        UI.pressScale(edit);
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openEditor();
            }
        });
        wire(light, false);
        wire(aurora, true);
        bind();
    }

    private void openEditor() {
        new EditProfileDialog(act, prefs, new EditProfileDialog.OnSaved() {
            @Override
            public void onSaved() {
                bind();
                act.onProfileChanged();
                popStats();
            }
        }).show();
    }

    private void wire(final View card, final boolean dark) {
        final TextView follow = card.findViewById(R.id.pFollow);
        final View bookmark = card.findViewById(R.id.pBookmark);
        View touch = card.findViewById(R.id.pTouch);
        UI.pressScale(follow);
        UI.pressScale(bookmark);
        UI.pressScale(touch);
        follow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setFollowing(!prefs.following());
                UI.haptic(v);
                bind();
                act.buddy().say(prefs.following() ? "You are following " + prefs.handle() + " \uD83C\uDF89" : "Unfollowed. Aww \uD83D\uDE22 (I'm still smiling!)", 3000);
            }
        });
        bookmark.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setBookmarked(!prefs.bookmarked());
                UI.haptic(v);
                bind();
                v.animate().rotationBy(prefs.bookmarked() ? 360f : -360f).setDuration(450).start();
            }
        });
        touch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UI.haptic(v);
                act.buddy().say("Message sent to " + prefs.firstName() + "! \uD83D\uDC8C", 3000);
                act.buddy().hopNow();
            }
        });
        View avatar = card.findViewById(R.id.pAvatar);
        avatar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.animate().rotationBy(360f).scaleX(1.15f).scaleY(1.15f).setDuration(350).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(200).start();
                    }
                }).start();
            }
        });
        View name = card.findViewById(R.id.pName);
        name.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openEditor();
            }
        });
    }

    /** Pushes the saved profile into both cards. */
    public void bind() {
        bindCard(light, false);
        bindCard(aurora, true);
        long mins = prefs.totalSeconds() / 60;
        ((TextView) root.findViewById(R.id.usageText)).setText(prefs.launches() + " visits \u00B7 " + (mins < 1 ? "under a minute" : mins + " min") + " in total");
    }

    private void bindCard(View card, boolean dark) {
        ((ImageView) card.findViewById(R.id.pAvatar)).setImageResource(AVATARS[Math.max(0, Math.min(3, prefs.avatar()))]);
        ((TextView) card.findViewById(R.id.pName)).setText(prefs.name());
        ((TextView) card.findViewById(R.id.pHandle)).setText(prefs.handle());
        ((TextView) card.findViewById(R.id.pRating)).setText(prefs.rating());
        ((TextView) card.findViewById(R.id.pPosts)).setText(prefs.posts());
        ((TextView) card.findViewById(R.id.pFollowers)).setText(prefs.followers());
        TextView follow = card.findViewById(R.id.pFollow);
        boolean f = prefs.following();
        follow.setText(f ? "Following" : "Follow");
        if (dark) {
            follow.setBackgroundResource(f ? R.drawable.bg_pill_white : R.drawable.bg_pill_outline_white);
            follow.setTextColor(f ? 0xFF0F766E : 0xFFFFFFFF);
        } else {
            follow.setBackgroundResource(f ? R.drawable.bg_pill_outline_dark : R.drawable.bg_circle_dark);
            follow.setTextColor(f ? 0xFF1B1530 : 0xFFFFFFFF);
        }
        boolean bm = prefs.bookmarked();
        ImageView icon = card.findViewById(R.id.pBookmarkIcon);
        icon.setImageResource(bm ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border);
        View bookmark = card.findViewById(R.id.pBookmark);
        if (dark) {
            bookmark.setBackgroundResource(bm ? R.drawable.bg_circle_white : R.drawable.bg_circle_outline_white);
            icon.setColorFilter(bm ? 0xFF0F766E : 0xFFFFFFFF);
        } else {
            icon.setColorFilter(0xFF1B1530);
        }
    }

    private void popStats() {
        int[] ids = {R.id.pRating, R.id.pPosts, R.id.pFollowers};
        for (int id : ids) {
            UI.popIn(light.findViewById(id), 0);
            UI.popIn(aurora.findViewById(id), 80);
        }
    }

    public void onShow() {
        bind();
        List<View> v = new ArrayList<>();
        v.add(light);
        v.add(aurora);
        v.add(root.findViewById(R.id.usageCard));
        UI.staggerIn(v, 60, 140);
        UI.popIn(light.findViewById(R.id.pAvatar), 300);
        UI.popIn(aurora.findViewById(R.id.pAvatar), 440);
        UI.countUp((TextView) light.findViewById(R.id.pRating), parse(prefs.rating()), 1, "", 1000);
    }

    private static float parse(String s) {
        try {
            return Float.parseFloat(s);
        } catch (Throwable t) {
            return 0f;
        }
    }
}
