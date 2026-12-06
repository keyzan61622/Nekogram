package com.keyzan.nyxgram.autosend;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.LaunchActivity;

/**
 * Foreground service keeping Nyxgram's MTProto connection awake in the background for keyword Auto-Send.
 */
public class NyxAutoSendService extends Service {

    private static final String CHANNEL_ID = "nyx_autosend_bg";
    private static final int NOTIFICATION_ID = 74071;
    private static final long KEEPALIVE_INTERVAL_MS = 45_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wakeLock;

    private final Runnable keepAliveRunnable = new Runnable() {
        @Override
        public void run() {
            if (!AutoSendStore.isBackgroundActiveAnyAccount()) {
                stopSelf();
                return;
            }
            try {
                for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
                    if (!UserConfig.getInstance(i).isClientActivated()) continue;
                    if (AutoSendStore.getInstance(i).getConfigSnapshot().enabled) {
                        ConnectionsManager.getInstance(i).resumeNetworkMaybe();
                    }
                }
                updateForegroundNotification();
            } catch (Throwable t) {
                FileLog.e(t);
            }
            handler.postDelayed(this, KEEPALIVE_INTERVAL_MS);
        }
    };

    public static void syncServiceState(Context context) {
        if (context == null) {
            context = ApplicationLoader.applicationContext;
        }
        if (context == null) return;
        AutoSendStore.refreshGlobalBackgroundFlag();
        boolean active = AutoSendStore.isBackgroundActiveAnyAccount();
        Intent intent = new Intent(context, NyxAutoSendService.class);
        try {
            if (active) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent);
                } else {
                    context.startService(intent);
                }
            } else {
                context.stopService(intent);
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ApplicationLoader.postInitApplication();
        ensureChannel();
        acquireWakeLock();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!AutoSendStore.isBackgroundActiveAnyAccount()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        handler.removeCallbacks(keepAliveRunnable);
        handler.postDelayed(keepAliveRunnable, KEEPALIVE_INTERVAL_MS);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(keepAliveRunnable);
        releaseWakeLock();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID,
                        "Nyxgram Auto-Send Background",
                        NotificationManager.IMPORTANCE_LOW
                );
                ch.setDescription("Menjaga pemantauan keyword Auto-Send tetap aktif di background");
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification() {
        Intent launchIntent = new Intent(this, LaunchActivity.class);
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(this, 0, launchIntent, flags);

        int groupCount = AutoSendStore.getTotalActiveWhitelistCount();
        String contentText = groupCount > 0
                ? "Memantau " + groupCount + " grup whitelist di background"
                : "Aktif (belum ada grup whitelist dipilih)";

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        return builder
                .setSmallIcon(R.drawable.notification)
                .setContentTitle("Nyxgram Auto-Send aktif")
                .setContentText(contentText)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
    }

    private void updateForegroundNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(NOTIFICATION_ID, buildNotification());
        }
    }

    private void acquireWakeLock() {
        try {
            if (wakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Nyxgram:AutoSendWakeLock");
                    wakeLock.setReferenceCounted(false);
                }
            }
            if (wakeLock != null && !wakeLock.isHeld()) {
                wakeLock.acquire();
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    private void releaseWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }
}
