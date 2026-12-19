package org.airbridge.tws;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothSocket;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelUuid;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Foreground Service managing the continuous Bluetooth RFCOMM / SPP session
 * with Realme Buds Air 8. Decoupled from the Activity lifecycle to allow persistent
 * background telemetry, quick settings control, and automatic OS reconnects.
 */
public class BudsService extends Service implements RealmeProtocol.Listener {

    private static final String TAG = "AirBridgeService";
    private static final String CHANNEL_ID = "airbridge_status_channel";
    private static final int NOTIF_ID = 1001;

    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb");
    private static final UUID REALME_UUID = UUID.fromString("df21fe2c-2515-4fdb-8886-f12c4d67927c");
    private static final ParcelUuid FAST_PAIR_SERVICE_UUID = ParcelUuid.fromString("0000FE2C-0000-1000-8000-00805F9B34FB");

    private BluetoothLeScanner mBleScanner;
    private boolean mIsScanning = false;

    private final IBinder mBinder = new LocalBinder();
    private final CopyOnWriteArrayList<BudsState.Listener> mListeners = new CopyOnWriteArrayList<>();
    private final BudsState mState = new BudsState();
    private final BudsFramer mFramer = new BudsFramer();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    private BluetoothSocket mSocket;
    private InputStream mInStream;
    private OutputStream mOutStream;
    private volatile boolean mRunning = false;
    private volatile boolean mIsConnecting = false;
    private Thread mWorkerThread;
    private BluetoothDevice mTargetDevice;

    public class LocalBinder extends Binder {
        public BudsService getService() {
            return BudsService.this;
        }
    }

    private boolean mIsForeground = false;
    private long mLastNotifUpdate = 0;
    private final Runnable mThrottledNotifRunnable = this::performUpdateNotification;
    private boolean mShowNotification = true;
    private volatile boolean mAncRestorePending = false;
    private int mLastLoggedBatL = -2;
    private int mLastLoggedBatR = -2;
    private int mLastLoggedBatC = -2;
    private boolean mLogPendingConnectBat = false;
    private static final int MAX_BATTERY_HISTORY = 50;
    private static final String PREF_BATTERY_HISTORY = "battery_history_log";
    private int mSavedAncBeforeSingleWear = -1;
    private int mLastSteadyAnc = -1;
    private int mPrevNonOffAnc = -1;
    private long mLastAutoOffPushMs = 0L;
    private int mPendingCaselessAnc = -1;
    private static final long CASELESS_OFF_DELAY_MS = 3000L;
    private boolean mCaselessEnterPending = false;
    private final Runnable mCaselessEnterRunnable = () -> {
        mCaselessEnterPending = false;
        enterCaselessStandby();
    };

    private final Set<String> mManualOnlyMacs = new HashSet<>();
    private String mManualConnectBypassMac = null;
    private final Runnable mClearManualBypassRunnable = () -> mManualConnectBypassMac = null;

    public boolean isDeviceAutoConnectAllowed(String mac) {
        if (mac == null) return true;
        return !mManualOnlyMacs.contains(mac.toUpperCase());
    }

    public void setDeviceAutoConnectAllowed(String mac, boolean allowed) {
        if (mac == null) return;
        String upper = mac.toUpperCase();
        if (allowed) {
            mManualOnlyMacs.remove(upper);
        } else {
            mManualOnlyMacs.add(upper);
        }
        getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
            .edit()
            .putStringSet("manual_only_devices", new HashSet<>(mManualOnlyMacs))
            .apply();
        notifyStateChanged();
    }

    public boolean isShowNotification() {
        return mShowNotification;
    }

    public void setShowNotification(boolean show) {
        mShowNotification = show;
        getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("pref_show_notification", show)
            .apply();
        updateNotification();
    }

    public boolean hasBondedBuds() {
        BluetoothManager bm = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
        if (adapter == null) return false;
        try {
            Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            if (bonded != null) {
                for (BluetoothDevice dev : bonded) {
                    String name = dev.getName();
                    if (name != null) {
                        String lower = name.toLowerCase();
                        if (lower.contains("air8") || lower.contains("air 8") || lower.contains("rma2503") || lower.contains("realme")) {
                            return true;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mShowNotification = getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
            .getBoolean("pref_show_notification", true);
        String lastFw = getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
            .getString("last_known_firmware", "1.1.0.104");
        mState.firmwareVersion = lastFw;
        String lastMac = getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
            .getString("last_known_mac", "60:55:56:F9:98:FD");
        mState.deviceAddress = lastMac;

        SharedPreferences gPrefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        int gLs = gPrefs.getInt("gesture_ls", 1);
        int gLd = gPrefs.getInt("gesture_ld", 1);
        int gLt = gPrefs.getInt("gesture_lt", 6);
        int gLh = gPrefs.getInt("gesture_lh", 8);
        int gRs = gPrefs.getInt("gesture_rs", 1);
        int gRd = gPrefs.getInt("gesture_rd", 1);
        int gRt = gPrefs.getInt("gesture_rt", 6);
        int gRh = gPrefs.getInt("gesture_rh", 8);
        mState.gestureLeftSingle = (gLs != 0) ? gLs : 1;
        mState.gestureLeftDouble = (gLd != 0) ? gLd : 1;
        mState.gestureLeftTriple = (gLt != 0) ? gLt : 6;
        mState.gestureLeftHold = (gLh != 0) ? gLh : 8;
        mState.gestureRightSingle = (gRs != 0) ? gRs : 1;
        mState.gestureRightDouble = (gRd != 0) ? gRd : 1;
        mState.gestureRightTriple = (gRt != 0) ? gRt : 6;
        mState.gestureRightHold = (gRh != 0) ? gRh : 8;
        mState.smartWearAutoTrans = gPrefs.getBoolean("smart_wear_trans", false);
        mState.caselessOffMode = gPrefs.getBoolean("caseless_off_mode", false);
        mState.inCaselessStandby = gPrefs.getBoolean("in_caseless_standby", false);
        int savedAncMode = gPrefs.getInt("saved_anc_mode", -1);
        int savedAncLevel = gPrefs.getInt("saved_anc_level", -1);
        int savedAncCycle = gPrefs.getInt("saved_anc_cycle", -1);
        if (savedAncMode > 0) {
            mState.ancMode = savedAncMode;
            mLastSteadyAnc = savedAncMode;
            if (savedAncMode > 1) {
                mPrevNonOffAnc = savedAncMode;
            }
        }
        if (savedAncLevel > 0) {
            mState.ancLevel = savedAncLevel;
        }
        if (savedAncCycle >= 0) {
            mState.ancHoldCycleMask = savedAncCycle;
        }
        if (gPrefs.contains("saved_wind_noise")) {
            mState.windNoiseReduction = gPrefs.getBoolean("saved_wind_noise", true);
        }
        if (gPrefs.contains("saved_vocal_enhance")) {
            mState.vocalEnhancement = gPrefs.getBoolean("saved_vocal_enhance", true);
        }
        Set<String> manualOnly = gPrefs.getStringSet("manual_only_devices", null);
        if (manualOnly != null) {
            mManualOnlyMacs.addAll(manualOnly);
        }

        createNotificationChannel();

        // Register system Bluetooth connect / disconnect / A2DP receiver
        IntentFilter filter = new IntentFilter();
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED);
        registerReceiver(mBtReceiver, filter);

        // Initiate connection to earbuds
        connectToEarbuds();

        // Start background BLE scanner for case battery detection
        startBleFastPairScanner();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (mShowNotification && mState.connState == BudsState.ConnState.CONNECTED && !mIsForeground) {
            performUpdateNotification();
        }
        if (intent != null) {
            String action = intent.getAction();
            if ("ACTION_RECONNECT".equals(action)) {
                reconnect();
            } else if ("ACTION_SET_ANC".equals(action)) {
                int mode = intent.getIntExtra("EXTRA_ANC_MODE", -1);
                if (mode != -1) {
                    setAncMode(mode);
                }
            }
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    public BudsState getState() {
        return mState;
    }

    public void addListener(BudsState.Listener listener) {
        if (listener != null && !mListeners.contains(listener)) {
            mListeners.add(listener);
            listener.onStateChanged(mState);
        }
    }

    public void removeListener(BudsState.Listener listener) {
        if (listener != null) {
            mListeners.remove(listener);
        }
    }

    private void notifyStateChanged() {
        mMainHandler.post(() -> {
            updateNotification();
            for (BudsState.Listener l : mListeners) {
                l.onStateChanged(mState);
            }
        });
    }

    private void logPacket(String dir, String hex) {
        Log.d(TAG, "[" + dir + "] " + hex);
        mMainHandler.post(() -> {
            for (BudsState.Listener l : mListeners) {
                l.onRawPacket(dir, hex);
            }
        });
    }

    // ------------------------------------------------------------------------
    // Connection Lifecycle
    // ------------------------------------------------------------------------

    public synchronized void reconnect() {
        disconnectInternal();
        connectToEarbuds();
    }

    public synchronized void connectToEarbuds() {
        if (mRunning || mIsConnecting) {
            return;
        }
        mIsConnecting = true;
        mState.connState = BudsState.ConnState.CONNECTING;
        mState.statusText = "Connecting...";
        notifyStateChanged();

        mWorkerThread = new Thread(() -> {
            try {
                BluetoothManager bm = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
                BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
                if (adapter == null || !adapter.isEnabled()) {
                    onConnectFailed("Bluetooth Disabled");
                    return;
                }

                Set<BluetoothDevice> bonded = adapter.getBondedDevices();
                BluetoothDevice target = null;
                if (bonded != null) {
                    for (BluetoothDevice dev : bonded) {
                        String name = dev.getName();
                        if (name != null && name.toLowerCase().contains("air8")) {
                            target = dev;
                            break;
                        }
                    }
                    if (target == null) {
                        for (BluetoothDevice dev : bonded) {
                            String name = dev.getName();
                            if (name != null && name.toLowerCase().contains("realme")) {
                                target = dev;
                                break;
                            }
                        }
                    }
                }

                if (target == null) {
                    onConnectFailed("No Buds Found");
                    return;
                }

                mTargetDevice = target;
                mState.deviceName = target.getName() != null ? target.getName() : "Realme Buds Air 8";
                mState.deviceAddress = target.getAddress();

                // Connect to system profile if not already connected
                try {
                    Method isConnMethod = target.getClass().getMethod("isConnected");
                    boolean alreadyConn = (boolean) isConnMethod.invoke(target);
                    if (!alreadyConn) {
                        Method m = target.getClass().getMethod("connect");
                        m.invoke(target);
                        logPacket("SYS", "Triggered Android OS connect to " + target.getName());
                        Thread.sleep(600);
                    }
                } catch (Exception ignored) {}

                BluetoothSocket socket = null;
                for (int attempt = 1; attempt <= 2 && socket == null; attempt++) {
                    if (attempt > 1) {
                        logPacket("SYS", "Retrying RFCOMM socket in 800ms (attempt 2)...");
                        try { Thread.sleep(800); } catch (Exception ignored) {}
                    }

                    // Attempt 1: Standard SPP UUID
                    try {
                        logPacket("SYS", "Connecting via SPP UUID: " + SPP_UUID);
                        socket = target.createRfcommSocketToServiceRecord(SPP_UUID);
                        socket.connect();
                        logPacket("SYS", "Connected via SPP UUID!");
                        break;
                    } catch (Exception e1) {
                        logPacket("SYS", "SPP UUID failed: " + e1.getMessage());
                    }

                    // Attempt 2: Realme specific UUID
                    try {
                        logPacket("SYS", "Connecting via Realme UUID: " + REALME_UUID);
                        socket = target.createRfcommSocketToServiceRecord(REALME_UUID);
                        socket.connect();
                        logPacket("SYS", "Connected via Realme UUID!");
                        break;
                    } catch (Exception e2) {
                        logPacket("SYS", "Realme UUID failed: " + e2.getMessage());
                    }

                    // Attempt 3: Reflection on channel 17
                    try {
                        logPacket("SYS", "Connecting via reflection on channel 17...");
                        Method m = target.getClass().getMethod("createRfcommSocket", new Class[]{int.class});
                        socket = (BluetoothSocket) m.invoke(target, 17);
                        socket.connect();
                        logPacket("SYS", "Connected on channel 17!");
                        break;
                    } catch (Exception e3) {
                        logPacket("SYS", "Channel 17 failed: " + e3.getMessage());
                    }
                }

                if (socket == null) {
                    onConnectFailed("Conn Failed");
                    return;
                }

                mSocket = socket;
                mInStream = socket.getInputStream();
                mOutStream = socket.getOutputStream();
                mRunning = true;
                mFramer.reset();

                mState.connState = BudsState.ConnState.CONNECTED;
                mState.statusText = "● Connected";
                mAncRestorePending = true;
                mLogPendingConnectBat = true;
                mLastLoggedBatL = -2;
                mLastLoggedBatR = -2;
                mLastLoggedBatC = -2;
                stopBleFastPairScanner();
                notifyStateChanged();

                // Start dedicated packet reading thread
                new Thread(this::readerLoop).start();

                // Send hardware-verified initialization query chain
                sendInitialQueries();

            } catch (Exception e) {
                Log.e(TAG, "Connection error", e);
                onConnectFailed("Error: " + e.getMessage());
            } finally {
                mIsConnecting = false;
            }
        });
        mWorkerThread.start();
    }

    private void onConnectFailed(String reason) {
        mRunning = false;
        mState.connState = BudsState.ConnState.DISCONNECTED;
        mState.statusText = reason;
        notifyStateChanged();
        disconnectInternal();
    }

    private synchronized void disconnectInternal() {
        mMainHandler.removeCallbacks(mDeviceQueryRunnable);
        mRunning = false;
        mIsConnecting = false;
        try {
            if (mInStream != null) mInStream.close();
            if (mOutStream != null) mOutStream.close();
            if (mSocket != null) mSocket.close();
        } catch (Exception ignored) {}
        mSocket = null;
        mInStream = null;
        mOutStream = null;
    }

    private void onDisconnected() {
        recordBatteryEvent("DISC", mState.batteryLeft, mState.batteryRight, mState.batteryCase, true);
        mAncRestorePending = false;
        mLogPendingConnectBat = false;
        cancelPendingCaselessEnter();
        stopDeviceQueryLoop();
        disconnectInternal();
        mState.connState = BudsState.ConnState.DISCONNECTED;
        mState.statusText = "○ Disconnected";
        mState.wearLeft = -1;
        mState.wearRight = -1;
        mState.wearCase = -1;
        mState.chargingLeft = false;
        mState.chargingRight = false;
        mState.chargingCase = false;
        mSavedAncBeforeSingleWear = -1;
        mLastAutoOffPushMs = 0L;
        mPendingCaselessAnc = -1;
        if (mIsForeground) {
            try {
                stopForeground(STOP_FOREGROUND_REMOVE);
            } catch (Exception ignored) {}
            mIsForeground = false;
        }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIF_ID);
        }
        startBleFastPairScanner();
        notifyStateChanged();
    }

    private void readerLoop() {
        byte[] buffer = new byte[1024];

        while (mRunning && mInStream != null) {
            try {
                int read = mInStream.read(buffer);
                if (read <= 0) break;

                List<byte[]> frames = mFramer.append(buffer, read);
                for (byte[] frame : frames) {
                    RealmeProtocol.parseStream(frame, frame.length, this);
                }
            } catch (Exception e) {
                if (mRunning) {
                    logPacket("ERR", "Read error: " + e.getMessage());
                    onDisconnected();
                }
                break;
            }
        }
    }

    // ------------------------------------------------------------------------
    // Verified Initialization Queries
    // ------------------------------------------------------------------------

    private void sendInitialQueries() {
        try {
            Thread.sleep(100);
            sendCmd(RealmeProtocol.OP_HANDSHAKE, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_BATTERY, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_ANC_STATE, 0x01, new byte[]{0x01, 0x01});
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_ANC_STATE, 0x01, new byte[]{0x01, 0x02});
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_EQ_STATE, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_FEATURES_STATE, 0x01, new byte[]{
                16, 7, 6, 4, 5, 11, 8, 17, 19, 24, 9, 26, 12, 29, 27, 54, 38
            });
            Thread.sleep(80);
            queryConnectedDevices();
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_WEAR, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_CODEC, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_PERSONAL_ANC_STORED, 0x01, new byte[0]);
            Thread.sleep(80);
            // Register notifications: Battery, Wear, ANC, Fit, Game Mode (0x05), Multi-Connect (0x06), Spatial (0x08), Personal ANC (0x0B), Dual Conn (0x0D), Spatial State (0x0F), Codec (0x10), Action (0xF1), Routing (0xF2), Extra (0xF3)
            sendCmd(RealmeProtocol.OP_REGISTER_NOTIFY, 0x02, new byte[]{
                14, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x08, 0x0B, 0x0D, 0x0F, 0x10, (byte) 0xF1, (byte) 0xF2, (byte) 0xF3
            });
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_FIRMWARE, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_ANC_STATE, 0x01, new byte[]{0x02, 0x01});
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_KEY_FUNCTION_QUERY, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_PROMPT_VOL_QUERY, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_HIGH_VOLUME_QUERY, 0x01, new byte[0]);
            Thread.sleep(80);
            sendCmd(RealmeProtocol.OP_AUTO_POWER_OFF_QUERY, 0x01, new byte[0]);
            Thread.sleep(160);
            restoreSavedAncSettings();
            mMainHandler.postDelayed(this::queryConnectedDevices, 1500);
        } catch (Exception e) {
            mAncRestorePending = false;
            Log.e(TAG, "Error sending queries", e);
        }
    }

    private void restoreSavedAncSettings() {
        mAncRestorePending = false;
        if (!mRunning) return;
        SharedPreferences prefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        int savedMode = prefs.getInt("saved_anc_mode", -1);
        int savedLevel = prefs.getInt("saved_anc_level", -1);
        int savedCycle = prefs.getInt("saved_anc_cycle", -1);
        boolean hasWind = prefs.contains("saved_wind_noise");
        boolean hasVocal = prefs.contains("saved_vocal_enhance");

        Log.d(TAG, "Restoring saved ANC prefs: mode=" + savedMode + " level=" + savedLevel
                + " cycle=" + savedCycle + " hasWind=" + hasWind + " hasVocal=" + hasVocal
                + " caselessStandby=" + mState.inCaselessStandby);

        try {
            if (savedCycle >= 0) {
                setAncHoldCycleInternal(savedCycle, false);
                Thread.sleep(60);
            }
            if (hasWind) {
                boolean wind = prefs.getBoolean("saved_wind_noise", true);
                mState.windNoiseReduction = wind;
                sendCmd(RealmeProtocol.OP_FEATURES_SET, 0x04, new byte[]{(byte) RealmeProtocol.FEAT_WIND_NOISE, (byte) (wind ? 1 : 0)});
                Thread.sleep(60);
            }
            if (hasVocal) {
                boolean vocal = prefs.getBoolean("saved_vocal_enhance", true);
                mState.vocalEnhancement = vocal;
                sendCmd(RealmeProtocol.OP_FEATURES_SET, 0x04, new byte[]{(byte) RealmeProtocol.FEAT_VOCAL_ENHANCE, (byte) (vocal ? 1 : 0)});
                Thread.sleep(60);
            }
            if (!mState.inCaselessStandby) {
                if (savedMode > 0) {
                    setAncModeInternal(savedMode, false);
                    Thread.sleep(60);
                }
                if (savedLevel > 0) {
                    setAncLevelInternal(savedLevel, false);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Error restoring ANC prefs", e);
        }
        notifyStateChanged();
    }

    // ------------------------------------------------------------------------
    // Command Dispatcher
    // ------------------------------------------------------------------------

    public synchronized void sendCmd(int opcode, int action, byte[] payload) {
        if (!mRunning || mOutStream == null) {
            Log.w(TAG, String.format("sendCmd: Dropped cmd 0x%02X%02X - socket not connected (running=%b, outStream=%s)",
                    action, opcode, mRunning, mOutStream));
            return;
        }
        byte[] packet = RealmeProtocol.makePacket(opcode, action, payload);
        logPacket("TX", RealmeProtocol.toHex(packet, packet.length));
        try {
            mOutStream.write(packet);
            mOutStream.flush();
        } catch (Exception e) {
            logPacket("ERR", "Write failed: " + e.getMessage());
        }
    }

    public void setAncMode(int mode) {
        setAncModeInternal(mode, true);
    }

    private void setAncModeInternal(int mode, boolean userInitiated) {
        mState.ancMode = mode;
        if (userInitiated) {
            mLastSteadyAnc = mode;
            if (mode > 1) {
                mPrevNonOffAnc = mode;
            }
            mLastAutoOffPushMs = 0L;
            if (!mState.inCaselessStandby) {
                mPendingCaselessAnc = -1;
            }
            getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                .edit()
                .putInt("saved_anc_mode", mode)
                .apply();
        }
        sendCmd(RealmeProtocol.OP_ANC_SET, 0x04, new byte[]{0x01, 0x01, (byte) mode});
        notifyStateChanged();
    }

    public void setAncLevel(int level) {
        setAncLevelInternal(level, true);
    }

    private void setAncLevelInternal(int level, boolean persist) {
        mState.ancLevel = level;
        if (persist) {
            getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                .edit()
                .putInt("saved_anc_level", level)
                .apply();
        }
        sendCmd(RealmeProtocol.OP_ANC_SET, 0x04, new byte[]{0x01, 0x02, (byte) level});
        notifyStateChanged();
    }

    public void setAncHoldCycle(int mask) {
        setAncHoldCycleInternal(mask, true);
    }

    private void setAncHoldCycleInternal(int mask, boolean persist) {
        mState.ancHoldCycleMask = mask;
        if (persist) {
            getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                .edit()
                .putInt("saved_anc_cycle", mask)
                .apply();
        }
        // Realme Buds Air 8 uses cycleType 2 [0x02, 0x02, mask]; send both subtypes for reliability
        sendCmd(RealmeProtocol.OP_ANC_SET, 0x04, new byte[]{0x02, 0x02, (byte) mask});
        sendCmd(RealmeProtocol.OP_ANC_SET, 0x04, new byte[]{0x02, 0x01, (byte) mask});
        notifyStateChanged();
    }

    public void setEqPreset(int preset) {
        mState.eqPreset = preset;
        sendCmd(RealmeProtocol.OP_EQ_SET, 0x04, new byte[]{(byte) preset});
        notifyStateChanged();
    }

    public void applyCustomEq(int[] bands) {
        if (bands != null && bands.length == 6) {
            System.arraycopy(bands, 0, mState.eqBands, 0, 6);
        }
        // Custom EQ: 0x0418 payload: 01 06 [b1..b6] 04
        byte[] payload = new byte[9];
        payload[0] = 0x01; // Preset id: Custom 1
        payload[1] = 0x06; // Band count
        for (int i = 0; i < 6; i++) {
            payload[2 + i] = (byte) mState.eqBands[i];
        }
        payload[8] = 0x04; // Select preset 4 (Custom1)
        sendCmd(RealmeProtocol.OP_CUSTOM_EQ_SAVE, 0x04, payload);
        mState.eqPreset = 4;
        notifyStateChanged();
    }

    public void setFeature(int featureId, int value) {
        if (featureId == RealmeProtocol.FEAT_WIND_NOISE) {
            getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("saved_wind_noise", value == 1)
                .apply();
        } else if (featureId == RealmeProtocol.FEAT_VOCAL_ENHANCE) {
            getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("saved_vocal_enhance", value == 1)
                .apply();
        }
        sendCmd(RealmeProtocol.OP_FEATURES_SET, 0x04, new byte[]{(byte) featureId, (byte) value});
        // Optimistically update state
        updateFeatureState(featureId, value);
        notifyStateChanged();
    }

    public void setGameMode(boolean enabled) {
        setFeature(RealmeProtocol.FEAT_GAME_MODE, enabled ? 1 : 0);
    }

    public void setDynamicBass(boolean enabled, int level) {
        mState.dynamicBass = enabled;
        mState.dynamicBassLevel = level;
        sendCmd(RealmeProtocol.OP_FEATURES_SET, 0x04, new byte[]{(byte) RealmeProtocol.FEAT_DYNAMIC_BASS, (byte) (enabled ? 1 : 0)});
        if (enabled) {
            sendCmd(RealmeProtocol.OP_DYNAMIC_BASS, 0x04, new byte[]{(byte) level});
        }
        notifyStateChanged();
    }

    public void setGesture(int dev, int act, int fn) {
        SharedPreferences.Editor edit = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE).edit();
        if (dev == 1) {
            if (act == 1) { mState.gestureLeftSingle = fn; edit.putInt("gesture_ls", fn); }
            else if (act == 2) { mState.gestureLeftDouble = fn; edit.putInt("gesture_ld", fn); }
            else if (act == 3) { mState.gestureLeftTriple = fn; edit.putInt("gesture_lt", fn); }
            else if (act == 4) { mState.gestureLeftHold = fn; edit.putInt("gesture_lh", fn); }
        } else if (dev == 2) {
            if (act == 1) { mState.gestureRightSingle = fn; edit.putInt("gesture_rs", fn); }
            else if (act == 2) { mState.gestureRightDouble = fn; edit.putInt("gesture_rd", fn); }
            else if (act == 3) { mState.gestureRightTriple = fn; edit.putInt("gesture_rt", fn); }
            else if (act == 4) { mState.gestureRightHold = fn; edit.putInt("gesture_rh", fn); }
        }
        edit.apply();
        byte[] payload = new byte[]{
            0x01, // Count
            (byte) dev,
            0x01, // Button 1
            (byte) act,
            (byte) fn
        };
        sendCmd(RealmeProtocol.OP_KEY_FUNCTION_SET, 0x04, payload);
        notifyStateChanged();
    }

    public void setGesturesBulk(int ls, int ld, int lt, int lh, int rs, int rd, int rt, int rh) {
        mState.gestureLeftSingle = ls;
        mState.gestureLeftDouble = ld;
        mState.gestureLeftTriple = lt;
        mState.gestureLeftHold = lh;
        mState.gestureRightSingle = rs;
        mState.gestureRightDouble = rd;
        mState.gestureRightTriple = rt;
        mState.gestureRightHold = rh;

        if (!mState.isHelmetMode && !mState.inCaselessStandby) {
            getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                .edit()
                .putInt("gesture_ls", ls)
                .putInt("gesture_ld", ld)
                .putInt("gesture_lt", lt)
                .putInt("gesture_lh", lh)
                .putInt("gesture_rs", rs)
                .putInt("gesture_rd", rd)
                .putInt("gesture_rt", rt)
                .putInt("gesture_rh", rh)
                .apply();
        }

        byte[] payload = new byte[]{
            0x08, // Count: 8 slots
            0x01, 0x01, 0x01, (byte) ls, // Left Single
            0x01, 0x01, 0x02, (byte) ld, // Left Double
            0x01, 0x01, 0x03, (byte) lt, // Left Triple
            0x01, 0x01, 0x04, (byte) lh, // Left Hold
            0x02, 0x01, 0x01, (byte) rs, // Right Single
            0x02, 0x01, 0x02, (byte) rd, // Right Double
            0x02, 0x01, 0x03, (byte) rt, // Right Triple
            0x02, 0x01, 0x04, (byte) rh  // Right Hold
        };
        sendCmd(RealmeProtocol.OP_KEY_FUNCTION_SET, 0x04, payload);
        notifyStateChanged();
    }

    public void setGesturesBulk(int ld, int lt, int lh, int rd, int rt, int rh) {
        setGesturesBulk(mState.gestureLeftSingle, ld, lt, lh, mState.gestureRightSingle, rd, rt, rh);
    }

    private void saveGesturesToPrefs(SharedPreferences prefs, String prefix) {
        SharedPreferences.Editor edit = prefs.edit();
        int ls = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_ls", 1) : mState.gestureLeftSingle;
        int ld = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_ld", 1) : mState.gestureLeftDouble;
        int lt = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_lt", 6) : mState.gestureLeftTriple;
        int lh = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_lh", 8) : mState.gestureLeftHold;
        int rs = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_rs", 1) : mState.gestureRightSingle;
        int rd = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_rd", 1) : mState.gestureRightDouble;
        int rt = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_rt", 6) : mState.gestureRightTriple;
        int rh = (mState.inCaselessStandby || mState.isHelmetMode) ? prefs.getInt("gesture_rh", 8) : mState.gestureRightHold;
        if (ls != 0) edit.putInt(prefix + "ls", ls);
        if (ld != 0) edit.putInt(prefix + "ld", ld);
        if (lt != 0) edit.putInt(prefix + "lt", lt);
        if (lh != 0) edit.putInt(prefix + "lh", lh);
        if (rs != 0) edit.putInt(prefix + "rs", rs);
        if (rd != 0) edit.putInt(prefix + "rd", rd);
        if (rt != 0) edit.putInt(prefix + "rt", rt);
        if (rh != 0) edit.putInt(prefix + "rh", rh);
        edit.apply();
    }

    private void restoreGesturesFromPrefs(SharedPreferences prefs, String prefix) {
        int ls = prefs.getInt(prefix + "ls", prefs.getInt("gesture_ls", 1));
        int ld = prefs.getInt(prefix + "ld", prefs.getInt("gesture_ld", 1));
        int lt = prefs.getInt(prefix + "lt", prefs.getInt("gesture_lt", 6));
        int lh = prefs.getInt(prefix + "lh", prefs.getInt("gesture_lh", 8));
        int rs = prefs.getInt(prefix + "rs", prefs.getInt("gesture_rs", 1));
        int rd = prefs.getInt(prefix + "rd", prefs.getInt("gesture_rd", 1));
        int rt = prefs.getInt(prefix + "rt", prefs.getInt("gesture_rt", 6));
        int rh = prefs.getInt(prefix + "rh", prefs.getInt("gesture_rh", 8));

        if (ls == 0) ls = 1;
        if (ld == 0) ld = 1;
        if (lt == 0) lt = 6;
        if (lh == 0) lh = 8;
        if (rs == 0) rs = 1;
        if (rd == 0) rd = 1;
        if (rt == 0) rt = 6;
        if (rh == 0) rh = 8;

        setGesturesBulk(ls, ld, lt, lh, rs, rd, rt, rh);
    }

    public void setHelmetMode(boolean enabled) {
        SharedPreferences prefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        if (enabled) {
            saveGesturesToPrefs(prefs, "pre_helmet_");
            prefs.edit().putBoolean("pre_helmet_inear", mState.inEarDetection).apply();

            mState.isHelmetMode = true;
            // Lock all touch controls to None (0x00)
            setGesturesBulk(0, 0, 0, 0, 0, 0, 0, 0);
            // Disable In-Ear Detection to prevent wear bouncing under helmet
            setFeature(RealmeProtocol.FEAT_IN_EAR, 0);
        } else {
            mState.isHelmetMode = false;
            restoreGesturesFromPrefs(prefs, "pre_helmet_");
            boolean inEar = prefs.getBoolean("pre_helmet_inear", true);
            setFeature(RealmeProtocol.FEAT_IN_EAR, inEar ? 1 : 0);
        }
        notifyStateChanged();
    }

    private final Runnable mDeviceQueryRunnable = new Runnable() {
        @Override
        public void run() {
            if (mRunning && mState.connState == BudsState.ConnState.CONNECTED) {
                queryConnectedDevices();
                mMainHandler.postDelayed(this, 1200);
            }
        }
    };

    public void startDeviceQueryLoop() {
        mMainHandler.removeCallbacks(mDeviceQueryRunnable);
        queryConnectedDevices();
        mMainHandler.postDelayed(mDeviceQueryRunnable, 1200);
    }

    public void stopDeviceQueryLoop() {
        mMainHandler.removeCallbacks(mDeviceQueryRunnable);
    }

    public void queryConnectedDevices() {
        sendCmd(RealmeProtocol.OP_MULTI_CONNECT_INFO, 0x01, new byte[0]); // Cmd 0x0112: Query Multi-Connect Devices
        sendCmd(RealmeProtocol.OP_PREFERRED_DEVICE, 0x01, new byte[]{0x02}); // Cmd 0x0132 02: Query Preferred Device
        checkLocalAudioState();
    }

    private void checkLocalAudioState() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
            boolean isPlaying = (am != null && (am.isMusicActive() || am.getMode() == android.media.AudioManager.MODE_IN_CALL || am.getMode() == android.media.AudioManager.MODE_IN_COMMUNICATION));
            if (mState.isLocalA2dpPlaying != isPlaying) {
                mState.isLocalA2dpPlaying = isPlaying;
                notifyStateChanged();
            }
        } catch (Exception ignored) {}
    }
    private final Runnable mClearConnectingStateRunnable = () -> {
        if (mState.pendingConnectingMac != null) {
            Log.d(TAG, "Connecting state timed out for " + mState.pendingConnectingMac);
            mState.pendingConnectingMac = null;
            notifyStateChanged();
        }
    };

    public void disconnectDevice(RealmeProtocol.DeviceInfo dev) {
        if (dev == null || dev.mac == null || dev.mac.length < 6) return;
        Log.d(TAG, "disconnectDevice: Disconnecting " + dev.name + " (" + dev.getMacString() + ")");

        if (!mRunning || mOutStream == null) {
            Log.w(TAG, "disconnectDevice: SPP socket is not connected! Auto-reconnecting and will retry in 1500ms...");
            reconnect();
            mMainHandler.postDelayed(() -> disconnectDevice(dev), 1500);
            return;
        }

        if (mState.pendingConnectingMac != null && mState.pendingConnectingMac.equalsIgnoreCase(dev.getMacString())) {
            mState.pendingConnectingMac = null;
            mMainHandler.removeCallbacks(mClearConnectingStateRunnable);
            notifyStateChanged();
        }

        // Wire MAC (Little-Endian: matches firmware internal device table)
        byte[] wireMac = new byte[6];
        System.arraycopy(dev.mac, 0, wireMac, 0, 6);

        // Official 8-byte protocol (realme Link SetCommandManager.u):
        // [0x01 (count=1), mac[0..5] (6B Little-Endian), action (0x00=Disconnect)]
        byte[] pOfficial = new byte[8];
        pOfficial[0] = 0x01;
        System.arraycopy(wireMac, 0, pOfficial, 1, 6);
        pOfficial[7] = 0x00; // 0x00: Disconnect
        sendCmd(RealmeProtocol.OP_OPERATE_MULTI_CONNECT, 0x04, pOfficial);

        startDeviceQueryLoop();
    }

    public void connectDevice(RealmeProtocol.DeviceInfo dev) {
        if (dev == null || dev.mac == null || dev.mac.length < 6) return;
        Log.d(TAG, "connectDevice: Connecting " + dev.name + " (" + dev.getMacString() + ")");

        if (!mRunning || mOutStream == null) {
            reconnect();
            mMainHandler.postDelayed(() -> connectDevice(dev), 1500);
            return;
        }

        // Set pending connecting MAC so UI immediately reflects "Connecting..."
        mState.pendingConnectingMac = dev.getMacString();
        mManualConnectBypassMac = dev.getMacString().toUpperCase();
        mMainHandler.removeCallbacks(mClearManualBypassRunnable);
        mMainHandler.postDelayed(mClearManualBypassRunnable, 30000);
        notifyStateChanged();

        // 16s timeout to clear pending state if connection fails
        mMainHandler.removeCallbacks(mClearConnectingStateRunnable);
        mMainHandler.postDelayed(mClearConnectingStateRunnable, 16000);

        // Ensure Multi-Device Connection is enabled on the earbuds first so incoming link isn't rejected
        if (!mState.dualDeviceEnabled) {
            Log.d(TAG, "connectDevice: Multi-device connection disabled, enabling on earbuds first...");
            setFeature(RealmeProtocol.FEAT_MULTI_DEVICE, 1);
        }

        byte[] wireMac = new byte[6];
        System.arraycopy(dev.mac, 0, wireMac, 0, 6);

        // Official 8-byte protocol (realme Link SetCommandManager.u):
        // [0x01 (count=1), mac[0..5] (6B Little-Endian), action (0x01=Connect)]
        byte[] pOfficial = new byte[8];
        pOfficial[0] = 0x01;
        System.arraycopy(wireMac, 0, pOfficial, 1, 6);
        pOfficial[7] = 0x01; // 0x01: Connect
        sendCmd(RealmeProtocol.OP_OPERATE_MULTI_CONNECT, 0x04, pOfficial);

        // Start active query loop to catch status change immediately
        startDeviceQueryLoop();
    }

    public void removeDevice(RealmeProtocol.DeviceInfo dev) {
        if (dev == null || dev.mac == null || dev.mac.length < 6) return;
        Log.d(TAG, "removeDevice: Removing " + dev.name + " (" + dev.getMacString() + ") from earbud memory");

        if (!mRunning || mOutStream == null) {
            reconnect();
            mMainHandler.postDelayed(() -> removeDevice(dev), 1500);
            return;
        }

        if (mState.pendingConnectingMac != null && mState.pendingConnectingMac.equalsIgnoreCase(dev.getMacString())) {
            mState.pendingConnectingMac = null;
            mMainHandler.removeCallbacks(mClearConnectingStateRunnable);
            notifyStateChanged();
        }

        byte[] wireMac = new byte[6];
        System.arraycopy(dev.mac, 0, wireMac, 0, 6);

        // Official 8-byte protocol (realme Link SetCommandManager.u):
        // [0x01 (count=1), mac[0..5] (6B Little-Endian), action (0x02=Unpair/Delete)]
        byte[] pOfficial = new byte[8];
        pOfficial[0] = 0x01;
        System.arraycopy(wireMac, 0, pOfficial, 1, 6);
        pOfficial[7] = 0x02; // 0x02: Unpair / Delete
        sendCmd(RealmeProtocol.OP_OPERATE_MULTI_CONNECT, 0x04, pOfficial);

        startDeviceQueryLoop();
    }

    public void setPreferredDevice(String mac, boolean isAuto) {
        mState.isPreferredAuto = isAuto;
        mState.preferredDeviceMac = mac;
        if (isAuto) {
            sendCmd(RealmeProtocol.OP_PREFERRED_DEVICE, 0x01, new byte[]{0x01, 0x00});
        } else if (mac != null) {
            byte[] macBytes = parseMac(mac);
            if (macBytes != null) {
                byte[] p = new byte[8];
                p[0] = 0x01;
                p[1] = 0x01;
                System.arraycopy(macBytes, 0, p, 2, 6);
                sendCmd(RealmeProtocol.OP_PREFERRED_DEVICE, 0x01, p);
            }
        }
        notifyStateChanged();
    }

    private byte[] parseMac(String macStr) {
        if (macStr == null) return null;
        String[] parts = macStr.split(":");
        if (parts.length != 6) return null;
        byte[] bytes = new byte[6];
        try {
            for (int i = 0; i < 6; i++) {
                bytes[i] = (byte) Integer.parseInt(parts[i], 16);
            }
            return bytes;
        } catch (Exception e) {
            return null;
        }
    }


    public boolean isThisPhone(RealmeProtocol.DeviceInfo dev) {
        if (dev == null) return false;
        if (dev.isCurrent) return true;
        try {
            String localMac = Settings.Secure.getString(getContentResolver(), "bluetooth_address");
            if (localMac != null && !localMac.isEmpty() && !localMac.equalsIgnoreCase("02:00:00:00:00:00")) {
                if (localMac.equalsIgnoreCase(dev.getMacString())) return true;
            }
        } catch (Exception ignored) {}
        return isThisPhone(dev.name);
    }

    public boolean isThisPhone(String devName) {
        if (devName == null || devName.trim().isEmpty()) return false;
        String curDevName = Settings.Global.getString(getContentResolver(), "device_name");
        String btName = null;
        try {
            BluetoothManager bm = getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
            if (adapter != null) btName = adapter.getName();
        } catch (SecurityException ignored) {}

        String trimName = devName.trim();
        if (curDevName != null && !curDevName.isEmpty() && trimName.equalsIgnoreCase(curDevName.trim())) return true;
        if (btName != null && !btName.isEmpty() && trimName.equalsIgnoreCase(btName.trim())) return true;
        if (Build.MODEL != null && trimName.equalsIgnoreCase(Build.MODEL.trim())) return true;
        return false;
    }


    public void disconnectThisPhone(RealmeProtocol.DeviceInfo dev) {
        if (dev != null) {
            Log.d(TAG, "disconnectThisPhone: Instructing earbuds to disconnect local phone (" + dev.getMacString() + ")");
            disconnectDevice(dev);
            mMainHandler.postDelayed(() -> {
                Log.d(TAG, "disconnectThisPhone: Closing local SPP session after earbud disconnect command");
                disconnectInternal();
                onDisconnected();
            }, 600);
        } else {
            disconnectThisPhone();
        }
    }

    public void disconnectThisPhone() {
        if (mState.devices != null) {
            for (RealmeProtocol.DeviceInfo d : mState.devices) {
                if (isThisPhone(d)) {
                    disconnectThisPhone(d);
                    return;
                }
            }
        }
        Log.d(TAG, "disconnectThisPhone: Disconnecting local SPP session");
        disconnectInternal();
        onDisconnected();
    }

    public void unpairThisPhone() {
        Log.d(TAG, "unpairThisPhone: Disconnecting local SPP session prior to unpair");
        disconnectInternal();
        onDisconnected();
    }

    public void ringBuds(boolean ring) {
        byte[] payload = new byte[]{(byte) (ring ? 3 : 0)}; // 3 = Ring both L & R
        sendCmd(RealmeProtocol.OP_RING_BUDS, 0x04, payload);
    }

    public void startFitTest() {
        mState.fitTestLeft = -1;
        mState.fitTestRight = -1;
        notifyStateChanged();
        sendCmd(RealmeProtocol.OP_FIT_TEST, 0x04, new byte[]{0x01});
    }

    public void stopFitTest() {
        sendCmd(RealmeProtocol.OP_FIT_TEST, 0x04, new byte[]{0x02});
    }

    public void startPersonalAnc() {
        mState.personalAncStatus = 0;
        sendCmd(RealmeProtocol.OP_PERSONAL_ANC, 0x04, new byte[]{0x01});
        notifyStateChanged();
    }

    public void cancelPersonalAnc() {
        mState.personalAncStatus = -1;
        sendCmd(RealmeProtocol.OP_PERSONAL_ANC, 0x04, new byte[]{0x02});
        notifyStateChanged();
    }

    private void updateFeatureState(int featureId, int value) {
        boolean on = (value == 1);
        switch (featureId) {
            case RealmeProtocol.FEAT_AUTO_ANSWER: mState.autoAnswer = on; break;
            case RealmeProtocol.FEAT_IN_EAR: mState.inEarDetection = on; break;
            case RealmeProtocol.FEAT_GAME_MODE: mState.gameMode = on; break;
            case RealmeProtocol.FEAT_DYNAMIC_BASS: mState.dynamicBass = on; break;
            case RealmeProtocol.FEAT_SPATIAL_AUDIO: mState.spatialAudio = on; break;
            case RealmeProtocol.FEAT_WIND_NOISE: mState.windNoiseReduction = on; break;
            case RealmeProtocol.FEAT_VOCAL_ENHANCE: mState.vocalEnhancement = on; break;
            case RealmeProtocol.FEAT_HI_RES: mState.hiResAudio = on; break;
            case RealmeProtocol.FEAT_GOLDEN_SOUND: mState.goldenSound = on; break;
            case RealmeProtocol.FEAT_MULTI_DEVICE: mState.dualDeviceEnabled = on; break;
        }
    }

    // ------------------------------------------------------------------------
    // RealmeProtocol.Listener Implementation
    // ------------------------------------------------------------------------

    private boolean isWorn(int status) {
        return status >= 0 && (status & 0x02) != 0;
    }

    private boolean isBudInCase(int status) {
        return status >= 0 && (status & 0x04) == 0 && (status & 0x01) == 0;
    }

    private void checkBatteryHealth() {
        if (mState.batteryLeft >= 0 && mState.batteryRight >= 0) {
            int delta = Math.abs(mState.batteryLeft - mState.batteryRight);
            if (mState.chargingCase && (mState.chargingLeft ^ mState.chargingRight)) {
                String badSide = mState.chargingLeft ? "Right" : "Left";
                mState.batteryHealthStatus = "Poor Contact: " + badSide + " earbud is not charging in case. Clean pogo pins.";
            } else if (delta >= 15 && isWorn(mState.wearLeft) && isWorn(mState.wearRight)) {
                String weakSide = (mState.batteryLeft < mState.batteryRight) ? "Left" : "Right";
                mState.batteryHealthStatus = "Asymmetric Drain: " + weakSide + " bud is " + delta + "% lower than other.";
            } else {
                mState.batteryHealthStatus = null;
            }
        }
    }

    @Override
    public void onBatteryUpdate(int left, int right, int box) {
        if (left >= 0) mState.batteryLeft = left;
        if (right >= 0) mState.batteryRight = right;
        if (box >= 0) mState.batteryCase = box;
        if (mLogPendingConnectBat) {
            mLogPendingConnectBat = false;
            recordBatteryEvent("CONN", mState.batteryLeft, mState.batteryRight, mState.batteryCase, true);
        } else {
            recordBatteryEvent("BAT", mState.batteryLeft, mState.batteryRight, mState.batteryCase, false);
        }
        checkBatteryHealth();
        notifyStateChanged();
    }

    private void recordBatteryEvent(String event, int left, int right, int box, boolean force) {
        if (!force && left == mLastLoggedBatL && right == mLastLoggedBatR && box == mLastLoggedBatC) {
            return;
        }
        if (left < 0 && right < 0 && box < 0 && !"DISC".equals(event)) {
            return;
        }
        mLastLoggedBatL = left;
        mLastLoggedBatR = right;
        mLastLoggedBatC = box;
        long now = System.currentTimeMillis();
        Log.d(TAG, String.format("BAT[%s] L=%d R=%d C=%d ANC=%d", event, left, right, box, mState.ancMode));
        SharedPreferences prefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        String existing = prefs.getString(PREF_BATTERY_HISTORY, "");
        String updated = appendBatteryLogEntry(existing, now, event, left, right, box, mState.ancMode, MAX_BATTERY_HISTORY);
        prefs.edit().putString(PREF_BATTERY_HISTORY, updated).apply();
    }

    public static String appendBatteryLogEntry(String existing, long tsMs, String event, int left, int right, int box, int ancMode, int maxEntries) {
        String entry = tsMs + "|" + event + "|" + left + "|" + right + "|" + box + "|" + ancMode;
        List<String> lines = new ArrayList<>();
        if (existing != null && !existing.isEmpty()) {
            for (String s : existing.split("\n")) {
                if (!s.isEmpty()) lines.add(s);
            }
        }
        lines.add(entry);
        int start = Math.max(0, lines.size() - Math.max(1, maxEntries));
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < lines.size(); i++) {
            if (i > start) sb.append('\n');
            sb.append(lines.get(i));
        }
        return sb.toString();
    }

    public List<String> getBatteryHistory() {
        List<String> out = new ArrayList<>();
        String raw = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
            .getString(PREF_BATTERY_HISTORY, "");
        if (raw != null && !raw.isEmpty()) {
            String[] lines = raw.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                if (!lines[i].isEmpty()) out.add(lines[i]);
            }
        }
        return out;
    }

    public void clearBatteryHistory() {
        getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
            .edit()
            .remove(PREF_BATTERY_HISTORY)
            .apply();
    }

    @Override
    public void onChargingUpdate(int leftState, int rightState, int boxState) {
        if (leftState >= 0) mState.chargingLeft = (leftState == 1);
        if (rightState >= 0) mState.chargingRight = (rightState == 1);
        if (boxState >= 0) mState.chargingCase = (boxState == 1);
        if (mState.chargingLeft || mState.chargingRight) {
            cancelPendingCaselessEnter();
            if (mState.inCaselessStandby) {
                exitCaselessStandby(false);
            }
        }
        checkBatteryHealth();
        notifyStateChanged();
    }

    public void setPromptVolume(int volume) {
        Log.d(TAG, "setPromptVolume: " + volume);
        sendCmd(RealmeProtocol.OP_PROMPT_VOL_SET, 0x04, new byte[]{(byte) volume});
        mState.promptVolume = volume;
        notifyStateChanged();
    }

    public void queryPromptVolume() {
        sendCmd(RealmeProtocol.OP_PROMPT_VOL_QUERY, 0x01, new byte[0]);
    }

    public void setHighVolumeBoost(boolean enabled) {
        Log.d(TAG, "setHighVolumeBoost: " + enabled);
        sendCmd(RealmeProtocol.OP_HIGH_VOLUME_SET, 0x04, new byte[]{enabled ? (byte) 1 : (byte) 0});
        mState.highVolumeBoost = enabled;
        notifyStateChanged();
    }

    public void queryHighVolumeBoost() {
        sendCmd(RealmeProtocol.OP_HIGH_VOLUME_QUERY, 0x01, new byte[0]);
    }

    public void setAutoPowerOffMinutes(int minutes) {
        Log.d(TAG, "setAutoPowerOffMinutes: " + minutes);
        sendCmd(RealmeProtocol.OP_AUTO_POWER_OFF_SET, 0x04, new byte[]{(byte) minutes});
        mState.autoPowerOffMinutes = minutes;
        notifyStateChanged();
    }

    public void queryAutoPowerOff() {
        sendCmd(RealmeProtocol.OP_AUTO_POWER_OFF_QUERY, 0x01, new byte[0]);
    }

    public void factoryResetBuds() {
        Log.d(TAG, "factoryResetBuds: Sending hardware factory reset command");
        sendCmd(RealmeProtocol.OP_FACTORY_RESET, 0x04, new byte[]{0x01});
    }

    public void playHearingTone(int ear, int freqBand, int dbValue) {
        Log.d(TAG, "playHearingTone: ear=" + ear + ", freqBand=" + freqBand + ", db=" + dbValue);
        sendCmd(RealmeProtocol.OP_HEARING_DETECTION, 0x04, new byte[]{
            0x03, 0x01, (byte) ear, (byte) freqBand, (byte) dbValue
        });
    }

    public void pauseHearingTone() {
        Log.d(TAG, "pauseHearingTone");
        sendCmd(RealmeProtocol.OP_HEARING_DETECTION, 0x04, new byte[]{ 0x04, 0x00 });
    }

    public void stopHearingDetection() {
        Log.d(TAG, "stopHearingDetection");
        sendCmd(RealmeProtocol.OP_HEARING_DETECTION, 0x04, new byte[]{ 0x00 });
    }

    public void commitHearingProfile(int uniqueId, java.util.List<RealmeProtocol.HearingEnhanceNode> nodes) {
        Log.d(TAG, "commitHearingProfile: uniqueId=" + uniqueId + ", nodes=" + (nodes != null ? nodes.size() : 0));
        int count = nodes != null ? nodes.size() : 0;
        byte[] payload = new byte[2 + count * 3 + 4];
        payload[0] = 0x01;
        payload[1] = (byte) (count & 0xFF);
        int idx = 2;
        if (nodes != null) {
            for (RealmeProtocol.HearingEnhanceNode node : nodes) {
                payload[idx++] = (byte) node.ear;
                payload[idx++] = (byte) node.freqBand;
                payload[idx++] = (byte) node.dbValue;
            }
        }
        payload[idx++] = (byte) ((uniqueId >> 24) & 0xFF);
        payload[idx++] = (byte) ((uniqueId >> 16) & 0xFF);
        payload[idx++] = (byte) ((uniqueId >> 8) & 0xFF);
        payload[idx++] = (byte) (uniqueId & 0xFF);
        sendCmd(RealmeProtocol.OP_HEARING_DETECTION, 0x04, payload);

        // Turn on Golden Sound feature
        setFeature(RealmeProtocol.FEAT_GOLDEN_SOUND, 1);
    }

    public void resyncBuds() {
        Log.d(TAG, "resyncBuds: flushing audio buffers and re-pushing states");
        // 1. Audio clock & buffer flush via transient focus request
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
                AudioFocusRequest focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .build();
                am.requestAudioFocus(focusReq);
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    try {
                        am.abandonAudioFocusRequest(focusReq);
                    } catch (Exception ignored) {}
                }, 150);
            }
        } catch (Exception e) {
            Log.w(TAG, "Audio focus flush error: " + e.getMessage());
        }

        // 2. Refresh Hardware battery & wear detection
        sendCmd(RealmeProtocol.OP_BATTERY, 0x01, new byte[0]);
        sendCmd(RealmeProtocol.OP_WEAR, 0x01, new byte[0]);

        // 3. Re-push ANC Mode and Strength to force primary earbud to push settings to secondary
        if (mState.ancMode != 0) {
            setAncModeInternal(mState.ancMode, false);
        }
        if (mState.ancMode == 8 && mState.ancLevel != 0) {
            setAncLevel(mState.ancLevel);
        }

        // 4. Re-push EQ preset & Dynamic Bass
        if (mState.eqPreset != 0) {
            setEqPreset(mState.eqPreset);
        }
        if (mState.dynamicBass) {
            setDynamicBass(true, mState.dynamicBassLevel);
        }
    }

    @Override
    public void onHighVolumeUpdate(boolean enabled) {
        Log.d(TAG, "onHighVolumeUpdate: " + enabled);
        mState.highVolumeBoost = enabled;
        notifyStateChanged();
    }

    @Override
    public void onAutoPowerOffUpdate(int minutes) {
        Log.d(TAG, "onAutoPowerOffUpdate: " + minutes + " min");
        mState.autoPowerOffMinutes = minutes;
        if (mState.caselessOffMode && minutes != 0 && mRunning) {
            Log.d(TAG, "Caseless Off Mode active: enforcing Auto Power-Off = Never (0)");
            setAutoPowerOffMinutes(0);
            return;
        }
        notifyStateChanged();
    }

    public void setSmartWearAutoTrans(boolean enabled) {
        mState.smartWearAutoTrans = enabled;
        getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("smart_wear_trans", enabled)
            .apply();
        notifyStateChanged();
    }

    private boolean isDockedInCase() {
        return mState.chargingLeft || mState.chargingRight
            || isBudInCase(mState.wearLeft) || isBudInCase(mState.wearRight);
    }

    private void cancelPendingCaselessEnter() {
        mCaselessEnterPending = false;
        mMainHandler.removeCallbacks(mCaselessEnterRunnable);
    }

    private void scheduleCaselessEnter() {
        if (mCaselessEnterPending) return;
        mCaselessEnterPending = true;
        mMainHandler.postDelayed(mCaselessEnterRunnable, CASELESS_OFF_DELAY_MS);
    }

    public void setCaselessOffMode(boolean enabled) {
        mState.caselessOffMode = enabled;
        getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("caseless_off_mode", enabled)
            .apply();

        if (enabled) {
            if (mRunning && !mState.isHelmetMode && !mState.inEarDetection) {
                setFeature(RealmeProtocol.FEAT_IN_EAR, 1);
            }
            if (mRunning && mState.autoPowerOffMinutes != 0) {
                setAutoPowerOffMinutes(0);
            }
            boolean hasWearData = (mState.wearLeft >= 0 || mState.wearRight >= 0);
            if (mRunning && hasWearData && !isWorn(mState.wearLeft) && !isWorn(mState.wearRight) && !isDockedInCase()) {
                mPendingCaselessAnc = resolveAncToSave();
                scheduleCaselessEnter();
            }
        } else {
            cancelPendingCaselessEnter();
            mPendingCaselessAnc = -1;
            exitCaselessStandby(true);
        }
        notifyStateChanged();
    }

    private int resolveAncToSave() {
        if (mSavedAncBeforeSingleWear != -1) {
            return mSavedAncBeforeSingleWear;
        }
        if (mState.ancMode == 1 && mPrevNonOffAnc > 1
                && (System.currentTimeMillis() - mLastAutoOffPushMs) < 2500L) {
            return mPrevNonOffAnc;
        }
        if (mState.ancMode > 0) {
            return mState.ancMode;
        }
        return mLastSteadyAnc > 0 ? mLastSteadyAnc : 1;
    }

    private void enterCaselessStandby() {
        if (!mState.caselessOffMode || mState.inCaselessStandby || !mRunning) return;
        if (mState.wearLeft < 0 && mState.wearRight < 0) return;
        if (isWorn(mState.wearLeft) || isWorn(mState.wearRight) || isDockedInCase()) return;

        SharedPreferences prefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        int ancToSave = (mSavedAncBeforeSingleWear != -1)
            ? mSavedAncBeforeSingleWear
            : (mPendingCaselessAnc > 0 ? mPendingCaselessAnc : resolveAncToSave());
        mSavedAncBeforeSingleWear = -1;
        mPendingCaselessAnc = -1;

        boolean lockGestures = !mState.isHelmetMode;
        if (lockGestures) {
            saveGesturesToPrefs(prefs, "pre_caseless_");
        }
        prefs.edit()
            .putInt("pre_caseless_anc", ancToSave)
            .putBoolean("pre_caseless_gestures_locked", lockGestures)
            .putBoolean("in_caseless_standby", true)
            .apply();

        mState.inCaselessStandby = true;
        Log.d(TAG, "Caseless Off Mode: both buds out of ears -> switching ANC Off & locking gestures (saved ANC=" + ancToSave + ")");

        if (mState.ancMode != 1) {
            setAncModeInternal(1, false);
        }
        if (lockGestures) {
            setGesturesBulk(0, 0, 0, 0, 0, 0, 0, 0);
        }
        notifyStateChanged();
    }

    private void exitCaselessStandby(boolean restoreAnc) {
        cancelPendingCaselessEnter();
        mPendingCaselessAnc = -1;
        if (!mState.inCaselessStandby) return;

        SharedPreferences prefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        int savedAnc = prefs.getInt("pre_caseless_anc", -1);
        boolean gesturesLocked = prefs.getBoolean("pre_caseless_gestures_locked", false);

        prefs.edit()
            .putBoolean("in_caseless_standby", false)
            .remove("pre_caseless_anc")
            .remove("pre_caseless_gestures_locked")
            .apply();
        mState.inCaselessStandby = false;

        Log.d(TAG, "Caseless Off Mode: exiting standby (restoreAnc=" + restoreAnc + ", savedAnc=" + savedAnc + ", gesturesLocked=" + gesturesLocked + ")");
        if (mRunning) {
            if (restoreAnc && savedAnc > 0) {
                mLastSteadyAnc = savedAnc;
                if (savedAnc > 1) {
                    mPrevNonOffAnc = savedAnc;
                }
                if (mState.ancMode != savedAnc) {
                    setAncModeInternal(savedAnc, false);
                }
            }
            if (gesturesLocked && !mState.isHelmetMode) {
                restoreGesturesFromPrefs(prefs, "pre_caseless_");
            }
        }
        notifyStateChanged();
    }

    @Override
    public void onWearStatusUpdate(int leftStatus, int rightStatus, int boxStatus) {
        boolean prevAnyWorn = (isWorn(mState.wearLeft) || isWorn(mState.wearRight));
        boolean prevBothWorn = (isWorn(mState.wearLeft) && isWorn(mState.wearRight));
        boolean prevSingleWorn = (isWorn(mState.wearLeft) ^ isWorn(mState.wearRight));

        if (leftStatus >= 0) mState.wearLeft = leftStatus;
        if (rightStatus >= 0) mState.wearRight = rightStatus;
        if (boxStatus >= 0) mState.wearCase = boxStatus;

        int l = mState.wearLeft;
        int r = mState.wearRight;
        boolean nowSingleWorn = (isWorn(l) ^ isWorn(r));
        boolean nowBothWorn = (isWorn(l) && isWorn(r));
        boolean nowAnyWorn = (isWorn(l) || isWorn(r));
        boolean hasWearData = (l >= 0 || r >= 0);

        if (mState.caselessOffMode) {
            if (isDockedInCase()) {
                cancelPendingCaselessEnter();
                mPendingCaselessAnc = -1;
                if (mState.inCaselessStandby) {
                    exitCaselessStandby(false);
                }
            } else if (nowAnyWorn) {
                cancelPendingCaselessEnter();
                mPendingCaselessAnc = -1;
                if (mState.inCaselessStandby) {
                    exitCaselessStandby(true);
                }
            } else if (hasWearData && !mState.inCaselessStandby) {
                if (prevAnyWorn || mPendingCaselessAnc < 0) {
                    mPendingCaselessAnc = resolveAncToSave();
                }
                scheduleCaselessEnter();
            }
        }

        // Auto-sync hardware parameters to secondary bud when 2nd earbud is worn
        if ((prevSingleWorn || !prevBothWorn) && nowBothWorn) {
            Log.d(TAG, "Wear state transition to BOTH worn -> auto syncing ANC & EQ to 2nd bud");
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (mState.ancMode != 0) {
                    setAncModeInternal(mState.ancMode, false);
                }
                if (mState.eqPreset != 0) {
                    setEqPreset(mState.eqPreset);
                }
                if (mState.dynamicBass) {
                    setDynamicBass(true, mState.dynamicBassLevel);
                }
            }, 350);
        }

        if (mState.smartWearAutoTrans && !mState.inCaselessStandby) {
            if (prevBothWorn && nowSingleWorn) {
                // One earbud taken out: switch remaining earbud to Transparency
                if (mSavedAncBeforeSingleWear == -1) {
                    mSavedAncBeforeSingleWear = mState.ancMode;
                }
                if (mState.ancMode != 2) {
                    Log.d(TAG, "Smart Wear: 1 bud removed, auto switching to Transparency (saved ANC=" + mSavedAncBeforeSingleWear + ")");
                    setAncModeInternal(2, false);
                }
            } else if (nowBothWorn && mSavedAncBeforeSingleWear != -1) {
                // Both earbuds worn again: restore previous ANC mode
                Log.d(TAG, "Smart Wear: both buds worn again, restoring ANC mode=" + mSavedAncBeforeSingleWear);
                setAncModeInternal(mSavedAncBeforeSingleWear, false);
                mSavedAncBeforeSingleWear = -1;
            }
        }

        checkBatteryHealth();
        notifyStateChanged();
    }

    @Override
    public void onCodecUpdate(int codecId, String codecName) {
        mState.codecName = codecName;
        notifyStateChanged();
    }

    @Override
    public void onPromptVolumeUpdate(int volumeLevel) {
        Log.d(TAG, "onPromptVolumeUpdate: " + volumeLevel);
        mState.promptVolume = volumeLevel;
        notifyStateChanged();
    }

    @Override
    public void onFitTestResult(int leftStatus, int rightStatus) {
        Log.d(TAG, "onFitTestResult: left=" + leftStatus + ", right=" + rightStatus);
        mState.fitTestLeft = leftStatus;
        mState.fitTestRight = rightStatus;
        notifyStateChanged();
    }

    @Override
    public void onPersonalAncResult(int result) {
        Log.d(TAG, "onPersonalAncResult: " + result);
        mState.personalAncStatus = (result == 0) ? 1 : 2;
        if (result == 0) {
            mState.personalAncStored = true;
        }
        notifyStateChanged();
    }

    @Override
    public void onPersonalAncAck(int status) {
        Log.d(TAG, "onPersonalAncAck: " + status);
        if (status != 0 && mState.personalAncStatus == 0) {
            mState.personalAncStatus = 2;
            notifyStateChanged();
        }
    }

    @Override
    public void onPersonalAncStoredResult(boolean exists) {
        mState.personalAncStored = exists;
        notifyStateChanged();
    }

    @Override
    public void onAncModeUpdate(int mode) {
        if (mAncRestorePending && getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE).contains("saved_anc_mode")) {
            Log.d(TAG, "onAncModeUpdate(" + mode + ") skipped while saved ANC restore pending");
            return;
        }
        if (!mState.inCaselessStandby) {
            if (mode > 1) {
                mLastSteadyAnc = mode;
                mPrevNonOffAnc = mode;
                mLastAutoOffPushMs = 0L;
            } else if (mode == 1) {
                if (mState.ancMode > 1) {
                    mPrevNonOffAnc = mState.ancMode;
                    mLastAutoOffPushMs = System.currentTimeMillis();
                } else if (mLastSteadyAnc <= 0) {
                    mLastSteadyAnc = 1;
                }
            }
            if (mode > 0 && !mAncRestorePending) {
                getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putInt("saved_anc_mode", mode)
                    .apply();
            }
        }
        mState.ancMode = mode;
        notifyStateChanged();
    }

    @Override
    public void onAncLevelUpdate(int level) {
        if (mAncRestorePending && getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE).contains("saved_anc_level")) {
            return;
        }
        mState.ancLevel = level;
        if (level > 0 && !mAncRestorePending) {
            getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                .edit()
                .putInt("saved_anc_level", level)
                .apply();
        }
        notifyStateChanged();
    }

    @Override
    public void onEqPresetUpdate(int preset) {
        mState.eqPreset = preset;
        notifyStateChanged();
    }

    @Override
    public void onFeatureUpdate(int featureId, int value) {
        SharedPreferences prefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        if (mAncRestorePending) {
            if (featureId == RealmeProtocol.FEAT_WIND_NOISE && prefs.contains("saved_wind_noise")) return;
            if (featureId == RealmeProtocol.FEAT_VOCAL_ENHANCE && prefs.contains("saved_vocal_enhance")) return;
        }
        updateFeatureState(featureId, value);
        if (!mAncRestorePending) {
            if (featureId == RealmeProtocol.FEAT_WIND_NOISE) {
                prefs.edit().putBoolean("saved_wind_noise", value == 1).apply();
            } else if (featureId == RealmeProtocol.FEAT_VOCAL_ENHANCE) {
                prefs.edit().putBoolean("saved_vocal_enhance", value == 1).apply();
            }
        }
        notifyStateChanged();
    }

    @Override
    public void onConnectedDevicesUpdate(List<RealmeProtocol.DeviceInfo> devices) {
        StringBuilder sb = new StringBuilder();
        for (RealmeProtocol.DeviceInfo d : devices) {
            sb.append(d.name).append("[conn=").append(d.isConnected)
              .append(",cur=").append(d.isCurrent).append("] ");
        }
        Log.d(TAG, "onConnectedDevicesUpdate: " + sb.toString());
        mState.devices = new ArrayList<>(devices);
        if (mState.pendingConnectingMac != null) {
            for (RealmeProtocol.DeviceInfo d : devices) {
                if (mState.pendingConnectingMac.equalsIgnoreCase(d.getMacString()) && d.isConnected) {
                    Log.d(TAG, "onConnectedDevicesUpdate: pending connecting device is now connected: " + d.name);
                    mState.pendingConnectingMac = null;
                    mMainHandler.removeCallbacks(mClearConnectingStateRunnable);
                    break;
                }
            }
        }

        // Auto-Connect Shield: intercept and disconnect unauthorized auto-reconnects
        for (RealmeProtocol.DeviceInfo d : devices) {
            if (d.isConnected && d.mac != null) {
                String macUpper = d.getMacString().toUpperCase();
                if (mManualOnlyMacs.contains(macUpper)) {
                    if (mManualConnectBypassMac != null && mManualConnectBypassMac.equals(macUpper)) {
                        Log.d(TAG, "Shield: Device " + d.name + " (" + macUpper + ") connected via manual bypass.");
                    } else {
                        Log.i(TAG, "Shield: Intercepted unauthorized connection from " + d.name + " (" + macUpper + "). Auto-disconnecting...");
                        final String devName = d.name;
                        mMainHandler.post(() -> Toast.makeText(BudsService.this, "Shield: Disconnected " + devName + " (Manual-only)", Toast.LENGTH_SHORT).show());
                        disconnectDevice(d);
                    }
                }
            }
        }

        notifyStateChanged();
    }

    @Override
    public void onPreferredDeviceUpdate(String mac, boolean isAuto) {
        Log.d(TAG, "onPreferredDeviceUpdate: mac=" + mac + ", isAuto=" + isAuto);
        mState.preferredDeviceMac = mac;
        mState.isPreferredAuto = isAuto;
        notifyStateChanged();
    }

    @Override
    public void onAudioRoutingUpdate(List<RealmeProtocol.DeviceInfo> routingDevices) {
        if (routingDevices == null || routingDevices.isEmpty()) return;
        boolean changed = false;
        if (mState.devices != null) {
            List<RealmeProtocol.DeviceInfo> updated = new ArrayList<>();
            for (RealmeProtocol.DeviceInfo existing : mState.devices) {
                RealmeProtocol.DeviceInfo match = null;
                for (RealmeProtocol.DeviceInfo rd : routingDevices) {
                    if (macsEqual(existing.mac, rd.mac)) {
                        match = rd;
                        break;
                    }
                }
                if (match != null) {
                    if (existing.isAudioActive != match.isAudioActive || existing.activeState != match.activeState) {
                        changed = true;
                    }
                    updated.add(new RealmeProtocol.DeviceInfo(
                        existing.name, existing.mac, existing.deviceType, existing.connState, match.activeState, match.isAudioActive
                    ));
                } else {
                    updated.add(existing);
                }
            }
            if (changed) {
                mState.devices = updated;
                notifyStateChanged();
            }
        }
    }

    private boolean macsEqual(byte[] a, byte[] b) {
        if (a == null || b == null || a.length < 6 || b.length < 6) return false;
        for (int i = 0; i < 6; i++) {
            if (a[i] != b[i]) return false;
        }
        return true;
    }

    @Override
    public void onDeviceRoutingChanged() {
        queryConnectedDevices();
    }

    @Override
    public void onFirmwareUpdate(String version) {
        Log.d(TAG, "onFirmwareUpdate: " + version);
        mState.firmwareVersion = version;
        getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("last_known_firmware", version)
            .apply();
        notifyStateChanged();
    }

    @Override
    public void onSpatialTypeUpdate(int type) {
        mState.spatialAudio = (type != 0);
        notifyStateChanged();
    }

    @Override
    public void onAncHoldCycleUpdate(int mask) {
        SharedPreferences prefs = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        if (mAncRestorePending && prefs.contains("saved_anc_cycle")) {
            return;
        }
        mState.ancHoldCycleMask = mask;
        if (mask >= 0 && !mAncRestorePending) {
            prefs.edit().putInt("saved_anc_cycle", mask).apply();
        }
        notifyStateChanged();
    }

    @Override
    public void onKeyFunctionUpdate(int dev, int act, int fn) {
        if (mState.isHelmetMode || mState.inCaselessStandby) {
            // Under Helmet Mode or Caseless Standby, earbuds reporting 0 is expected; do NOT overwrite user preferences
            return;
        }
        SharedPreferences.Editor edit = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE).edit();
        if (dev == 1) { // Left
            if (act == 1) { mState.gestureLeftSingle = fn; edit.putInt("gesture_ls", fn); }
            else if (act == 2) { mState.gestureLeftDouble = fn; edit.putInt("gesture_ld", fn); }
            else if (act == 3) { mState.gestureLeftTriple = fn; edit.putInt("gesture_lt", fn); }
            else if (act == 4) { mState.gestureLeftHold = fn; edit.putInt("gesture_lh", fn); }
        } else if (dev == 2) { // Right
            if (act == 1) { mState.gestureRightSingle = fn; edit.putInt("gesture_rs", fn); }
            else if (act == 2) { mState.gestureRightDouble = fn; edit.putInt("gesture_rd", fn); }
            else if (act == 3) { mState.gestureRightTriple = fn; edit.putInt("gesture_rt", fn); }
            else if (act == 4) { mState.gestureRightHold = fn; edit.putInt("gesture_rh", fn); }
        }
        mState.gestureVersion++;
        edit.apply();
        notifyStateChanged();
    }

    public void queryGestures() {
        sendCmd(RealmeProtocol.OP_KEY_FUNCTION_QUERY, 0x01, new byte[0]);
    }

    public void queryAncState() {
        sendCmd(RealmeProtocol.OP_ANC_STATE, 0x01, new byte[]{0x02, 0x01});
    }

    public void queryEqState() {
        sendCmd(RealmeProtocol.OP_EQ_STATE, 0x01, new byte[0]);
    }

    @Override
    public void onRawPacket(String direction, String hex) {
        logPacket(direction, hex);
    }

    // ------------------------------------------------------------------------
    // Notifications & System Receivers
    // ------------------------------------------------------------------------

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "AirBuds Status",
                NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Real-time battery and ANC status");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent tapIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0));

        String l = mState.batteryLeft >= 0 ? mState.batteryLeft + "%" : "--";
        String r = mState.batteryRight >= 0 ? mState.batteryRight + "%" : "--";
        String c = mState.batteryCase >= 0 ? mState.batteryCase + "%" : "--";
        String contentText = "L: " + l + "  Case: " + c + "  R: " + r;

        boolean isConnected = (mState.connState == BudsState.ConnState.CONNECTED);

        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID);
        builder.setContentTitle("realme Buds Air 8")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_notif_earbuds)
            .setContentIntent(pi)
            .setOngoing(isConnected);

        try {
            RemoteViews views = new RemoteViews(getPackageName(), R.layout.notification_buds_compact);

            views.setTextViewText(R.id.notif_tv_left, l);
            views.setViewVisibility(R.id.notif_iv_charge_left, mState.chargingLeft ? View.VISIBLE : View.GONE);
            views.setTextViewText(R.id.notif_tv_case, c);
            views.setViewVisibility(R.id.notif_iv_charge_case, mState.chargingCase ? View.VISIBLE : View.GONE);
            views.setTextViewText(R.id.notif_tv_right, r);
            views.setViewVisibility(R.id.notif_iv_charge_right, mState.chargingRight ? View.VISIBLE : View.GONE);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setCustomContentView(views);
                builder.setCustomBigContentView(views);
                builder.setStyle(new Notification.DecoratedCustomViewStyle());
            }
        } catch (Exception e) {
            Log.w(TAG, "Error applying custom RemoteViews to notification", e);
        }

        return builder.build();
    }

    private void performUpdateNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            if (mShowNotification && mState.connState == BudsState.ConnState.CONNECTED) {
                if (!mIsForeground) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(NOTIF_ID, buildNotification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
                    } else {
                        startForeground(NOTIF_ID, buildNotification());
                    }
                    mIsForeground = true;
                } else {
                    nm.notify(NOTIF_ID, buildNotification());
                }
            } else {
                if (mIsForeground) {
                    stopForeground(STOP_FOREGROUND_REMOVE);
                    mIsForeground = false;
                } else {
                    nm.cancel(NOTIF_ID);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Error updating notification", e);
        }
    }

    private void updateNotification() {
        long now = System.currentTimeMillis();
        long diff = now - mLastNotifUpdate;
        if (diff >= 500) {
            mLastNotifUpdate = now;
            mMainHandler.removeCallbacks(mThrottledNotifRunnable);
            performUpdateNotification();
        } else {
            mMainHandler.removeCallbacks(mThrottledNotifRunnable);
            mMainHandler.postDelayed(mThrottledNotifRunnable, 500 - diff);
        }
    }

    private final BroadcastReceiver mBtReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            BluetoothDevice dev;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
            } else {
                dev = getDeviceExtraCompat(intent);
            }
            if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)) {
                if (dev != null && dev.getName() != null && dev.getName().toLowerCase().contains("air8")) {
                    logPacket("SYS", "Earbuds connected to Android system! Auto-connecting SPP...");
                    connectToEarbuds();
                }
            } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
                if (dev != null && dev.getName() != null && dev.getName().toLowerCase().contains("air8")) {
                    logPacket("SYS", "Earbuds disconnected from Android system.");
                    onDisconnected();
                }
            } else if (BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED.equals(action)) {
                int state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothA2dp.STATE_NOT_PLAYING);
                boolean isPlaying = (state == BluetoothA2dp.STATE_PLAYING);
                Log.d(TAG, "A2DP playing state changed: isPlaying=" + isPlaying + " (" + state + ")");
                if (mState.isLocalA2dpPlaying != isPlaying) {
                    mState.isLocalA2dpPlaying = isPlaying;
                    notifyStateChanged();
                }
            }
        }

        @SuppressWarnings("deprecation")
        private BluetoothDevice getDeviceExtraCompat(Intent intent) {
            return intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        }
    };

    // ------------------------------------------------------------------------
    // BLE Fast Pair Case Battery Scanner
    // ------------------------------------------------------------------------

    private final ScanCallback mBleScanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            if (result == null) return;
            ScanRecord record = result.getScanRecord();
            if (record == null) return;
            byte[] serviceData = record.getServiceData(FAST_PAIR_SERVICE_UUID);
            if (serviceData != null) {
                parseFastPairBattery(serviceData);
            }
        }

        @Override
        public void onBatchScanResults(List<ScanResult> results) {
            if (results != null) {
                for (ScanResult r : results) {
                    onScanResult(0, r);
                }
            }
        }

        @Override
        public void onScanFailed(int errorCode) {
            Log.w(TAG, "BLE Fast Pair scan failed with code: " + errorCode);
            mIsScanning = false;
        }
    };

    public void startBleFastPairScanner() {
        if (mIsScanning) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "BLUETOOTH_SCAN permission not granted; skipping BLE case scan");
                return;
            }
        }
        try {
            BluetoothManager bm = getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
            if (adapter == null || !adapter.isEnabled()) return;

            mBleScanner = adapter.getBluetoothLeScanner();
            if (mBleScanner == null) return;

            List<ScanFilter> filters = new ArrayList<>();
            filters.add(new ScanFilter.Builder()
                .setServiceData(FAST_PAIR_SERVICE_UUID, null)
                .build());

            ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
                .setReportDelay(0)
                .build();

            mBleScanner.startScan(filters, settings, mBleScanCallback);
            mIsScanning = true;
            Log.d(TAG, "BLE Fast Pair scanner started (service UUID 0xFE2C)");
        } catch (Exception e) {
            Log.e(TAG, "Failed to start BLE Fast Pair scanner", e);
        }
    }

    public void stopBleFastPairScanner() {
        if (!mIsScanning || mBleScanner == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                mIsScanning = false;
                return;
            }
        }
        try {
            mBleScanner.stopScan(mBleScanCallback);
        } catch (Exception ignored) {}
        mIsScanning = false;
        Log.d(TAG, "BLE Fast Pair scanner stopped");
    }

    private void parseFastPairBattery(byte[] serviceData) {
        if (serviceData == null || serviceData.length < 4) return;
        for (int i = 0; i < serviceData.length - 3; i++) {
            int hdr = serviceData[i] & 0xFF;
            int length = (hdr >> 4) & 0x0F;
            int uiType = hdr & 0x0F;
            if (length == 3 && (uiType == 0x03 || uiType == 0x04)) {
                int leftRaw = serviceData[i + 1] & 0xFF;
                int rightRaw = serviceData[i + 2] & 0xFF;
                int caseRaw = serviceData[i + 3] & 0xFF;

                boolean changed = false;
                int lVal = leftRaw & 0x7F;
                if (lVal <= 100) {
                    if (mState.batteryLeft != lVal) {
                        mState.batteryLeft = lVal;
                        changed = true;
                    }
                    boolean chg = (leftRaw & 0x80) != 0;
                    if (mState.chargingLeft != chg) {
                        mState.chargingLeft = chg;
                        changed = true;
                    }
                }

                int rVal = rightRaw & 0x7F;
                if (rVal <= 100) {
                    if (mState.batteryRight != rVal) {
                        mState.batteryRight = rVal;
                        changed = true;
                    }
                    boolean chg = (rightRaw & 0x80) != 0;
                    if (mState.chargingRight != chg) {
                        mState.chargingRight = chg;
                        changed = true;
                    }
                }

                int cVal = caseRaw & 0x7F;
                if (cVal <= 100) {
                    if (mState.batteryCase != cVal) {
                        mState.batteryCase = cVal;
                        changed = true;
                    }
                    boolean chg = (caseRaw & 0x80) != 0;
                    if (mState.chargingCase != chg) {
                        mState.chargingCase = chg;
                        changed = true;
                    }
                }

                if (changed) {
                    logPacket("BLE_ADV", "FastPair battery: L=" + mState.batteryLeft + "% (" + (mState.chargingLeft ? "⚡" : "") + ") "
                        + "R=" + mState.batteryRight + "% (" + (mState.chargingRight ? "⚡" : "") + ") "
                        + "Case=" + mState.batteryCase + "% (" + (mState.chargingCase ? "⚡" : "") + ")");
                    notifyStateChanged();
                }
                break;
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopDeviceQueryLoop();
        cancelPendingCaselessEnter();
        mMainHandler.removeCallbacks(mThrottledNotifRunnable);
        if (mIsForeground) {
            try {
                stopForeground(STOP_FOREGROUND_REMOVE);
                mIsForeground = false;
            } catch (Exception ignored) {}
        }
        stopBleFastPairScanner();
        try {
            unregisterReceiver(mBtReceiver);
        } catch (Exception ignored) {}
        disconnectInternal();
    }
}
