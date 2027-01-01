package com.oceancreation.disguiser.priv;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client-side registry that matches PackageInstaller status broadcasts
 * (delivered to {@link SessionResultReceiver}) with the waiting caller.
 */
public final class SessionResult {

    public static final String ACTION = "com.oceancreation.disguiser.priv.SESSION_RESULT";
    public static final String EXTRA_TOKEN = "com.oceancreation.disguiser.priv.TOKEN";

    private static final AtomicInteger REQ_COUNTER = new AtomicInteger(41000);
    private static final ConcurrentHashMap<String, Slot> SLOTS = new ConcurrentHashMap<>();

    private SessionResult() {
    }

    private static final class Slot {
        final CountDownLatch latch = new CountDownLatch(1);
        volatile int status = Integer.MIN_VALUE;
        volatile String message = "";
        volatile boolean pendingUserAction;
    }

    public static final class Result {
        public final int status;
        public final String message;
        public final boolean timedOut;
        public final boolean pendingUserAction;

        Result(int status, String message, boolean timedOut, boolean pendingUserAction) {
            this.status = status;
            this.message = message == null ? "" : message;
            this.timedOut = timedOut;
            this.pendingUserAction = pendingUserAction;
        }

        public boolean success() {
            return !timedOut && status == PackageInstaller.STATUS_SUCCESS;
        }
    }

    public static String newToken() {
        return UUID.randomUUID().toString();
    }

    public static void register(String token) {
        SLOTS.put(token, new Slot());
    }

    public static void unregister(String token) {
        SLOTS.remove(token);
    }

    /** PendingIntent created in our own process, handed to the Dhizuku service via binder. */
    public static PendingIntent createPendingIntent(Context app, String token) {
        Intent i = new Intent(ACTION);
        i.setComponent(new ComponentName(app, SessionResultReceiver.class));
        i.putExtra(EXTRA_TOKEN, token);
        int flags = PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 34) flags |= PendingIntent.FLAG_ALLOW_UNSAFE_IMPLICIT_INTENT;
        int req = REQ_COUNTER.incrementAndGet();
        return PendingIntent.getBroadcast(app, req, i, flags);
    }

    /** Called from {@link SessionResultReceiver}. */
    public static void onBroadcast(Context ctx, Intent intent) {
        if (intent == null) return;
        String token = intent.getStringExtra(EXTRA_TOKEN);
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Integer.MIN_VALUE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // The system wants the user to confirm; show its dialog and keep waiting.
            Slot s = token == null ? null : SLOTS.get(token);
            if (s != null) s.pendingUserAction = true;
            try {
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(confirm);
                }
            } catch (Throwable ignored) {
            }
            return;
        }
        Slot s = token == null ? null : SLOTS.get(token);
        if (s == null) return;
        s.status = status;
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        s.message = msg == null ? "" : msg;
        s.latch.countDown();
    }

    /**
     * Waits for the final status. If the system asked for user confirmation meanwhile,
     * waits up to {@code confirmMs} more for the confirmation result.
     */
    public static Result await(String token, long firstMs, long confirmMs) {
        Slot s = SLOTS.get(token);
        if (s == null) return new Result(Integer.MIN_VALUE, "no slot", true, false);
        boolean done;
        try {
            done = s.latch.await(firstMs, TimeUnit.MILLISECONDS);
            if (!done && s.pendingUserAction) {
                done = s.latch.await(confirmMs, TimeUnit.MILLISECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            done = false;
        }
        return new Result(s.status, s.message, !done, s.pendingUserAction);
    }
}
