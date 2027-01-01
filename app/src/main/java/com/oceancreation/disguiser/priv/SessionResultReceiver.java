package com.oceancreation.disguiser.priv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Manifest receiver that receives PackageInstaller session status broadcasts (our own PendingIntent). */
public class SessionResultReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        SessionResult.onBroadcast(context, intent);
    }
}
