package com.vespera.tvlauncher;

import android.app.Activity;
import android.os.Bundle;

/**
 * Invisible trampoline opened once at boot by VesperaHomeService so the stock home screen
 * behind it emits a window-state-changed event when this activity immediately closes.
 */
public class ProbeActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        finish();
        overridePendingTransition(0, 0);
    }
}
