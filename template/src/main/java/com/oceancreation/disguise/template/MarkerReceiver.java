package com.oceancreation.disguise.template;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Marker receiver: lets Disguiser discover installed disguised apps by querying for this action.
 */
public class MarkerReceiver extends BroadcastReceiver {

    public static final String ACTION = "com.oceancreation.disguiser.MARKER";

    @Override
    public void onReceive(Context context, Intent intent) {
        // no-op marker
    }
}
