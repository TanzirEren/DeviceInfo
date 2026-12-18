package android.device.info.app;

import android.app.Activity;
import android.content.Intent;
import android.device.info.app.util.PermissionHelper;
import android.net.Uri;
import android.provider.Settings;

/**
 * Every launch screen extends this. It shows the animated permission gate until the
 * required permissions are granted (Allow / Exit only, like the original Foper gate).
 */
public abstract class BaseActivity extends Activity {

    private PermissionDialog gate;
    private boolean suppressOnce;

    /** Return false to hold the gate back (the splash waits for its animation). */
    protected boolean gateReady() { return true; }

    /** Called when everything required is granted (possibly on every resume). */
    protected void onPermissionsReady() {}

    protected boolean gateEnabled() { return true; }

    @Override
    protected void onResume() {
        super.onResume();
        if (suppressOnce) {
            suppressOnce = false;
            return;
        }
        checkGate();
    }

    protected void checkGate() {
        if (!gateEnabled() || !gateReady() || isFinishing()) return;
        if (PermissionHelper.allGranted(this)) {
            if (gate != null) {
                gate.refresh();
                gate.dismissAnimated(null);
                gate = null;
            }
            onPermissionsReady();
            return;
        }
        showGate();
    }

    private void showGate() {
        if (gate != null && gate.isShowing()) {
            gate.refresh();
            return;
        }
        gate = new PermissionDialog(this, new PermissionDialog.Listener() {
            @Override
            public void onAllow() {
                final PermissionDialog g = gate;
                if (g == null) return;
                g.dismissAnimated(new Runnable() {
                    @Override
                    public void run() {
                        gate = null;
                        String[] missing = PermissionHelper.missing(BaseActivity.this);
                        if (missing.length > 0) {
                            requestPermissions(missing, PermissionHelper.REQUEST_CODE);
                        } else {
                            checkGate();
                        }
                    }
                });
            }

            @Override
            public void onExit() {
                finishAffinity();
            }
        });
        gate.show();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != PermissionHelper.REQUEST_CODE) return;
        if (!PermissionHelper.allGranted(this) && !PermissionHelper.canAskAgain(this)) {
            // Permanently denied: the app settings page is the only way left.
            suppressOnce = true;
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.fromParts("package", getPackageName(), null));
                startActivity(i);
            } catch (Throwable t) {
                suppressOnce = false;
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (gate != null) {
            try {
                gate.dismiss();
            } catch (Throwable ignored) {
            }
            gate = null;
        }
        super.onDestroy();
    }
}
