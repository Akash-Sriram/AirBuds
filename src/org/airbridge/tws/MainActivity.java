package org.airbridge.tws;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.bluetooth.BluetoothAdapter;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity implements BudsState.Listener {

    private static final int FORM_MAIN = 0;
    private static final int FORM_SOUND = 1;
    private static final int FORM_DEVICES = 2;
    private static final int FORM_GESTURES = 3;
    private static final int FORM_SETTINGS = 4;

    private int mCurrentForm = FORM_MAIN;

    // Bound Service Reference
    private BudsService mService;
    private boolean mBound = false;

    private final Handler mUiHandler = new Handler(Looper.getMainLooper());

    // UI Views
    private TextView tvDeviceName;
    private TextView tvStatus;
    private TextView tvBatteryLeft;
    private ImageView ivChargeLeft;
    private TextView tvBatteryRight;
    private ImageView ivChargeRight;
    private TextView tvBatteryCase;
    private ImageView ivChargeCase;
    private TextView tvUsageBadge;

    private LinearLayout llAncBtnCancel;
    private FrameLayout flAncCircleOn;
    private ImageView ivAncIconOn;
    private TextView tvAncLabelOn;

    private LinearLayout llAncBtnOff;
    private FrameLayout flAncCircleOff;
    private ImageView ivAncIconOff;
    private TextView tvAncLabelOff;

    private LinearLayout llAncBtnTrans;
    private FrameLayout flAncCircleTrans;
    private ImageView ivAncIconTrans;
    private TextView tvAncLabelTrans;

    private View rowAncLevel;
    private TextView tvAncLevelVal;
    private LinearLayout llAncNoiseOptions;
    private LinearLayout llAncTransOptions;

    private CheckBox cbCycleAnc;
    private CheckBox cbCycleTrans;
    private CheckBox cbCycleOff;

    private Spinner spLeftSingle;
    private Spinner spLeftDouble;
    private Spinner spLeftTriple;
    private Spinner spLeftHold;
    private Spinner spRightSingle;
    private Spinner spRightDouble;
    private Spinner spRightTriple;
    private Spinner spRightHold;
    private Button btnApplyTouch;
    private boolean mUpdatingSpinnersFromState = false;
    private boolean mGesturesInitialized = false;
    private boolean mLastHelmetMode = false;
    private boolean mLastCaselessStandby = false;
    private int mLastRenderedGestureVersion = -1;

    private Switch swHelmetMode;
    private Switch swHelmetModeGestures;

    private Switch swMultiDevice;
    private View btnRefreshDevices;
    private LinearLayout llDeviceList;

    private Switch swGameMode;
    private Switch swAutoAnswer;
    private Switch swInEar;
    private Switch swDynamicBass;
    private Switch swSpatialAudio;
    private TextView tvSpatialModeLabel;
    private Switch swWindNoise;
    private Switch swVocalEnhance;
    private Switch swHiRes;
    private Switch swGoldenSound;
    private Button btnCalibrateGoldenSound;
    private View rowGoldenSound;
    private AlertDialog mGoldenHearingDialog;
    private Switch swShowNotification;
    private Switch swSuppressGoogle;
    private TextView tvSuppressGoogleDesc;
    private Switch swSmartWearTrans;
    private Switch swCaselessOffMode;
    private View rowPromptVolume;
    private TextView tvPromptVolVal;
    private Button btnReconnect;
    private Button btnResync;

    private TextView tvHeroCodec;
    private TextView tvLeftWearStatus;
    private TextView tvCaseWearStatus;
    private TextView tvRightWearStatus;
    private Button btnRingBuds;
    private boolean mIsRinging = false;

    private Button btnFitTest;
    private AlertDialog mFitTestDialog;
    private TextView tvFitTestLeft;
    private TextView tvFitTestRight;
    private TextView tvFitTestStatus;
    private Button btnFitTestAct;
    private boolean mFitTestRunning = false;

    private LinearLayout llBatteryHealthBanner;
    private TextView tvBatteryHealthStatus;
    private Button btnPersonalAnc;
    private TextView tvPersonalAncBadge;
    private AlertDialog mPersonalAncDialog;
    private TextView tvPersonalAncStatus;
    private Button btnPersonalAncAct;
    private boolean mPersonalAncRunning = false;

    private Switch swHighVolumeBoost;
    private View rowAutoPowerOff;
    private TextView tvAutoPowerOffVal;
    private View btnFactoryReset;

    private LinearLayout llCustomEqPanel;
    private EqGraphView mEqGraphView;
    private Button btnApplyCustomEq;
    private Button btnResetCustomEq;

    private LinearLayout llDynamicSliders;
    private SeekBar sbDynLow;
    private SeekBar sbDynMed;
    private SeekBar sbDynHigh;
    private TextView tvDynLowVal;
    private TextView tvDynMedVal;
    private TextView tvDynHighVal;

    private LinearLayout llFormMain;
    private LinearLayout llFormSound;
    private LinearLayout llFormDevices;
    private LinearLayout llFormGestures;

    private View cardNavSound;
    private View cardNavDevices;
    private View cardNavGestures;

    private View btnBackSound;
    private View btnBackDevices;
    private View btnBackGestures;

    private TextView tvDeviceNavSubtitle;
    private View rowOpenEqMode;
    private TextView tvSoundEqSubtitle;

    private View rowEqSerenade;
    private View rowEqOriginal;
    private View rowEqClearBass;
    private View rowEqDeepBass;
    private View rowEqCustom1;

    private ImageView ivRadioSerenade;
    private ImageView ivRadioOriginal;
    private ImageView ivRadioClearBass;
    private ImageView ivRadioDeepBass;
    private ImageView ivRadioCustom1;

    private TextView tvInfoFirmware;
    private TextView tvInfoHardware;

    // Collapsible Sections
    private View llHeaderNoiseControl;
    private View llBodyNoiseControl;
    private ImageView ivChevronNoiseControl;
    private TextView tvHeaderNoiseSummary;

    private View llHeaderSmartFeatures;
    private View llBodySmartFeatures;
    private ImageView ivChevronSmartFeatures;
    private TextView tvHeaderSmartSummary;

    // Quick Access Card
    private View btnQuickManageDevices;
    private LinearLayout llQuickDevicesChips;
    private View btnQuickRideMode;
    private ImageView ivQuickRideIcon;
    private TextView tvQuickRideTitle;
    private TextView tvQuickRideSubtitle;
    private Switch swQuickRideMode;

    // Settings Navigation & Form
    private View cardNavSettings;
    private View btnBackSettings;
    private LinearLayout llFormSettings;

    public static class GestureOption {
        public final int id;
        public final String name;

        public GestureOption(int id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private final List<GestureOption> mGestureOptions = new ArrayList<>();

    // ------------------------------------------------------------------------
    // Service Connection
    // ------------------------------------------------------------------------

    private final ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            BudsService.LocalBinder binder = (BudsService.LocalBinder) service;
            mService = binder.getService();
            mBound = true;
            mService.addListener(MainActivity.this);
            if (mCurrentForm == FORM_DEVICES) {
                mService.startDeviceQueryLoop();
            }
            renderState(mService.getState());
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mService = null;
            mBound = false;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        adjustWindowInsets();
        initViews();
        setupGestureOptions();
        setupListeners();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                () -> {
                    if (mCurrentForm != FORM_MAIN) {
                        showForm(FORM_MAIN);
                    } else {
                        finish();
                    }
                }
            );
        }

        checkPermissionsAndStartService();
    }

    private void checkPermissionsAndStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            List<String> perms = new ArrayList<>();
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.BLUETOOTH_CONNECT);
            }
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.BLUETOOTH_SCAN);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    perms.add(Manifest.permission.POST_NOTIFICATIONS);
                }
            }
            if (!perms.isEmpty()) {
                requestPermissions(perms.toArray(new String[0]), 101);
                return;
            }
        }
        startAndBindService();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        startAndBindService();
    }

    private void startAndBindService() {
        Intent intent = new Intent(this, BudsService.class);
        startService(intent);
        bindService(intent, mConnection, Context.BIND_AUTO_CREATE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateNotificationListenerUi();
        if (mBound && mService != null) {
            if (mService.getState().connState != BudsState.ConnState.CONNECTED && mService.hasBondedBuds()) {
                mService.reconnect();
            }
            if (mCurrentForm == FORM_DEVICES) {
                mService.startDeviceQueryLoop();
            }
            renderState(mService.getState());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mService != null) {
            mService.stopDeviceQueryLoop();
        }
    }

    private void updateNotificationListenerUi() {
        if (swSuppressGoogle == null) return;
        boolean granted = AirBudsNotificationListener.isPermissionGranted(this);
        boolean prefEnabled = getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
            .getBoolean("pref_suppress_google", true);
        swSuppressGoogle.setChecked(granted && prefEnabled);
        if (tvSuppressGoogleDesc != null) {
            if (!granted) {
                tvSuppressGoogleDesc.setText("Tap to grant Notification Access in Android Settings");
                tvSuppressGoogleDesc.setTextColor(getColor(R.color.primary));
            } else {
                tvSuppressGoogleDesc.setText("Active • Automatically suppresses Google Fast Pair popups");
                tvSuppressGoogleDesc.setTextColor(getColor(R.color.text_dim));
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mBound && mService != null) {
            mService.removeListener(this);
            unbindService(mConnection);
            mBound = false;
            mService = null;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (mCurrentForm != FORM_MAIN) {
            showForm(FORM_MAIN);
        } else {
            super.onBackPressed();
        }
    }

    public void showForm(int formId) {
        mCurrentForm = formId;
        if (llFormMain != null) llFormMain.setVisibility(formId == FORM_MAIN ? View.VISIBLE : View.GONE);
        if (llFormSound != null) llFormSound.setVisibility(formId == FORM_SOUND ? View.VISIBLE : View.GONE);
        if (llFormDevices != null) llFormDevices.setVisibility(formId == FORM_DEVICES ? View.VISIBLE : View.GONE);
        if (llFormGestures != null) llFormGestures.setVisibility(formId == FORM_GESTURES ? View.VISIBLE : View.GONE);
        if (llFormSettings != null) llFormSettings.setVisibility(formId == FORM_SETTINGS ? View.VISIBLE : View.GONE);
        if (formId == FORM_DEVICES && mService != null) {
            renderDeviceList(mService.getState().devices);
            mService.startDeviceQueryLoop();
        } else if (mService != null) {
            mService.stopDeviceQueryLoop();
        }
        if (formId == FORM_GESTURES && mService != null) {
            updateGestureSpinnersFromState(mService.getState());
            mService.queryGestures();
        }
        if (formId == FORM_SOUND && mService != null) {
            mService.queryAncState();
            mService.queryEqState();
        }

        ScrollView rootScroll = findViewById(R.id.root_scroll);
        if (rootScroll != null) {
            rootScroll.smoothScrollTo(0, 0);
        }
    }

    @SuppressWarnings("deprecation")
    private void adjustWindowInsets() {
        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int appearance = isNight ? 0 : (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                controller.setSystemBarsAppearance(appearance, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (!isNight) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            decor.setSystemUiVisibility(flags);
        }

        View root = findViewById(R.id.root_scroll);
        if (root != null) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                int top = 0;
                int bottom = 0;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    android.graphics.Insets insetsBars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    top = insetsBars.top;
                    bottom = insetsBars.bottom;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        DisplayCutout cutout = insets.getDisplayCutout();
                        if (cutout != null) {
                            top = Math.max(top, cutout.getSafeInsetTop());
                        }
                    }
                }
                float density = getResources().getDisplayMetrics().density;
                int padH = (int) (16 * density);
                int padTop = top + (int) (4 * density);
                int padB = bottom + (int) (8 * density);
                v.setPadding(padH, padTop, padH, padB);
                return insets;
            });
        }
    }

    private void initViews() {
        tvDeviceName = findViewById(R.id.tv_device_name);
        tvStatus = findViewById(R.id.tv_status);
        tvHeroCodec = findViewById(R.id.tv_hero_codec);
        tvBatteryLeft = findViewById(R.id.tv_battery_left);
        ivChargeLeft = findViewById(R.id.iv_charge_left);
        tvLeftWearStatus = findViewById(R.id.tv_left_wear_status);
        tvBatteryRight = findViewById(R.id.tv_battery_right);
        ivChargeRight = findViewById(R.id.iv_charge_right);
        tvRightWearStatus = findViewById(R.id.tv_right_wear_status);
        tvBatteryCase = findViewById(R.id.tv_battery_case);
        ivChargeCase = findViewById(R.id.iv_charge_case);
        tvCaseWearStatus = findViewById(R.id.tv_case_wear_status);
        btnRingBuds = findViewById(R.id.btn_ring_buds);
        swGoldenSound = findViewById(R.id.sw_golden_sound);
        btnCalibrateGoldenSound = findViewById(R.id.btn_calibrate_golden_sound);
        rowGoldenSound = findViewById(R.id.row_golden_sound);
        btnFitTest = findViewById(R.id.btn_fit_test);
        btnPersonalAnc = findViewById(R.id.btn_personal_anc);
        tvPersonalAncBadge = findViewById(R.id.tv_personal_anc_badge);
        llBatteryHealthBanner = findViewById(R.id.ll_battery_health_banner);
        tvBatteryHealthStatus = findViewById(R.id.tv_battery_health_status);

        llAncBtnCancel = findViewById(R.id.ll_anc_btn_cancel);
        flAncCircleOn = findViewById(R.id.fl_anc_circle_on);
        ivAncIconOn = findViewById(R.id.iv_anc_icon_on);
        tvAncLabelOn = findViewById(R.id.tv_anc_label_on);

        llAncBtnOff = findViewById(R.id.ll_anc_btn_off);
        flAncCircleOff = findViewById(R.id.fl_anc_circle_off);
        ivAncIconOff = findViewById(R.id.iv_anc_icon_off);
        tvAncLabelOff = findViewById(R.id.tv_anc_label_off);

        llAncBtnTrans = findViewById(R.id.ll_anc_btn_trans);
        flAncCircleTrans = findViewById(R.id.fl_anc_circle_trans);
        ivAncIconTrans = findViewById(R.id.iv_anc_icon_trans);
        tvAncLabelTrans = findViewById(R.id.tv_anc_label_trans);

        rowAncLevel = findViewById(R.id.row_anc_level);
        tvAncLevelVal = findViewById(R.id.tv_anc_level_val);
        llAncNoiseOptions = findViewById(R.id.ll_anc_noise_options);
        llAncTransOptions = findViewById(R.id.ll_anc_trans_options);

        spLeftSingle = findViewById(R.id.sp_left_single);
        spLeftDouble = findViewById(R.id.sp_left_double);
        spLeftTriple = findViewById(R.id.sp_left_triple);
        spLeftHold = findViewById(R.id.sp_left_hold);
        spRightSingle = findViewById(R.id.sp_right_single);
        spRightDouble = findViewById(R.id.sp_right_double);
        spRightTriple = findViewById(R.id.sp_right_triple);
        spRightHold = findViewById(R.id.sp_right_hold);
        btnApplyTouch = findViewById(R.id.btn_apply_touch);

        swMultiDevice = findViewById(R.id.sw_multi_device);
        btnRefreshDevices = findViewById(R.id.btn_refresh_devices);
        llDeviceList = findViewById(R.id.ll_device_list);

        swGameMode = findViewById(R.id.sw_game_mode);
        swInEar = findViewById(R.id.sw_in_ear);
        swSmartWearTrans = findViewById(R.id.sw_smart_wear_trans);
        swCaselessOffMode = findViewById(R.id.sw_caseless_off_mode);
        rowPromptVolume = findViewById(R.id.row_prompt_volume);
        tvPromptVolVal = findViewById(R.id.tv_prompt_vol_val);
        rowAutoPowerOff = findViewById(R.id.row_auto_power_off);
        tvAutoPowerOffVal = findViewById(R.id.tv_auto_power_off_val);
        btnFactoryReset = findViewById(R.id.btn_factory_reset);
        swHelmetMode = findViewById(R.id.sw_helmet_mode);
        swHelmetModeGestures = findViewById(R.id.sw_helmet_mode_gestures);
        swWindNoise = findViewById(R.id.sw_wind_noise);
        swVocalEnhance = findViewById(R.id.sw_vocal_enhance);
        swShowNotification = findViewById(R.id.sw_show_notification);
        swSuppressGoogle = findViewById(R.id.sw_suppress_google);
        tvSuppressGoogleDesc = findViewById(R.id.tv_suppress_google_desc);
        updateNotificationListenerUi();
        btnReconnect = findViewById(R.id.btn_reconnect);
        btnResync = findViewById(R.id.btn_resync);
        llFormMain = findViewById(R.id.ll_form_main);
        llFormSound = findViewById(R.id.ll_form_sound);
        llFormDevices = findViewById(R.id.ll_form_devices);
        llFormGestures = findViewById(R.id.ll_form_gestures);
        llFormSettings = findViewById(R.id.ll_form_settings);
        tvInfoFirmware = findViewById(R.id.tv_info_firmware);
        tvInfoHardware = findViewById(R.id.tv_info_hardware);
        TextView tvInfoAppVersion = findViewById(R.id.tv_info_app_version);
        if (tvInfoAppVersion != null) {
            try {
                String verName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                tvInfoAppVersion.setText("v" + verName + " (Production)");
            } catch (Exception ignored) {}
        }

        View btnCheckUpdate = findViewById(R.id.btn_check_update);
        if (btnCheckUpdate != null) {
            btnCheckUpdate.setOnClickListener(v -> AppUpdater.checkForUpdate(MainActivity.this, true));
        }
        View btnCheckUpdateAction = findViewById(R.id.btn_check_update_action);
        if (btnCheckUpdateAction != null) {
            btnCheckUpdateAction.setOnClickListener(v -> AppUpdater.checkForUpdate(MainActivity.this, true));
        }

        // Silent check for releases after UI settles
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!isFinishing()) {
                AppUpdater.checkForUpdate(MainActivity.this, false);
            }
        }, 3500);

        cardNavSound = findViewById(R.id.card_nav_sound);
        cardNavDevices = findViewById(R.id.card_nav_devices);
        cardNavGestures = findViewById(R.id.card_nav_gestures);
        cardNavSettings = findViewById(R.id.card_nav_settings);

        btnBackSound = findViewById(R.id.btn_back_sound);
        btnBackDevices = findViewById(R.id.btn_back_devices);
        btnBackGestures = findViewById(R.id.btn_back_gestures);
        btnBackSettings = findViewById(R.id.btn_back_settings);

        tvDeviceNavSubtitle = findViewById(R.id.tv_device_nav_subtitle);
        rowOpenEqMode = findViewById(R.id.row_open_eq_mode);
        tvSoundEqSubtitle = findViewById(R.id.tv_sound_eq_subtitle);

        rowEqSerenade = findViewById(R.id.row_eq_serenade);
        rowEqOriginal = findViewById(R.id.row_eq_original);
        rowEqClearBass = findViewById(R.id.row_eq_clear_bass);
        rowEqDeepBass = findViewById(R.id.row_eq_deep_bass);
        rowEqCustom1 = findViewById(R.id.row_open_eq_mode);

        ivRadioSerenade = findViewById(R.id.iv_radio_serenade);
        ivRadioOriginal = findViewById(R.id.iv_radio_original);
        ivRadioClearBass = findViewById(R.id.iv_radio_clear_bass);
        ivRadioDeepBass = findViewById(R.id.iv_radio_deep_bass);
        ivRadioCustom1 = findViewById(R.id.iv_radio_custom1);

        swSpatialAudio = findViewById(R.id.sw_spatial_audio);
        swDynamicBass = findViewById(R.id.sw_dynamic_bass);
        swHiRes = findViewById(R.id.sw_hi_res);
        swHighVolumeBoost = findViewById(R.id.sw_high_volume_boost);

        llDynamicSliders = findViewById(R.id.ll_dynamic_sliders);
        sbDynLow = findViewById(R.id.sb_dyn_low);
        sbDynMed = findViewById(R.id.sb_dyn_med);
        sbDynHigh = findViewById(R.id.sb_dyn_high);
        tvDynLowVal = findViewById(R.id.tv_dyn_low_val);
        tvDynMedVal = findViewById(R.id.tv_dyn_med_val);
        tvDynHighVal = findViewById(R.id.tv_dyn_high_val);

        swAutoAnswer = findViewById(R.id.sw_auto_answer);
        tvSpatialModeLabel = findViewById(R.id.tv_spatial_mode_label);

        llCustomEqPanel = findViewById(R.id.ll_custom_eq_panel);
        mEqGraphView = findViewById(R.id.sound_eq_graph);

        btnApplyCustomEq = findViewById(R.id.btn_apply_custom_eq);
        btnResetCustomEq = findViewById(R.id.btn_reset_custom_eq);

        cbCycleAnc = findViewById(R.id.cb_cycle_anc);
        cbCycleTrans = findViewById(R.id.cb_cycle_trans);
        cbCycleOff = findViewById(R.id.cb_cycle_off);

        // Collapsible Cards
        llHeaderNoiseControl = findViewById(R.id.ll_header_noise_control);
        llBodyNoiseControl = findViewById(R.id.ll_body_noise_control);
        ivChevronNoiseControl = findViewById(R.id.iv_chevron_noise_control);
        tvHeaderNoiseSummary = findViewById(R.id.tv_header_noise_summary);

        llHeaderSmartFeatures = findViewById(R.id.ll_header_smart_features);
        llBodySmartFeatures = findViewById(R.id.ll_body_smart_features);
        ivChevronSmartFeatures = findViewById(R.id.iv_chevron_smart_features);
        tvHeaderSmartSummary = findViewById(R.id.tv_header_smart_summary);

        SharedPreferences sp = getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE);
        boolean noiseCollapsed = sp.getBoolean("pref_collapse_noise_control", true);
        setSectionExpanded(llBodyNoiseControl, ivChevronNoiseControl, !noiseCollapsed);

        boolean smartCollapsed = sp.getBoolean("pref_collapse_smart_features", true);
        setSectionExpanded(llBodySmartFeatures, ivChevronSmartFeatures, !smartCollapsed);

        // Quick Access Card
        btnQuickManageDevices = findViewById(R.id.btn_quick_manage_devices);
        llQuickDevicesChips = findViewById(R.id.ll_quick_devices_chips);
        btnQuickRideMode = findViewById(R.id.btn_quick_ride_mode);
        ivQuickRideIcon = findViewById(R.id.iv_quick_ride_icon);
        tvQuickRideTitle = findViewById(R.id.tv_quick_ride_title);
        tvQuickRideSubtitle = findViewById(R.id.tv_quick_ride_subtitle);
        swQuickRideMode = findViewById(R.id.sw_quick_ride_mode);

        updateAncUi(8);
    }

    private ArrayAdapter<GestureOption> createGestureAdapter() {
        ArrayAdapter<GestureOption> adapter = new ArrayAdapter<>(
                this,
                R.layout.item_gesture_spinner,
                new ArrayList<>(mGestureOptions)
        );
        adapter.setDropDownViewResource(R.layout.item_gesture_dropdown);
        return adapter;
    }

    private void setupGestureOptions() {
        mGestureOptions.clear();
        mGestureOptions.add(new GestureOption(1, "Play / Pause"));
        mGestureOptions.add(new GestureOption(6, "Next Track"));
        mGestureOptions.add(new GestureOption(5, "Previous Track"));
        mGestureOptions.add(new GestureOption(8, "Noise Control (ANC)"));
        mGestureOptions.add(new GestureOption(3, "Voice Assistant"));
        mGestureOptions.add(new GestureOption(13, "Switch Device"));
        mGestureOptions.add(new GestureOption(17, "Game Mode"));
        mGestureOptions.add(new GestureOption(0, "None (Disabled)"));

        if (spLeftSingle != null) spLeftSingle.setAdapter(createGestureAdapter());
        spLeftDouble.setAdapter(createGestureAdapter());
        spLeftTriple.setAdapter(createGestureAdapter());
        if (spLeftHold != null) spLeftHold.setAdapter(createGestureAdapter());
        if (spRightSingle != null) spRightSingle.setAdapter(createGestureAdapter());
        spRightDouble.setAdapter(createGestureAdapter());
        spRightTriple.setAdapter(createGestureAdapter());
        if (spRightHold != null) spRightHold.setAdapter(createGestureAdapter());

        setupGestureSpinnerListeners();
    }

    private interface GestureSelectCallback {
        void onSelected(GestureOption opt);
    }

    private class SimpleSpinnerListener implements AdapterView.OnItemSelectedListener {
        private final GestureSelectCallback callback;
        private int lastPosition = -1;

        SimpleSpinnerListener(GestureSelectCallback callback) {
            this.callback = callback;
        }

        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            if (mUpdatingSpinnersFromState) return;
            if (position == lastPosition) return;
            lastPosition = position;
            GestureOption opt = (GestureOption) parent.getItemAtPosition(position);
            if (opt != null) {
                callback.onSelected(opt);
            }
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {}
    }

    private void setupGestureSpinnerListeners() {
        if (spLeftSingle != null) {
            spLeftSingle.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
                if (mService != null) mService.setGesture(1, 1, opt.id);
            }));
        }
        spLeftDouble.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
            if (mService != null) mService.setGesture(1, 2, opt.id);
        }));
        spLeftTriple.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
            if (mService != null) mService.setGesture(1, 3, opt.id);
        }));
        if (spLeftHold != null) {
            spLeftHold.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
                if (mService != null) mService.setGesture(1, 4, opt.id);
            }));
        }
        if (spRightSingle != null) {
            spRightSingle.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
                if (mService != null) mService.setGesture(2, 1, opt.id);
            }));
        }
        spRightDouble.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
            if (mService != null) mService.setGesture(2, 2, opt.id);
        }));
        spRightTriple.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
            if (mService != null) mService.setGesture(2, 3, opt.id);
        }));
        if (spRightHold != null) {
            spRightHold.setOnItemSelectedListener(new SimpleSpinnerListener((opt) -> {
                if (mService != null) mService.setGesture(2, 4, opt.id);
            }));
        }
    }

    private void setupListeners() {
        if (btnReconnect != null) btnReconnect.setOnClickListener(v -> {
            if (mService != null) {
                if (!mService.hasBondedBuds() || "No Buds Found".equals(mService.getState().statusText)) {
                    showPairingHelperDialog();
                } else {
                    mService.reconnect();
                }
            }
        });

        if (btnResync != null) btnResync.setOnClickListener(v -> {
            if (mService != null && mService.getState().connState == BudsState.ConnState.CONNECTED) {
                mService.resyncBuds();
                Toast.makeText(this, "Re-syncing audio & earbuds settings...", Toast.LENGTH_SHORT).show();
            }
        });


        // Form Navigation
        if (cardNavSound != null) cardNavSound.setOnClickListener(v -> showForm(FORM_SOUND));
        if (cardNavDevices != null) cardNavDevices.setOnClickListener(v -> {
            showForm(FORM_DEVICES);
            if (mService != null) mService.queryConnectedDevices();
        });
        if (cardNavGestures != null) cardNavGestures.setOnClickListener(v -> showForm(FORM_GESTURES));
        if (cardNavSettings != null) cardNavSettings.setOnClickListener(v -> showForm(FORM_SETTINGS));

        View.OnClickListener backToMain = v -> showForm(FORM_MAIN);
        if (btnBackSound != null) btnBackSound.setOnClickListener(backToMain);
        if (btnBackDevices != null) btnBackDevices.setOnClickListener(backToMain);
        if (btnBackGestures != null) btnBackGestures.setOnClickListener(backToMain);
        if (btnBackSettings != null) btnBackSettings.setOnClickListener(backToMain);

        // Collapsible Section Listeners
        if (llHeaderNoiseControl != null) {
            llHeaderNoiseControl.setOnClickListener(v -> {
                boolean isExpanded = (llBodyNoiseControl != null && llBodyNoiseControl.getVisibility() == View.VISIBLE);
                boolean newExpanded = !isExpanded;
                setSectionExpanded(llBodyNoiseControl, ivChevronNoiseControl, newExpanded);
                getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("pref_collapse_noise_control", !newExpanded)
                    .apply();
            });
        }

        if (llHeaderSmartFeatures != null) {
            llHeaderSmartFeatures.setOnClickListener(v -> {
                boolean isExpanded = (llBodySmartFeatures != null && llBodySmartFeatures.getVisibility() == View.VISIBLE);
                boolean newExpanded = !isExpanded;
                setSectionExpanded(llBodySmartFeatures, ivChevronSmartFeatures, newExpanded);
                getSharedPreferences("airbuds_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("pref_collapse_smart_features", !newExpanded)
                    .apply();
            });
        }

        // Quick Access Listeners
        if (btnQuickManageDevices != null) {
            btnQuickManageDevices.setOnClickListener(v -> {
                showForm(FORM_DEVICES);
                if (mService != null) mService.queryConnectedDevices();
            });
        }

        if (btnQuickRideMode != null) {
            btnQuickRideMode.setOnClickListener(v -> {
                if (mService != null) {
                    boolean target = !mService.getState().isHelmetMode;
                    mService.setHelmetMode(target);
                    Toast.makeText(this, target
                        ? "Ride Mode Active: Touch & wear sensors locked"
                        : "Ride Mode Disabled: Gestures restored", Toast.LENGTH_SHORT).show();
                }
            });
        }

        // ANC Modes
        if (llAncBtnCancel != null) llAncBtnCancel.setOnClickListener(v -> {
            if (mService != null) mService.setAncMode(8);
        });
        if (llAncBtnOff != null) llAncBtnOff.setOnClickListener(v -> {
            if (mService != null) mService.setAncMode(1);
        });
        if (llAncBtnTrans != null) llAncBtnTrans.setOnClickListener(v -> {
            if (mService != null) mService.setAncMode(2);
        });

        if (rowAncLevel != null) rowAncLevel.setOnClickListener(v -> showAncLevelDialog());

        // Noise Control Cycling
        android.widget.CompoundButton.OnCheckedChangeListener cycleListener = (btn, checked) -> {
            if (btn.isPressed()) updateAncHoldCycleFromUi();
        };
        if (cbCycleAnc != null) cbCycleAnc.setOnCheckedChangeListener(cycleListener);
        if (cbCycleTrans != null) cbCycleTrans.setOnCheckedChangeListener(cycleListener);
        if (cbCycleOff != null) cbCycleOff.setOnCheckedChangeListener(cycleListener);

        // EQ Presets
        if (rowEqSerenade != null) rowEqSerenade.setOnClickListener(v -> { if (mService != null) mService.setEqPreset(2); });
        if (rowEqOriginal != null) rowEqOriginal.setOnClickListener(v -> { if (mService != null) mService.setEqPreset(0); });
        if (rowEqClearBass != null) rowEqClearBass.setOnClickListener(v -> { if (mService != null) mService.setEqPreset(3); });
        if (rowEqDeepBass != null) rowEqDeepBass.setOnClickListener(v -> { if (mService != null) mService.setEqPreset(1); });
        if (rowEqCustom1 != null) rowEqCustom1.setOnClickListener(v -> { if (mService != null) mService.setEqPreset(4); });

        // Interactive 6-Band EQ Graph
        if (mEqGraphView != null) {
            mEqGraphView.setOnEqChangeListener(new EqGraphView.OnEqChangeListener() {
                @Override
                public void onGainChanged(int bandIdx, int gainDb) {
                    if (mService != null && mService.getState() != null) {
                        mService.getState().eqBands[bandIdx] = gainDb;
                    }
                }

                @Override
                public void onGainChangeFinished(int[] allGains) {
                    if (mService != null) {
                        mService.applyCustomEq(allGains);
                    }
                }
            });
        }

        if (btnApplyCustomEq != null) btnApplyCustomEq.setOnClickListener(v -> {
            if (mEqGraphView != null && mService != null) {
                mService.applyCustomEq(mEqGraphView.getGains());
            }
            Toast.makeText(this, "Custom EQ applied", Toast.LENGTH_SHORT).show();
        });

        if (btnResetCustomEq != null) btnResetCustomEq.setOnClickListener(v -> {
            if (mEqGraphView != null) {
                mEqGraphView.resetFlat();
                if (mService != null) {
                    mService.applyCustomEq(mEqGraphView.getGains());
                }
            }
            Toast.makeText(this, "Reset to Flat (0dB)", Toast.LENGTH_SHORT).show();
        });

        // Feature Switches (Protected by isPressed to prevent echo feedback)
        if (swAutoAnswer != null) swAutoAnswer.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_AUTO_ANSWER, checked ? 1 : 0);
        });
        if (swInEar != null) swInEar.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_IN_EAR, checked ? 1 : 0);
        });
        if (swSmartWearTrans != null) swSmartWearTrans.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setSmartWearAutoTrans(checked);
        });
        if (swCaselessOffMode != null) swCaselessOffMode.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) {
                mService.setCaselessOffMode(checked);
                if (checked) {
                    Toast.makeText(this, "Caseless Off Mode ON (Auto Power-Off kept at Never)", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Caseless Off Mode disabled", Toast.LENGTH_SHORT).show();
                }
            }
        });
        if (rowPromptVolume != null) rowPromptVolume.setOnClickListener(v -> showPromptVolumeDialog());
        if (rowAutoPowerOff != null) rowAutoPowerOff.setOnClickListener(v -> showAutoPowerOffDialog());
        if (btnFactoryReset != null) btnFactoryReset.setOnClickListener(v -> showFactoryResetDialog());
        if (swGameMode != null) swGameMode.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_GAME_MODE, checked ? 1 : 0);
        });
        if (swWindNoise != null) swWindNoise.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_WIND_NOISE, checked ? 1 : 0);
        });
        if (swVocalEnhance != null) swVocalEnhance.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_VOCAL_ENHANCE, checked ? 1 : 0);
        });
        if (swSpatialAudio != null) swSpatialAudio.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_SPATIAL_AUDIO, checked ? 1 : 0);
        });
        if (swHiRes != null) swHiRes.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_HI_RES, checked ? 1 : 0);
        });
        if (swGoldenSound != null) swGoldenSound.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_GOLDEN_SOUND, checked ? 1 : 0);
        });
        if (btnCalibrateGoldenSound != null) btnCalibrateGoldenSound.setOnClickListener(v -> showGoldenHearingTestDialog());
        if (rowGoldenSound != null) rowGoldenSound.setOnClickListener(v -> showGoldenHearingTestDialog());
        if (swHighVolumeBoost != null) swHighVolumeBoost.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setHighVolumeBoost(checked);
        });
        if (swShowNotification != null) {
            swShowNotification.setOnCheckedChangeListener((btn, checked) -> {
                if (btn.isPressed() && mService != null) {
                    mService.setShowNotification(checked);
                }
            });
        }
        if (swSuppressGoogle != null) {
            swSuppressGoogle.setOnClickListener(v -> {
                boolean granted = AirBudsNotificationListener.isPermissionGranted(this);
                if (!granted) {
                    swSuppressGoogle.setChecked(false);
                    try {
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                        Toast.makeText(this, "Enable 'AirBuds Notification Controller'", Toast.LENGTH_LONG).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Open Settings -> Apps -> Special app access -> Notification access", Toast.LENGTH_LONG).show();
                    }
                } else {
                    boolean enable = swSuppressGoogle.isChecked();
                    getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean("pref_suppress_google", enable)
                        .apply();
                    updateNotificationListenerUi();
                }
            });
        }
        if (swMultiDevice != null) swMultiDevice.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) mService.setFeature(RealmeProtocol.FEAT_MULTI_DEVICE, checked ? 1 : 0);
        });

        // Dynamic Bass
        if (swDynamicBass != null) swDynamicBass.setOnCheckedChangeListener((btn, checked) -> {
            if (btn.isPressed() && mService != null) {
                int level = (sbDynMed != null) ? sbDynMed.getProgress() + 1 : 3;
                mService.setDynamicBass(checked, level);
            }
        });

        if (sbDynMed != null) sbDynMed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && tvDynMedVal != null) {
                    tvDynMedVal.setText(String.valueOf(progress + 1));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (mService != null) {
                    mService.setDynamicBass(swDynamicBass != null && swDynamicBass.isChecked(), seekBar.getProgress() + 1);
                }
            }
        });

        // Gestures Apply Button
        if (btnApplyTouch != null) btnApplyTouch.setOnClickListener(v -> applyTouchSettings());

        // Multipoint Refresh
        if (btnRefreshDevices != null) btnRefreshDevices.setOnClickListener(v -> {
            if (mService != null) {
                mService.queryConnectedDevices();
                Toast.makeText(this, "Refreshing device routing...", Toast.LENGTH_SHORT).show();
            }
        });

        // Ring Buds & Fit Test
        if (btnRingBuds != null) btnRingBuds.setOnClickListener(v -> toggleRingBuds());
        if (btnFitTest != null) btnFitTest.setOnClickListener(v -> showFitTestDialog());
        if (btnPersonalAnc != null) btnPersonalAnc.setOnClickListener(v -> showPersonalAncDialog());

        // Helmet / Ride Mode Switches
        android.widget.CompoundButton.OnCheckedChangeListener helmetListener = (btn, checked) -> {
            if (btn.isPressed() && mService != null) {
                mService.setHelmetMode(checked);
                if (checked) {
                    Toast.makeText(this, "Helmet Mode active: Touch & wear sensors locked", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Helmet Mode disabled: Gestures restored", Toast.LENGTH_SHORT).show();
                }
            }
        };
        if (swHelmetMode != null) swHelmetMode.setOnCheckedChangeListener(helmetListener);
        if (swHelmetModeGestures != null) swHelmetModeGestures.setOnCheckedChangeListener(helmetListener);
    }

    private void updateAncHoldCycleFromUi() {
        boolean anc = cbCycleAnc != null && cbCycleAnc.isChecked();
        boolean trans = cbCycleTrans != null && cbCycleTrans.isChecked();
        boolean off = cbCycleOff != null && cbCycleOff.isChecked();

        int selectedCount = (anc ? 1 : 0) + (trans ? 1 : 0) + (off ? 1 : 0);
        if (selectedCount < 2) {
            Toast.makeText(this, "Select at least 2 modes for cycling", Toast.LENGTH_SHORT).show();
            if (!anc && !trans) cbCycleAnc.setChecked(true);
            else if (!trans) cbCycleTrans.setChecked(true);
            else cbCycleAnc.setChecked(true);
            return;
        }

        // Air 8 hardware bitmask: bit 0: Off (1), bit 1: Transparency (2), bit 3: ANC (8)
        int mask = (off ? 1 : 0) | (trans ? 2 : 0) | (anc ? 8 : 0);
        if (mService != null) {
            mService.setAncHoldCycle(mask);
            Toast.makeText(this, "Cycling modes updated on earbuds", Toast.LENGTH_SHORT).show();
        }
    }


    private void applyTouchSettings() {
        if (mService == null) return;
        GestureOption ls = spLeftSingle != null ? (GestureOption) spLeftSingle.getSelectedItem() : null;
        GestureOption ld = (GestureOption) spLeftDouble.getSelectedItem();
        GestureOption lt = (GestureOption) spLeftTriple.getSelectedItem();
        GestureOption lh = spLeftHold != null ? (GestureOption) spLeftHold.getSelectedItem() : null;
        GestureOption rs = spRightSingle != null ? (GestureOption) spRightSingle.getSelectedItem() : null;
        GestureOption rd = (GestureOption) spRightDouble.getSelectedItem();
        GestureOption rt = (GestureOption) spRightTriple.getSelectedItem();
        GestureOption rh = spRightHold != null ? (GestureOption) spRightHold.getSelectedItem() : null;

        int lsId = ls != null ? ls.id : 1;
        int ldId = ld != null ? ld.id : 1;
        int ltId = lt != null ? lt.id : 6;
        int lhId = lh != null ? lh.id : 8;
        int rsId = rs != null ? rs.id : 1;
        int rdId = rd != null ? rd.id : 1;
        int rtId = rt != null ? rt.id : 6;
        int rhId = rh != null ? rh.id : 8;

        // Use atomic bulk write packet (0x0401) to update all slots in EEPROM at once
        mService.setGesturesBulk(lsId, ldId, ltId, lhId, rsId, rdId, rtId, rhId);

        Toast.makeText(this, "Touch controls saved to earbuds", Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------------
    // BudsState.Listener Implementation
    // ------------------------------------------------------------------------

    @Override
    public void onStateChanged(BudsState state) {
        runOnUiThread(() -> renderState(state));
    }

    @Override
    public void onRawPacket(String direction, String hex) {}

    private void renderState(BudsState state) {
        if (state == null) return;

        // Device Header
        if (tvDeviceName != null) tvDeviceName.setText(state.deviceName);
        if (tvInfoHardware != null) {
            String mac = state.deviceAddress;
            if (mac == null || mac.isEmpty()) {
                mac = getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
                    .getString("last_known_mac", "60:55:56:F9:98:FD");
            }
            tvInfoHardware.setText(mac);
        }
        if (tvInfoFirmware != null) {
            String fw = state.firmwareVersion;
            if (fw == null || fw.isEmpty() || "--".equals(fw)) {
                fw = getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
                    .getString("last_known_firmware", "1.1.0.104");
            }
            tvInfoFirmware.setText(fw);
        }
        if (tvHeroCodec != null) tvHeroCodec.setText(state.codecName);

        // Status Badge
        if (tvStatus != null) {
            if (state.connState == BudsState.ConnState.CONNECTED && state.inCaselessStandby) {
                tvStatus.setText("● Pocket Off Mode");
                tvStatus.setTextColor(getColor(R.color.warning));
            } else {
                tvStatus.setText(state.statusText);
                int color;
                if (state.connState == BudsState.ConnState.CONNECTED) {
                    color = getColor(R.color.success);
                } else if (state.connState == BudsState.ConnState.CONNECTING) {
                    color = getColor(R.color.primary);
                } else {
                    color = getColor(R.color.offline);
                }
                tvStatus.setTextColor(color);
            }
        }

        if (btnReconnect != null) {
            btnReconnect.setVisibility(state.connState == BudsState.ConnState.CONNECTED ? View.GONE : View.VISIBLE);
            if (mService != null && !mService.hasBondedBuds()) {
                btnReconnect.setText("Pair Buds");
                if (state.connState != BudsState.ConnState.CONNECTING) {
                    tvStatus.setText("○ Not Paired");
                }
            } else {
                btnReconnect.setText("Reconnect");
            }
        }

        if (btnResync != null) {
            btnResync.setVisibility(state.connState == BudsState.ConnState.CONNECTED ? View.VISIBLE : View.GONE);
        }

        // Battery Displays
        if (tvBatteryLeft != null) {
            tvBatteryLeft.setText(state.batteryLeft >= 0 ? state.batteryLeft + "%" : "--");
        }
        if (ivChargeLeft != null) {
            ivChargeLeft.setVisibility(state.chargingLeft ? View.VISIBLE : View.GONE);
        }
        if (tvBatteryRight != null) {
            tvBatteryRight.setText(state.batteryRight >= 0 ? state.batteryRight + "%" : "--");
        }
        if (ivChargeRight != null) {
            ivChargeRight.setVisibility(state.chargingRight ? View.VISIBLE : View.GONE);
        }
        if (tvBatteryCase != null) {
            tvBatteryCase.setText(state.batteryCase >= 0 ? state.batteryCase + "%" : "--");
        }
        if (ivChargeCase != null) {
            ivChargeCase.setVisibility(state.chargingCase ? View.VISIBLE : View.GONE);
        }

        // Wear Status
        updateWearStatus(tvLeftWearStatus, state.wearLeft);
        updateWearStatus(tvRightWearStatus, state.wearRight);
        if (tvCaseWearStatus != null) {
            tvCaseWearStatus.setText(state.wearCase == 4 ? "Docked" : "Active");
            tvCaseWearStatus.setVisibility(View.VISIBLE);
        }

        // Battery Health Banner
        if (llBatteryHealthBanner != null && tvBatteryHealthStatus != null) {
            if (state.batteryHealthStatus != null && !state.batteryHealthStatus.isEmpty()) {
                llBatteryHealthBanner.setVisibility(View.VISIBLE);
                tvBatteryHealthStatus.setText(state.batteryHealthStatus);
            } else {
                llBatteryHealthBanner.setVisibility(View.GONE);
            }
        }

        // ANC UI
        updateAncUi(state.ancMode);

        if (tvAncLevelVal != null) {
            String lvlName;
            switch (state.ancLevel) {
                case 0x10: lvlName = "Smart"; break;
                case 4: lvlName = "Max"; break;
                case 3: lvlName = "Moderate"; break;
                case 2: lvlName = "Mild"; break;
                default: lvlName = "Level " + state.ancLevel; break;
            }
            tvAncLevelVal.setText(lvlName + "  ›");
        }

        // Noise Control Cycling Checkboxes (Air 8 hardware: Off=1, Trans=2, ANC=8)
        if (cbCycleOff != null) cbCycleOff.setChecked((state.ancHoldCycleMask & 1) != 0);
        if (cbCycleTrans != null) cbCycleTrans.setChecked((state.ancHoldCycleMask & 2) != 0);
        if (cbCycleAnc != null) cbCycleAnc.setChecked((state.ancHoldCycleMask & 8) != 0);

        // EQ Presets
        updateEqRadioUi(state.eqPreset);
        if (tvSoundEqSubtitle != null) {
            String name;
            switch (state.eqPreset) {
                case 0: name = "Original sound"; break;
                case 1: name = "Deep Bass"; break;
                case 2: name = "Serenade"; break;
                case 3: name = "Clear Bass"; break;
                case 4: name = "Custom1"; break;
                default: name = "Preset " + state.eqPreset; break;
            }
            tvSoundEqSubtitle.setText(name);
        }

        // Custom EQ Graph
        if (mEqGraphView != null && state.eqBands != null) {
            mEqGraphView.setGains(state.eqBands);
        }

        // Feature Switches
        if (swHelmetMode != null) swHelmetMode.setChecked(state.isHelmetMode);
        if (swHelmetModeGestures != null) swHelmetModeGestures.setChecked(state.isHelmetMode);
        if (swAutoAnswer != null) swAutoAnswer.setChecked(state.autoAnswer);
        if (swInEar != null) swInEar.setChecked(state.inEarDetection);
        if (swGameMode != null) swGameMode.setChecked(state.gameMode);
        if (swDynamicBass != null) {
            swDynamicBass.setChecked(state.dynamicBass);
            if (llDynamicSliders != null) {
                llDynamicSliders.setVisibility(state.dynamicBass ? View.VISIBLE : View.GONE);
            }
        }
        if (sbDynMed != null) sbDynMed.setProgress(Math.max(0, state.dynamicBassLevel - 1));
        if (tvDynMedVal != null) tvDynMedVal.setText(String.valueOf(state.dynamicBassLevel));

        if (swSpatialAudio != null) swSpatialAudio.setChecked(state.spatialAudio);
        if (tvSpatialModeLabel != null) tvSpatialModeLabel.setVisibility(state.spatialAudio ? View.VISIBLE : View.GONE);
        if (swWindNoise != null) swWindNoise.setChecked(state.windNoiseReduction);
        if (swVocalEnhance != null) swVocalEnhance.setChecked(state.vocalEnhancement);
        if (swHiRes != null) swHiRes.setChecked(state.hiResAudio);
        if (swGoldenSound != null) swGoldenSound.setChecked(state.goldenSound);
        if (swHighVolumeBoost != null && !swHighVolumeBoost.isPressed()) {
            swHighVolumeBoost.setChecked(state.highVolumeBoost);
        }
        if (swMultiDevice != null) swMultiDevice.setChecked(state.dualDeviceEnabled);
        if (swShowNotification != null && mService != null) swShowNotification.setChecked(mService.isShowNotification());
        if (swSmartWearTrans != null && !swSmartWearTrans.isPressed()) {
            swSmartWearTrans.setChecked(state.smartWearAutoTrans);
        }
        if (swCaselessOffMode != null && !swCaselessOffMode.isPressed()) {
            swCaselessOffMode.setChecked(state.caselessOffMode);
        }
        updatePromptVolText(state.promptVolume);
        updateAutoPowerOffText(state.autoPowerOffMinutes);

        // Multipoint Device List
        renderDeviceList(state.devices);

        // Collapsible summaries
        if (tvHeaderNoiseSummary != null) {
            String ancDesc;
            switch (state.ancMode) {
                case 0: ancDesc = "ANC"; break;
                case 1: ancDesc = "Transparency"; break;
                case 2: ancDesc = "Off"; break;
                default: ancDesc = "ANC"; break;
            }
            tvHeaderNoiseSummary.setText(ancDesc);
        }

        if (tvHeaderSmartSummary != null) {
            int activeCount = 0;
            if (state.isHelmetMode) activeCount++;
            if (state.inEarDetection) activeCount++;
            if (state.smartWearAutoTrans) activeCount++;
            if (state.caselessOffMode) activeCount++;
            if (state.gameMode) activeCount++;
            if (state.autoAnswer) activeCount++;
            tvHeaderSmartSummary.setText(activeCount + " active");
        }

        // Quick Ride / Helmet Mode
        if (swQuickRideMode != null) {
            swQuickRideMode.setChecked(state.isHelmetMode);
        }
        if (ivQuickRideIcon != null) {
            ivQuickRideIcon.setColorFilter(getColor(state.isHelmetMode ? R.color.warning : R.color.text_dim));
        }
        if (tvQuickRideTitle != null) {
            tvQuickRideTitle.setTextColor(getColor(state.isHelmetMode ? R.color.warning : R.color.text_main));
        }
        if (tvQuickRideSubtitle != null) {
            tvQuickRideSubtitle.setText(state.isHelmetMode
                ? "Ride Mode Active • Touch & in-ear sensors locked"
                : "Locks touch & in-ear sensors to prevent accidental taps");
            tvQuickRideSubtitle.setTextColor(getColor(state.isHelmetMode ? R.color.warning : R.color.text_dim));
        }

        // Quick Device Switcher Chips
        renderQuickDeviceSwitcher(state.devices);

        // Fit Test Result updates
        if (mFitTestRunning && (state.fitTestLeft != -1 || state.fitTestRight != -1)) {
            mFitTestRunning = false;
            if (btnFitTestAct != null) {
                btnFitTestAct.setText("Test Again");
                btnFitTestAct.setEnabled(true);
            }
            if (tvFitTestStatus != null) {
                boolean allGood = (state.fitTestLeft == 0 && state.fitTestRight == 0);
                tvFitTestStatus.setText(allGood ? "Good acoustic seal detected in both ears!" : "Acoustic leak detected. Please adjust earbud position.");
                tvFitTestStatus.setTextColor(getColor(allGood ? R.color.success : R.color.offline));
            }
            if (tvFitTestLeft != null) {
                boolean goodL = (state.fitTestLeft == 0);
                tvFitTestLeft.setText(goodL ? "Left: Good Seal ✓" : "Left: Adjust Earbud ⚠");
                tvFitTestLeft.setTextColor(getColor(goodL ? R.color.success : R.color.offline));
            }
            if (tvFitTestRight != null) {
                boolean goodR = (state.fitTestRight == 0);
                tvFitTestRight.setText(goodR ? "Right: Good Seal ✓" : "Right: Adjust Earbud ⚠");
                tvFitTestRight.setTextColor(getColor(goodR ? R.color.success : R.color.offline));
            }
        }

        // Personalized ANC Badge
        if (tvPersonalAncBadge != null) {
            if (state.personalAncStored) {
                tvPersonalAncBadge.setText("Calibrated ✓");
                tvPersonalAncBadge.setTextColor(getColor(R.color.success));
            } else {
                tvPersonalAncBadge.setText("Not calibrated");
                tvPersonalAncBadge.setTextColor(getColor(R.color.text_dim));
            }
        }

        // Personalized ANC Dialog update when test is running
        if (mPersonalAncRunning) {
            if (state.personalAncStatus == 1) { // Success
                mPersonalAncRunning = false;
                if (btnPersonalAncAct != null) {
                    btnPersonalAncAct.setText("Calibrate Again");
                    btnPersonalAncAct.setEnabled(true);
                }
                if (tvPersonalAncStatus != null) {
                    tvPersonalAncStatus.setText("Calibration complete! Custom anti-noise filter calculated and applied directly to DSP.");
                    tvPersonalAncStatus.setTextColor(getColor(R.color.success));
                }
            } else if (state.personalAncStatus == 2) { // Failed
                mPersonalAncRunning = false;
                if (btnPersonalAncAct != null) {
                    btnPersonalAncAct.setText("Retry Calibration");
                    btnPersonalAncAct.setEnabled(true);
                }
                if (tvPersonalAncStatus != null) {
                    tvPersonalAncStatus.setText("Calibration inconclusive. Please ensure a quiet environment and try again.");
                    tvPersonalAncStatus.setTextColor(getColor(R.color.offline));
                }
            }
        }

        // Gesture Controls State
        boolean gesturesEnabled = !state.isHelmetMode && !state.inCaselessStandby;
        if (spLeftSingle != null) spLeftSingle.setEnabled(gesturesEnabled);
        if (spLeftDouble != null) spLeftDouble.setEnabled(gesturesEnabled);
        if (spLeftTriple != null) spLeftTriple.setEnabled(gesturesEnabled);
        if (spLeftHold != null) spLeftHold.setEnabled(gesturesEnabled);
        if (spRightSingle != null) spRightSingle.setEnabled(gesturesEnabled);
        if (spRightDouble != null) spRightDouble.setEnabled(gesturesEnabled);
        if (spRightTriple != null) spRightTriple.setEnabled(gesturesEnabled);
        if (spRightHold != null) spRightHold.setEnabled(gesturesEnabled);
        if (btnApplyTouch != null) btnApplyTouch.setEnabled(gesturesEnabled);

        // Gesture Spinners: sync initially, when lock mode changes, or when hardware table updates
        if (!mGesturesInitialized || state.isHelmetMode != mLastHelmetMode || state.inCaselessStandby != mLastCaselessStandby || state.gestureVersion != mLastRenderedGestureVersion) {
            mGesturesInitialized = true;
            mLastHelmetMode = state.isHelmetMode;
            mLastCaselessStandby = state.inCaselessStandby;
            mLastRenderedGestureVersion = state.gestureVersion;
            updateGestureSpinnersFromState(state);
        }
    }

    private void updateGestureSpinnersFromState(BudsState state) {
        if (state == null) return;
        mUpdatingSpinnersFromState = true;
        try {
            setSpinnerSelection(spLeftSingle, state.gestureLeftSingle);
            setSpinnerSelection(spLeftDouble, state.gestureLeftDouble);
            setSpinnerSelection(spLeftTriple, state.gestureLeftTriple);
            setSpinnerSelection(spLeftHold, state.gestureLeftHold);
            setSpinnerSelection(spRightSingle, state.gestureRightSingle);
            setSpinnerSelection(spRightDouble, state.gestureRightDouble);
            setSpinnerSelection(spRightTriple, state.gestureRightTriple);
            setSpinnerSelection(spRightHold, state.gestureRightHold);
        } finally {
            mUpdatingSpinnersFromState = false;
        }
    }

    private void setSectionExpanded(View body, ImageView chevron, boolean expanded) {
        if (body != null) {
            body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        }
        if (chevron != null) {
            chevron.setRotation(expanded ? 0f : -90f);
        }
    }

    private void updateWearStatus(TextView tv, int status) {
        if (tv == null) return;
        String text;
        int color;
        if (status == 3 || status == 7) {
            text = "● In Ear";
            color = getColor(R.color.success);
        } else if (status == 4) {
            text = "In Case";
            color = getColor(R.color.text_dim);
        } else if (status == 1 || status == 5) {
            text = "Off Ear";
            color = getColor(R.color.primary);
        } else {
            text = "Disconnected";
            color = getColor(R.color.text_dim);
        }
        tv.setText(text);
        tv.setTextColor(color);
        tv.setVisibility(View.VISIBLE);
    }

    private void updateAncUi(int mode) {
        int textActive = getColor(R.color.primary);
        int textInactive = getColor(R.color.text_dim);
        int iconActive = Color.WHITE;
        int iconInactive = getColor(R.color.text_main);

        if (flAncCircleOn != null) flAncCircleOn.setBackgroundResource(mode == 8 ? R.drawable.bg_circle_anc_active : R.drawable.bg_circle_anc_inactive);
        if (ivAncIconOn != null) ivAncIconOn.setColorFilter(mode == 8 ? iconActive : iconInactive);
        if (tvAncLabelOn != null) tvAncLabelOn.setTextColor(mode == 8 ? textActive : textInactive);

        if (flAncCircleOff != null) flAncCircleOff.setBackgroundResource(mode == 1 ? R.drawable.bg_circle_anc_active : R.drawable.bg_circle_anc_inactive);
        if (ivAncIconOff != null) ivAncIconOff.setColorFilter(mode == 1 ? iconActive : iconInactive);
        if (tvAncLabelOff != null) tvAncLabelOff.setTextColor(mode == 1 ? textActive : textInactive);

        if (flAncCircleTrans != null) flAncCircleTrans.setBackgroundResource(mode == 2 ? R.drawable.bg_circle_anc_active : R.drawable.bg_circle_anc_inactive);
        if (ivAncIconTrans != null) ivAncIconTrans.setColorFilter(mode == 2 ? iconActive : iconInactive);
        if (tvAncLabelTrans != null) tvAncLabelTrans.setTextColor(mode == 2 ? textActive : textInactive);

        if (llAncNoiseOptions != null) llAncNoiseOptions.setVisibility(mode == 8 ? View.VISIBLE : View.GONE);
        if (llAncTransOptions != null) llAncTransOptions.setVisibility(mode == 2 ? View.VISIBLE : View.GONE);
    }

    private void updateEqRadioUi(int preset) {
        if (ivRadioSerenade != null) ivRadioSerenade.setImageResource(preset == 2 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (ivRadioOriginal != null) ivRadioOriginal.setImageResource(preset == 0 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (ivRadioClearBass != null) ivRadioClearBass.setImageResource(preset == 3 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (ivRadioDeepBass != null) ivRadioDeepBass.setImageResource(preset == 1 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (ivRadioCustom1 != null) ivRadioCustom1.setImageResource(preset == 4 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (llCustomEqPanel != null) llCustomEqPanel.setVisibility(preset == 4 ? View.VISIBLE : View.GONE);
    }

    private void setSpinnerSelection(Spinner sp, int functionId) {
        if (sp == null || sp.getAdapter() == null) return;
        for (int i = 0; i < sp.getAdapter().getCount(); i++) {
            GestureOption opt = (GestureOption) sp.getAdapter().getItem(i);
            if (opt != null && opt.id == functionId) {
                sp.setSelection(i);
                break;
            }
        }
    }

    // ------------------------------------------------------------------------
    // Dialogs & Sheets
    // ------------------------------------------------------------------------

    private void showAncLevelDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_anc_level);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.BOTTOM);
        }

        View rowSmart = dialog.findViewById(R.id.row_anc_smart);
        View rowMax = dialog.findViewById(R.id.row_anc_max);
        View rowMod = dialog.findViewById(R.id.row_anc_moderate);
        View rowMild = dialog.findViewById(R.id.row_anc_mild);

        int currentLvl = (mService != null) ? mService.getState().ancLevel : 0x10;

        ImageView ivSmart = dialog.findViewById(R.id.iv_radio_anc_smart);
        ImageView ivMax = dialog.findViewById(R.id.iv_radio_anc_max);
        ImageView ivMod = dialog.findViewById(R.id.iv_radio_anc_moderate);
        ImageView ivMild = dialog.findViewById(R.id.iv_radio_anc_mild);

        if (ivSmart != null) ivSmart.setImageResource(currentLvl == 0x10 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (ivMax != null) ivMax.setImageResource(currentLvl == 0x04 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (ivMod != null) ivMod.setImageResource(currentLvl == 0x03 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);
        if (ivMild != null) ivMild.setImageResource(currentLvl == 0x02 ? R.drawable.ic_radio_checked : R.drawable.ic_radio_unchecked);

        if (rowSmart != null) rowSmart.setOnClickListener(v -> { if (mService != null) mService.setAncLevel(0x10); dialog.dismiss(); });
        if (rowMax != null) rowMax.setOnClickListener(v -> { if (mService != null) mService.setAncLevel(0x04); dialog.dismiss(); });
        if (rowMod != null) rowMod.setOnClickListener(v -> { if (mService != null) mService.setAncLevel(0x03); dialog.dismiss(); });
        if (rowMild != null) rowMild.setOnClickListener(v -> { if (mService != null) mService.setAncLevel(0x02); dialog.dismiss(); });

        dialog.show();
    }

    private void showPromptVolumeDialog() {
        if (mService == null) return;
        String[] options = new String[]{"Mute (Silent)", "Low", "Medium", "High"};
        int currentVol = mService.getState().promptVolume;
        int checkedItem = (currentVol >= 0 && currentVol <= 3) ? currentVol : 2; // Default Medium

        new AlertDialog.Builder(this)
            .setTitle("Voice Prompt Volume")
            .setSingleChoiceItems(options, checkedItem, (d, which) -> {
                if (mService != null) {
                    mService.setPromptVolume(which);
                }
                updatePromptVolText(which);
                d.dismiss();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void updatePromptVolText(int vol) {
        if (tvPromptVolVal == null) return;
        switch (vol) {
            case 0: tvPromptVolVal.setText("Mute"); break;
            case 1: tvPromptVolVal.setText("Low"); break;
            case 2: tvPromptVolVal.setText("Medium"); break;
            case 3: tvPromptVolVal.setText("High"); break;
            default: tvPromptVolVal.setText("Default"); break;
        }
    }

    private void showAutoPowerOffDialog() {
        if (mService == null) return;
        int[] minutes = new int[]{0, 5, 10, 15, 20, 25, 30};
        String[] options = new String[]{
            "Never (Disabled)", "5 minutes", "10 minutes", "15 minutes", "20 minutes", "25 minutes", "30 minutes"
        };
        int currentMins = mService.getState().autoPowerOffMinutes;
        int checkedItem = 0;
        for (int i = 0; i < minutes.length; i++) {
            if (minutes[i] == currentMins) {
                checkedItem = i;
                break;
            }
        }

        new AlertDialog.Builder(this)
            .setTitle("Auto Power-Off Sleep Timer")
            .setSingleChoiceItems(options, checkedItem, (d, which) -> {
                int chosen = minutes[which];
                if (mService != null) {
                    mService.setAutoPowerOffMinutes(chosen);
                }
                updateAutoPowerOffText(chosen);
                d.dismiss();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void updateAutoPowerOffText(int mins) {
        if (tvAutoPowerOffVal == null) return;
        if (mins <= 0) {
            tvAutoPowerOffVal.setText("Never");
        } else {
            tvAutoPowerOffVal.setText(mins + "m");
        }
    }

    private void showFactoryResetDialog() {
        if (mService == null || mService.getState().connState != BudsState.ConnState.CONNECTED) {
            Toast.makeText(this, "Connect to earbuds first", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("Factory Reset Earbuds")
            .setMessage("Are you sure you want to restore factory defaults?\n\nThis will clear all paired Bluetooth device records from earbud memory and reset DSP equalization.")
            .setPositiveButton("Reset Earbuds", (d, which) -> {
                if (mService != null) {
                    mService.factoryResetBuds();
                    Toast.makeText(this, "Factory reset command sent to earbuds", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void renderDeviceList(List<RealmeProtocol.DeviceInfo> devices) {
        if (tvDeviceNavSubtitle != null) {
            int count = 0;
            if (devices != null) {
                for (RealmeProtocol.DeviceInfo d : devices) {
                    if (d.isConnected) count++;
                }
            }
            if (count > 0) {
                tvDeviceNavSubtitle.setText(count + " device" + (count > 1 ? "s" : "") + " connected");
            } else {
                tvDeviceNavSubtitle.setText("Triple-device connection");
            }
        }

        if (llDeviceList == null || mCurrentForm != FORM_DEVICES) return;
        llDeviceList.removeAllViews();
        if (devices == null || devices.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("No paired devices found");
            tvEmpty.setTextColor(getColor(R.color.text_dim));
            tvEmpty.setTextSize(12);
            int pad = (int) (12 * getResources().getDisplayMetrics().density);
            tvEmpty.setPadding(pad, pad, pad, pad);
            llDeviceList.addView(tvEmpty);
            return;
        }

        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        boolean isLocalAudioPlaying = (mService != null && mService.getState().isLocalA2dpPlaying)
            || (am != null && (am.isMusicActive() || am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION));

        List<RealmeProtocol.DeviceInfo> connectedList = new ArrayList<>();
        List<RealmeProtocol.DeviceInfo> historyList = new ArrayList<>();
        String pendingMac = (mService != null && mService.getState() != null)
            ? mService.getState().pendingConnectingMac : null;

        for (RealmeProtocol.DeviceInfo d : devices) {
            boolean isPending = (pendingMac != null && pendingMac.equalsIgnoreCase(d.getMacString()));
            if (d.isConnected || isPending) {
                if (isThisPhone(d)) {
                    connectedList.add(0, d); // Local phone first
                } else {
                    connectedList.add(d);
                }
            } else {
                historyList.add(d);
            }
        }

        List<RealmeProtocol.DeviceInfo> displayList = new ArrayList<>();
        displayList.addAll(connectedList);
        displayList.addAll(historyList);

        for (int i = 0; i < displayList.size(); i++) {
            RealmeProtocol.DeviceInfo dev = displayList.get(i);
            boolean isLocal = isThisPhone(dev);

            // Add section header for paired history if needed
            if (i == connectedList.size() && !historyList.isEmpty() && !connectedList.isEmpty()) {
                TextView tvSection = new TextView(this);
                tvSection.setText("PAIRED HISTORY (" + historyList.size() + ")");
                tvSection.setTextColor(getColor(R.color.text_dim));
                tvSection.setTextSize(11);
                tvSection.setTypeface(null, Typeface.BOLD);
                int padSection = (int) (12 * getResources().getDisplayMetrics().density);
                tvSection.setPadding(padSection, padSection, padSection, (int) (4 * getResources().getDisplayMetrics().density));
                llDeviceList.addView(tvSection);
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int pad = (int) (12 * getResources().getDisplayMetrics().density);
            row.setPadding(pad, pad, pad, pad);
            row.setBackgroundResource(R.drawable.card_clickable_bg);

            ImageView icon = new ImageView(this);
            icon.setLayoutParams(new LinearLayout.LayoutParams(
                (int) (26 * getResources().getDisplayMetrics().density),
                (int) (26 * getResources().getDisplayMetrics().density)
            ));
            icon.setImageResource(getDeviceIcon(dev));
            if (dev.isConnected || isLocal) {
                icon.setColorFilter(getColor(R.color.primary));
            } else {
                icon.setColorFilter(getColor(R.color.text_dim));
            }
            row.addView(icon);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lpCol = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lpCol.setMarginStart((int) (12 * getResources().getDisplayMetrics().density));
            lpCol.setMarginEnd((int) (8 * getResources().getDisplayMetrics().density));
            textCol.setLayoutParams(lpCol);

            String displayName = (dev.name != null && !dev.name.trim().isEmpty())
                ? dev.name.trim()
                : "Paired Device (" + (dev.getMacString().length() >= 5 ? dev.getMacString().substring(dev.getMacString().length() - 5) : "BT") + ")";

            TextView tvName = new TextView(this);
            tvName.setText(isLocal ? "This Phone" : displayName);
            tvName.setTextColor(getColor(R.color.text_main));
            tvName.setTextSize(14);
            tvName.setTypeface(null, Typeface.BOLD);
            textCol.addView(tvName);

            TextView tvSub = new TextView(this);
            String subPrefix = isLocal ? "This phone • " : (dev.isConnected ? "Connected • " : "Paired device • ");
            boolean shield = !isLocal && mService != null && !mService.isDeviceAutoConnectAllowed(dev.getMacString());
            String shieldText = shield ? "Shield active • " : "";
            tvSub.setText(subPrefix + shieldText + dev.getMacString());
            tvSub.setTextColor(shield ? getColor(R.color.warning) : getColor(R.color.text_dim));
            tvSub.setTextSize(11);
            textCol.addView(tvSub);

            row.addView(textCol);

            TextView tvDevStatus = new TextView(this);
            tvDevStatus.setTextSize(11);
            tvDevStatus.setTypeface(null, Typeface.BOLD);
            tvDevStatus.setBackgroundResource(R.drawable.pill_badge);
            int padH = (int) (10 * getResources().getDisplayMetrics().density);
            int padV = (int) (4 * getResources().getDisplayMetrics().density);
            tvDevStatus.setPadding(padH, padV, padH, padV);

            boolean isPending = (pendingMac != null && pendingMac.equalsIgnoreCase(dev.getMacString()) && !dev.isConnected);
            boolean isInCall = (am != null && (am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION));

            if (isLocal && isInCall) {
                tvDevStatus.setText("● In Call");
                tvDevStatus.setTextColor(getColor(R.color.success));
                tvSub.setText("This phone • Phone Call");
                tvSub.setTextColor(getColor(R.color.success));
            } else if (isLocal && isLocalAudioPlaying) {
                tvDevStatus.setText("● Active Audio");
                tvDevStatus.setTextColor(getColor(R.color.success));
                tvSub.setText("This phone • Playing Audio");
                tvSub.setTextColor(getColor(R.color.success));
            } else if (isLocal) {
                tvDevStatus.setText("Connected");
                tvDevStatus.setTextColor(getColor(R.color.info));
                tvSub.setText("This phone • Idle");
                tvSub.setTextColor(getColor(R.color.text_dim));
            } else if (isPending) {
                tvDevStatus.setText("Connecting...");
                tvDevStatus.setTextColor(getColor(R.color.primary));
                tvSub.setText("Connecting • " + dev.getMacString());
                tvSub.setTextColor(getColor(R.color.primary));
            } else if (dev.isConnected) {
                tvDevStatus.setText("Connected");
                tvDevStatus.setTextColor(getColor(R.color.info));
            } else {
                tvDevStatus.setText("Not connected");
                tvDevStatus.setTextColor(getColor(R.color.offline));
            }
            row.addView(tvDevStatus);

            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> onDeviceRowClicked(dev));
            row.setOnLongClickListener(v -> {
                showRemoveDeviceDialog(dev);
                return true;
            });
            llDeviceList.addView(row);

            if (i < displayList.size() - 1) {
                View divider = new View(this);
                divider.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));
                divider.setBackgroundColor(getColor(R.color.card_border));
                llDeviceList.addView(divider);
            }
        }
    }

    private void renderQuickDeviceSwitcher(List<RealmeProtocol.DeviceInfo> devices) {
        if (llQuickDevicesChips == null) return;

        List<RealmeProtocol.DeviceInfo> sorted = sortDeviceList(devices);
        populate2ColumnDeviceGrid(llQuickDevicesChips, sorted);
    }

    private List<RealmeProtocol.DeviceInfo> sortDeviceList(List<RealmeProtocol.DeviceInfo> devices) {
        if (devices == null) return new ArrayList<>();
        List<RealmeProtocol.DeviceInfo> connectedList = new ArrayList<>();
        List<RealmeProtocol.DeviceInfo> historyList = new ArrayList<>();
        String pendingMac = (mService != null && mService.getState() != null)
            ? mService.getState().pendingConnectingMac : null;

        for (RealmeProtocol.DeviceInfo d : devices) {
            boolean isPending = (pendingMac != null && pendingMac.equalsIgnoreCase(d.getMacString()));
            if (d.isConnected || isPending) {
                if (isThisPhone(d)) {
                    connectedList.add(0, d); // Local phone first
                } else {
                    connectedList.add(d);
                }
            } else {
                historyList.add(d);
            }
        }

        List<RealmeProtocol.DeviceInfo> displayList = new ArrayList<>();
        displayList.addAll(connectedList);
        displayList.addAll(historyList);
        return displayList;
    }

    private void populate2ColumnDeviceGrid(LinearLayout container, List<RealmeProtocol.DeviceInfo> devices) {
        if (container == null) return;
        container.removeAllViews();
        if (devices == null || devices.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("No paired devices found");
            tvEmpty.setTextColor(getColor(R.color.text_dim));
            tvEmpty.setTextSize(12);
            int pad = (int) (12 * getResources().getDisplayMetrics().density);
            tvEmpty.setPadding(pad, pad, pad, pad);
            container.addView(tvEmpty);
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int dp4 = (int) (4 * density);
        int dp8 = (int) (8 * density);

        for (int i = 0; i < devices.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setWeightSum(2.0f);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) {
                rowLp.topMargin = dp8;
            }
            row.setLayoutParams(rowLp);

            // Left column (device i)
            RealmeProtocol.DeviceInfo leftDev = devices.get(i);
            row.addView(createDeviceCard(leftDev, true));

            // Right column (device i + 1 if available, else invisible placeholder)
            if (i + 1 < devices.size()) {
                RealmeProtocol.DeviceInfo rightDev = devices.get(i + 1);
                row.addView(createDeviceCard(rightDev, false));
            } else {
                View placeholder = new View(this);
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, 0, 1.0f);
                pLp.setMarginStart(dp4);
                placeholder.setLayoutParams(pLp);
                row.addView(placeholder);
            }

            container.addView(row);
        }
    }

    private View createDeviceCard(RealmeProtocol.DeviceInfo dev, boolean isLeft) {
        float density = getResources().getDisplayMetrics().density;
        int dp1 = Math.max(1, (int) (1 * density));
        int dp2 = (int) (2 * density);
        int dp4 = (int) (4 * density);
        int dp6 = (int) (6 * density);
        int dp8 = (int) (8 * density);
        int dp10 = (int) (10 * density);
        int dp12 = (int) (12 * density);
        int dp22 = (int) (22 * density);

        boolean isLocal = isThisPhone(dev);
        String pendingMac = (mService != null && mService.getState() != null)
            ? mService.getState().pendingConnectingMac : null;
        boolean isPending = (pendingMac != null && pendingMac.equalsIgnoreCase(dev.getMacString()) && !dev.isConnected);
        boolean isAutoConnectAllowed = (mService == null || mService.isDeviceAutoConnectAllowed(dev.getMacString()));

        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        boolean isLocalAudioPlaying = (mService != null && mService.getState().isLocalA2dpPlaying)
            || (am != null && (am.isMusicActive() || am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION));
        boolean isInCall = (am != null && (am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION));

        // Card Container
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card_device_bg);
        card.setPadding(dp10, dp8, dp10, dp8);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.0f);
        if (isLeft) {
            cardLp.setMarginEnd(dp4);
        } else {
            cardLp.setMarginStart(dp4);
        }
        card.setLayoutParams(cardLp);

        // Top Row: Icon + Spacer + Status Badge
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp22, dp22);
        icon.setLayoutParams(iconLp);
        icon.setImageResource(getDeviceIcon(dev));
        if (dev.isConnected || isLocal) {
            icon.setColorFilter(getColor(R.color.primary));
        } else {
            icon.setColorFilter(getColor(R.color.text_dim));
        }
        topRow.addView(icon);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1.0f));
        topRow.addView(spacer);

        TextView tvBadge = new TextView(this);
        tvBadge.setTextSize(10);
        tvBadge.setTypeface(null, Typeface.BOLD);
        tvBadge.setBackgroundResource(R.drawable.pill_badge);
        tvBadge.setPadding(dp6, dp2, dp6, dp2);

        if (isLocal && isInCall) {
            tvBadge.setText("● Call");
            tvBadge.setTextColor(getColor(R.color.success));
        } else if (isLocal && isLocalAudioPlaying) {
            tvBadge.setText("● Active");
            tvBadge.setTextColor(getColor(R.color.success));
        } else if (isLocal) {
            tvBadge.setText("Connected");
            tvBadge.setTextColor(getColor(R.color.info));
        } else if (isPending) {
            tvBadge.setText("•••");
            tvBadge.setTextColor(getColor(R.color.primary));
        } else if (dev.isConnected) {
            tvBadge.setText("Connected");
            tvBadge.setTextColor(getColor(R.color.info));
        } else {
            tvBadge.setText("Offline");
            tvBadge.setTextColor(getColor(R.color.offline));
        }
        topRow.addView(tvBadge);
        card.addView(topRow);

        // Device Name
        TextView tvName = new TextView(this);
        String displayName = (dev.name != null && !dev.name.trim().isEmpty())
            ? dev.name.trim()
            : "Device (" + (dev.getMacString().length() >= 5 ? dev.getMacString().substring(dev.getMacString().length() - 5) : "BT") + ")";
        if (isLocal) {
            displayName = "This Phone";
        }
        tvName.setText(displayName);
        tvName.setTextColor(getColor(R.color.text_main));
        tvName.setTextSize(13);
        tvName.setTypeface(null, Typeface.BOLD);
        tvName.setSingleLine(true);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        nameLp.topMargin = dp4;
        tvName.setLayoutParams(nameLp);
        card.addView(tvName);

        // Subtitle / Shield line
        TextView tvSub = new TextView(this);
        tvSub.setTextSize(10);
        tvSub.setSingleLine(true);
        tvSub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subLp.topMargin = dp1;
        tvSub.setLayoutParams(subLp);

        if (isLocal) {
            tvSub.setText(isLocalAudioPlaying ? "Playing audio" : "Current device");
            tvSub.setTextColor(isLocalAudioPlaying ? getColor(R.color.success) : getColor(R.color.text_dim));
        } else if (!isAutoConnectAllowed) {
            tvSub.setText("🛡 Auto-block (Shield)");
            tvSub.setTextColor(getColor(R.color.warning));
        } else if (dev.isConnected) {
            tvSub.setText("Dual-connect active");
            tvSub.setTextColor(getColor(R.color.text_dim));
        } else {
            tvSub.setText("Paired history");
            tvSub.setTextColor(getColor(R.color.text_dim));
        }
        card.addView(tvSub);

        // 1-Tap Action Pill / Button
        if (!isLocal) {
            TextView btnAction = new TextView(this);
            btnAction.setTextSize(11);
            btnAction.setTypeface(null, Typeface.BOLD);
            btnAction.setGravity(Gravity.CENTER);
            btnAction.setPadding(dp8, dp4, dp8, dp4);

            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            btnLp.topMargin = dp6;
            btnAction.setLayoutParams(btnLp);

            if (dev.isConnected) {
                btnAction.setText("Disconnect");
                btnAction.setTextColor(getColor(R.color.text_dim));
                btnAction.setBackgroundResource(R.drawable.btn_inactive);
                btnAction.setOnClickListener(v -> {
                    if (mService != null) {
                        mService.disconnectDevice(dev);
                        Toast.makeText(MainActivity.this, "Disconnecting " + dev.name + "...", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                btnAction.setText(isPending ? "Connecting..." : "Connect");
                btnAction.setTextColor(isPending ? getColor(R.color.text_dim) : Color.BLACK);
                btnAction.setBackgroundResource(isPending ? R.drawable.btn_inactive : R.drawable.btn_primary);
                btnAction.setOnClickListener(v -> {
                    if (mService != null) {
                        mService.connectDevice(dev);
                        Toast.makeText(MainActivity.this, "Connecting " + dev.name + "...", Toast.LENGTH_SHORT).show();
                    }
                });
            }
            card.addView(btnAction);
        } else {
            TextView btnAction = new TextView(this);
            btnAction.setTextSize(11);
            btnAction.setTypeface(null, Typeface.BOLD);
            btnAction.setGravity(Gravity.CENTER);
            btnAction.setPadding(dp8, dp4, dp8, dp4);

            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            btnLp.topMargin = dp6;
            btnAction.setLayoutParams(btnLp);

            btnAction.setText(isLocalAudioPlaying ? "Active Audio" : "Play Here");
            btnAction.setTextColor(isLocalAudioPlaying ? getColor(R.color.success) : getColor(R.color.primary));
            btnAction.setBackgroundResource(R.drawable.btn_inactive);
            btnAction.setOnClickListener(v -> routeAudioToThisPhone());
            card.addView(btnAction);
        }

        // Tapping card opens full device action dialog
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> onDeviceRowClicked(dev));
        card.setOnLongClickListener(v -> {
            showRemoveDeviceDialog(dev);
            return true;
        });

        return card;
    }

    private void routeAudioToThisPhone() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    android.media.AudioAttributes attr = new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build();
                    android.media.AudioFocusRequest afr = new android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(attr)
                        .build();
                    am.requestAudioFocus(afr);
                } else {
                    am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
                }
                android.media.ToneGenerator tg = new android.media.ToneGenerator(AudioManager.STREAM_MUSIC, 1);
                tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 50);
                tg.release();
            }
            if (mService != null) {
                mService.setPreferredDevice(null, true);
            }
            Toast.makeText(this, "Audio routed to this phone", Toast.LENGTH_SHORT).show();
            if (mService != null) {
                mService.queryConnectedDevices();
            }
        } catch (Exception e) {
            Log.e("AirBudsUI", "routeAudioToThisPhone error", e);
            Toast.makeText(this, "Requested audio routing to this phone", Toast.LENGTH_SHORT).show();
        }
    }

    private int getDeviceIcon(RealmeProtocol.DeviceInfo dev) {
        if (dev == null) return R.drawable.ic_device_phone;
        if (dev.deviceType == 1) {
            return R.drawable.ic_device_laptop;
        } else if (dev.deviceType == 2) {
            return R.drawable.ic_device_tablet;
        }
        return getDeviceIcon(dev.name);
    }

    private int getDeviceIcon(String devName) {
        if (devName == null) return R.drawable.ic_device_phone;
        String n = devName.toLowerCase();
        if (n.contains("tab") || n.contains("ipad")) {
            return R.drawable.ic_device_tablet;
        } else if (n.contains("lap") || n.contains("cdc5") || n.contains("macbook") || n.contains("thinkpad") || n.contains("dell") || n.contains("hp") || n.contains("notebook")) {
            return R.drawable.ic_device_laptop;
        } else if (n.contains("pc") || n.contains("desktop") || n.contains("h310m") || n.contains("motherboard") || n.contains("tower")) {
            return R.drawable.ic_device_pc;
        } else if (n.contains("phone") || n.contains("s24") || n.contains("poco") || n.contains("iphone") || n.contains("pixel") || n.contains("galaxy") || n.contains("oneplus") || n.contains("realme") || n.contains("xiaomi")) {
            return R.drawable.ic_device_phone;
        }
        return R.drawable.ic_nav_devices;
    }

    private boolean isThisPhone(RealmeProtocol.DeviceInfo dev) {
        if (dev == null) return false;
        if (dev.isCurrent) return true;
        try {
            String localMac = android.provider.Settings.Secure.getString(getContentResolver(), "bluetooth_address");
            if (localMac != null && !localMac.isEmpty() && !localMac.equalsIgnoreCase("02:00:00:00:00:00")) {
                if (localMac.equalsIgnoreCase(dev.getMacString())) return true;
            }
        } catch (Exception ignored) {}
        return isThisPhone(dev.name);
    }

    private boolean isThisPhone(String devName) {
        if (devName == null || devName.trim().isEmpty()) return false;
        String curDevName = android.provider.Settings.Global.getString(getContentResolver(), "device_name");
        String btName = null;
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter != null) btName = adapter.getName();
        } catch (SecurityException ignored) {}

        String trimName = devName.trim();
        if (curDevName != null && !curDevName.isEmpty() && trimName.equalsIgnoreCase(curDevName.trim())) return true;
        if (btName != null && !btName.isEmpty() && trimName.equalsIgnoreCase(btName.trim())) return true;
        if (Build.MODEL != null && trimName.equalsIgnoreCase(Build.MODEL.trim())) return true;
        return false;
    }

    private void onDeviceRowClicked(RealmeProtocol.DeviceInfo dev) {
        if (dev == null || mService == null) return;
        boolean isLocal = isThisPhone(dev);
        Log.d("AirBudsUI", "onDeviceRowClicked: tapped dev=" + dev.name + " (" + dev.getMacString() + ") -> isLocal=" + isLocal + ", isCurrent=" + dev.isCurrent);
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        boolean isLocalAudioPlaying = (mService != null && mService.getState().isLocalA2dpPlaying)
            || (am != null && (am.isMusicActive() || am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION));

        String displayName = (dev.name != null && !dev.name.trim().isEmpty())
            ? dev.name.trim()
            : "Paired Device (" + (dev.getMacString().length() >= 5 ? dev.getMacString().substring(dev.getMacString().length() - 5) : "BT") + ")";

        AlertDialog dialog = new AlertDialog.Builder(this).create();
        View view = getLayoutInflater().inflate(R.layout.dialog_device_action, null);
        dialog.setView(view);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        ImageView ivIcon = view.findViewById(R.id.iv_dialog_dev_icon);
        TextView tvName = view.findViewById(R.id.tv_dialog_dev_name);
        TextView tvMac = view.findViewById(R.id.tv_dialog_dev_mac);
        TextView tvBadge = view.findViewById(R.id.tv_dialog_dev_badge);

        View llLocalSection = view.findViewById(R.id.ll_dialog_local_section);
        View rowTakeoverAudio = view.findViewById(R.id.row_action_takeover_audio);
        View rowPreferLocal = view.findViewById(R.id.row_action_prefer_local);
        View rowAutoRouting = view.findViewById(R.id.row_action_auto_routing);
        View rowDisconnectLocal = view.findViewById(R.id.row_action_disconnect_local);
        View rowUnpairLocal = view.findViewById(R.id.row_action_unpair_local);

        View llRemoteActions = view.findViewById(R.id.ll_dialog_remote_actions);
        View rowPreferRemote = view.findViewById(R.id.row_action_prefer_remote);
        View rowDisconnectRemote = view.findViewById(R.id.row_action_disconnect_remote);
        View rowConnectRemote = view.findViewById(R.id.row_action_connect_remote);
        View rowRemoveRemote = view.findViewById(R.id.row_action_remove_remote);
        Switch swAutoConnect = view.findViewById(R.id.sw_dialog_auto_connect);

        Button btnClose = view.findViewById(R.id.btn_dialog_close);

        ivIcon.setImageResource(getDeviceIcon(dev));
        tvName.setText(displayName);
        tvMac.setText(dev.getMacString());

        String pendingMac = (mService != null && mService.getState() != null)
            ? mService.getState().pendingConnectingMac : null;
        boolean isPending = (pendingMac != null && pendingMac.equalsIgnoreCase(dev.getMacString()) && !dev.isConnected);

        boolean isInCall = (am != null && (am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION));

        if (isLocal && isInCall) {
            tvBadge.setText("● In Call");
            tvBadge.setTextColor(getColor(R.color.success));
        } else if (isLocal && isLocalAudioPlaying) {
            tvBadge.setText("● Active Audio");
            tvBadge.setTextColor(getColor(R.color.success));
        } else if (isLocal) {
            tvBadge.setText("Connected");
            tvBadge.setTextColor(getColor(R.color.info));
        } else if (isPending) {
            tvBadge.setText("Connecting...");
            tvBadge.setTextColor(getColor(R.color.primary));
        } else if (dev.isConnected) {
            tvBadge.setText("Connected");
            tvBadge.setTextColor(getColor(R.color.info));
        } else {
            tvBadge.setText("Not connected");
            tvBadge.setTextColor(getColor(R.color.offline));
        }

        if (isLocal) {
            if (llLocalSection != null) llLocalSection.setVisibility(View.VISIBLE);
            if (llRemoteActions != null) llRemoteActions.setVisibility(View.GONE);

            if (rowTakeoverAudio != null) {
                rowTakeoverAudio.setOnClickListener(v -> {
                    dialog.dismiss();
                    routeAudioToThisPhone();
                });
            }

            if (rowPreferLocal != null) {
                rowPreferLocal.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (mService != null) {
                        mService.setPreferredDevice(dev.getMacString(), false);
                    }
                    Toast.makeText(this, "Audio priority locked to This Phone", Toast.LENGTH_SHORT).show();
                });
            }

            if (rowAutoRouting != null) {
                rowAutoRouting.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (mService != null) {
                        mService.setPreferredDevice(null, true);
                    }
                    Toast.makeText(this, "Auto audio routing enabled", Toast.LENGTH_SHORT).show();
                });
            }

            if (rowDisconnectLocal != null) {
                rowDisconnectLocal.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (mService != null) {
                        mService.disconnectThisPhone(dev);
                    }
                    Toast.makeText(this, "Disconnecting earbuds from " + displayName + "...", Toast.LENGTH_SHORT).show();
                });
            }

            if (rowUnpairLocal != null) {
                rowUnpairLocal.setOnClickListener(v -> {
                    dialog.dismiss();
                    showRemoveDeviceDialog(dev);
                });
            }
        } else {
            if (llLocalSection != null) llLocalSection.setVisibility(View.GONE);
            if (llRemoteActions != null) llRemoteActions.setVisibility(View.VISIBLE);

            if (rowPreferRemote != null) {
                rowPreferRemote.setVisibility(dev.isConnected ? View.VISIBLE : View.GONE);
                rowPreferRemote.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (mService != null) {
                        mService.setPreferredDevice(dev.getMacString(), false);
                    }
                    Toast.makeText(this, "Audio priority locked to " + displayName, Toast.LENGTH_SHORT).show();
                });
            }

            if (isPending) {
                if (rowDisconnectRemote != null) rowDisconnectRemote.setVisibility(View.GONE);
                if (rowConnectRemote != null) {
                    rowConnectRemote.setVisibility(View.VISIBLE);
                    rowConnectRemote.setEnabled(false);
                    rowConnectRemote.setAlpha(0.5f);
                }
            } else if (dev.isConnected) {
                if (rowDisconnectRemote != null) {
                    rowDisconnectRemote.setVisibility(View.VISIBLE);
                    rowDisconnectRemote.setEnabled(true);
                    rowDisconnectRemote.setAlpha(1.0f);
                }
                if (rowConnectRemote != null) rowConnectRemote.setVisibility(View.GONE);
            } else {
                if (rowDisconnectRemote != null) rowDisconnectRemote.setVisibility(View.GONE);
                if (rowConnectRemote != null) {
                    rowConnectRemote.setVisibility(View.VISIBLE);
                    rowConnectRemote.setEnabled(true);
                    rowConnectRemote.setAlpha(1.0f);
                }
            }

            if (rowDisconnectRemote != null) {
                rowDisconnectRemote.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (mService != null) {
                        mService.disconnectDevice(dev);
                    }
                    Toast.makeText(this, "Disconnecting " + displayName + " from earbuds...", Toast.LENGTH_SHORT).show();
                });
            }

            if (rowConnectRemote != null) {
                rowConnectRemote.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (isInCall) {
                        Toast.makeText(this, "Phone call in progress. Earbuds cannot connect other devices during a call.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (mService != null) {
                        mService.connectDevice(dev);
                    }
                    Toast.makeText(this, "Connecting " + displayName + " to earbuds...", Toast.LENGTH_SHORT).show();
                });
            }

            if (rowRemoveRemote != null) {
                rowRemoveRemote.setOnClickListener(v -> {
                    dialog.dismiss();
                    showRemoveDeviceDialog(dev);
                });
            }

            if (swAutoConnect != null) {
                boolean allowed = mService == null || mService.isDeviceAutoConnectAllowed(dev.getMacString());
                swAutoConnect.setChecked(allowed);
                swAutoConnect.setOnCheckedChangeListener((btn, isChecked) -> {
                    if (mService != null) {
                        mService.setDeviceAutoConnectAllowed(dev.getMacString(), isChecked);
                        Toast.makeText(this, isChecked
                            ? "Auto-connect allowed for " + displayName
                            : "Auto-connect blocked for " + displayName + " (Shield active)", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }

        if (btnClose != null) {
            btnClose.setText("Close");
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private void showRemoveDeviceDialog(RealmeProtocol.DeviceInfo dev) {
        if (dev == null || mService == null) return;
        boolean isLocal = isThisPhone(dev);
        String displayName = (dev.name != null && !dev.name.trim().isEmpty()) ? dev.name.trim() : "Device";

        if (isLocal) {
            new AlertDialog.Builder(this)
                .setTitle("Unpair Earbuds?")
                .setIcon(R.drawable.ic_delete)
                .setMessage("Android restricts unpairing to system Bluetooth Settings.\n\nTap 'Open Settings', find " + displayName + ", tap the settings gear icon, and select 'Unpair' or 'Forget'.")
                .setPositiveButton("Open Settings", (d, which) -> {
                    if (mService != null) {
                        mService.unpairThisPhone();
                    }
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
                    } catch (Exception e) {
                        Toast.makeText(this, "Could not open Bluetooth Settings", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
        } else {
            new AlertDialog.Builder(this)
                .setTitle("Remove " + displayName + "?")
                .setIcon(R.drawable.ic_delete)
                .setMessage("Remove " + displayName + " from the earbuds' paired memory? The earbuds will forget this pairing record.")
                .setPositiveButton("Remove", (d, which) -> {
                    if (mService != null) {
                        mService.removeDevice(dev);
                    }
                    Toast.makeText(this, "Removing " + displayName + " from earbuds...", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        }
    }

    private void toggleRingBuds() {
        if (mService == null || mService.getState().connState != BudsState.ConnState.CONNECTED) {
            Toast.makeText(this, "Connect to earbuds first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (mIsRinging) {
            mService.ringBuds(false);
            mIsRinging = false;
            if (btnRingBuds != null) {
                btnRingBuds.setText("Ring Earbuds");
                btnRingBuds.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_ring, 0, 0, 0);
            }
            Toast.makeText(this, "Ringing stopped", Toast.LENGTH_SHORT).show();
        } else {
            new AlertDialog.Builder(this)
                .setTitle("Loud Sound Warning")
                .setIcon(R.drawable.ic_warning)
                .setMessage("Your earbuds will play a loud ringing chime to help locate them.\n\nPlease take the earbuds OUT of your ears before proceeding!")
                .setPositiveButton("Start Ringing", (d, w) -> {
                    mService.ringBuds(true);
                    mIsRinging = true;
                    if (btnRingBuds != null) {
                        btnRingBuds.setText("Stop Ringing");
                        btnRingBuds.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_ring, 0, 0, 0);
                    }
                    Toast.makeText(this, "Earbuds ringing...", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        }
    }

    private void showPairingHelperDialog() {
        new AlertDialog.Builder(this)
            .setTitle("Pair realme Buds First")
            .setMessage("Your realme Buds Air 8 must be paired with your phone in Android Bluetooth Settings before AirBuds can connect.\n\n"
                    + "1. Place both earbuds inside the charging case.\n"
                    + "2. Leave the lid open.\n"
                    + "3. Press and hold the case button for 3 seconds until the indicator flashes.\n"
                    + "4. Pair with your phone in Bluetooth Settings.")
            .setPositiveButton("Open Bluetooth Settings", (d, w) -> {
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Could not open Bluetooth Settings", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showFitTestDialog() {
        if (mService == null || mService.getState().connState != BudsState.ConnState.CONNECTED) {
            Toast.makeText(this, "Connect to earbuds first", Toast.LENGTH_SHORT).show();
            return;
        }
        BudsState st = mService.getState();
        if ((st.wearLeft != 3 && st.wearLeft != 7) || (st.wearRight != 3 && st.wearRight != 7)) {
            new AlertDialog.Builder(this)
                .setTitle("Wear Both Earbuds")
                .setMessage("Please insert both earbuds into your ears first to perform the acoustic fit test.")
                .setPositiveButton("OK", null)
                .show();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 24);

        tvFitTestStatus = new TextView(this);
        tvFitTestStatus.setText("Both earbuds will play a brief musical test chime to measure acoustic seal and noise isolation.");
        tvFitTestStatus.setTextColor(getColor(R.color.text_dim));
        tvFitTestStatus.setTextSize(13);
        layout.addView(tvFitTestStatus);

        LinearLayout rowResults = new LinearLayout(this);
        rowResults.setOrientation(LinearLayout.HORIZONTAL);
        rowResults.setPadding(0, 36, 0, 36);

        tvFitTestLeft = new TextView(this);
        tvFitTestLeft.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tvFitTestLeft.setText("Left: Ready");
        tvFitTestLeft.setTextColor(getColor(R.color.text_main));
        tvFitTestLeft.setTypeface(null, Typeface.BOLD);
        tvFitTestLeft.setTextSize(14);
        rowResults.addView(tvFitTestLeft);

        tvFitTestRight = new TextView(this);
        tvFitTestRight.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tvFitTestRight.setText("Right: Ready");
        tvFitTestRight.setTextColor(getColor(R.color.text_main));
        tvFitTestRight.setTypeface(null, Typeface.BOLD);
        tvFitTestRight.setTextSize(14);
        rowResults.addView(tvFitTestRight);

        layout.addView(rowResults);

        btnFitTestAct = new Button(this);
        btnFitTestAct.setText("Start Fit Test");
        btnFitTestAct.setTextColor(Color.WHITE);
        btnFitTestAct.setBackground(getDrawable(R.drawable.btn_primary));
        btnFitTestAct.setTypeface(null, Typeface.BOLD);
        layout.addView(btnFitTestAct);

        mFitTestDialog = new AlertDialog.Builder(this)
            .setTitle("Earbud Fit Test")
            .setView(layout)
            .setNegativeButton("Close", (d, w) -> {
                if (mFitTestRunning && mService != null) {
                    mService.stopFitTest();
                    mFitTestRunning = false;
                }
            })
            .create();

        btnFitTestAct.setOnClickListener(v -> {
            if (!mFitTestRunning && mService != null) {
                mFitTestRunning = true;
                btnFitTestAct.setText("Testing acoustic seal...");
                tvFitTestStatus.setText("Playing reference test tone in both ears...");
                mService.startFitTest();
            }
        });

        mFitTestDialog.show();
    }

    private void showPersonalAncDialog() {
        if (mService == null || mService.getState().connState != BudsState.ConnState.CONNECTED) {
            Toast.makeText(this, "Connect to earbuds first", Toast.LENGTH_SHORT).show();
            return;
        }
        BudsState st = mService.getState();
        if ((st.wearLeft != 3 && st.wearLeft != 7) || (st.wearRight != 3 && st.wearRight != 7)) {
            new AlertDialog.Builder(this)
                .setTitle("Wear Both Earbuds")
                .setMessage("Please insert both earbuds into your ears first to calibrate Personalized ANC.")
                .setPositiveButton("OK", null)
                .show();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 24);

        tvPersonalAncStatus = new TextView(this);
        if (st.personalAncStored) {
            tvPersonalAncStatus.setText("Personalized ANC profile is currently active in earbud hardware memory.\n\nYou can re-run the acoustic sweep calibration anytime to adapt to new ear tips or fit changes.");
            tvPersonalAncStatus.setTextColor(getColor(R.color.success));
        } else {
            tvPersonalAncStatus.setText("The earbuds will play an acoustic frequency sweep tone to measure your ear canal geometry and generate an optimized anti-noise curve.");
            tvPersonalAncStatus.setTextColor(getColor(R.color.text_dim));
        }
        tvPersonalAncStatus.setTextSize(13);
        layout.addView(tvPersonalAncStatus);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 32));
        layout.addView(spacer);

        btnPersonalAncAct = new Button(this);
        btnPersonalAncAct.setText(st.personalAncStored ? "Re-Calibrate ANC Sweep" : "Start Calibration Sweep");
        btnPersonalAncAct.setTextColor(Color.WHITE);
        btnPersonalAncAct.setBackground(getDrawable(R.drawable.btn_primary));
        btnPersonalAncAct.setTypeface(null, Typeface.BOLD);
        layout.addView(btnPersonalAncAct);

        mPersonalAncDialog = new AlertDialog.Builder(this)
            .setTitle("Personalized ANC Sweep")
            .setView(layout)
            .setNegativeButton("Close", (d, w) -> {
                if (mPersonalAncRunning && mService != null) {
                    mService.cancelPersonalAnc();
                    mPersonalAncRunning = false;
                }
            })
            .create();

        btnPersonalAncAct.setOnClickListener(v -> {
            if (!mPersonalAncRunning && mService != null) {
                mPersonalAncRunning = true;
                btnPersonalAncAct.setEnabled(false);
                btnPersonalAncAct.setText("Calibrating ear canal...");
                tvPersonalAncStatus.setText("Playing frequency sweep chirps in earbuds...\nPlease stay still and remain in a quiet room.");
                tvPersonalAncStatus.setTextColor(getColor(R.color.text_main));
                mService.startPersonalAnc();
            }
        });

        mPersonalAncDialog.show();
    }

    private void showGoldenHearingTestDialog() {
        if (mService == null || mService.getState().connState != BudsState.ConnState.CONNECTED) {
            Toast.makeText(this, "Connect to earbuds first", Toast.LENGTH_SHORT).show();
            return;
        }

        View view = getLayoutInflater().inflate(R.layout.dialog_golden_hearing_test, null);

        TextView tvStep = view.findViewById(R.id.tv_test_step);
        TextView tvEarBadge = view.findViewById(R.id.tv_test_ear_badge);
        ProgressBar pbProgress = view.findViewById(R.id.pb_test_progress);
        TextView tvFreq = view.findViewById(R.id.tv_test_freq);
        TextView tvPrompt = view.findViewById(R.id.tv_test_prompt);
        TextView tvDbVal = view.findViewById(R.id.tv_test_db_val);
        Button btnDbDown = view.findViewById(R.id.btn_test_db_down);
        Button btnDbUp = view.findViewById(R.id.btn_test_db_up);
        Button btnReplay = view.findViewById(R.id.btn_test_replay);
        Button btnHeard = view.findViewById(R.id.btn_test_heard);

        View llTestingPanel = view.findViewById(R.id.ll_test_testing_panel);
        View llResultsPanel = view.findViewById(R.id.ll_test_results_panel);
        TextView tvResultLeft = view.findViewById(R.id.tv_result_left_summary);
        TextView tvResultRight = view.findViewById(R.id.tv_result_right_summary);
        Button btnApplyDsp = view.findViewById(R.id.btn_test_apply_dsp);
        Button btnCancel = view.findViewById(R.id.btn_test_cancel);

        final String[] FREQ_NAMES = {"250 Hz", "500 Hz", "1000 Hz", "2000 Hz", "4000 Hz", "8000 Hz"};
        final int[] DB_STEPS = {-55, -49, -41, -35, -25, -19, -11, -5, 3, 7, 13, 17};
        final List<RealmeProtocol.HearingEnhanceNode> testNodes = new ArrayList<>();
        final int[] currentStep = {0}; // 0 to 11
        final int[] currentDbIdx = {4}; // -25 dB default starting node

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setView(view)
            .setCancelable(true)
            .create();
        mGoldenHearingDialog = dialog;

        Runnable updateUiAndPlayTone = new Runnable() {
            @Override
            public void run() {
                int step = currentStep[0];
                int ear = (step < 6) ? 1 : 2; // 1 = Left, 2 = Right
                int band = (step % 6) + 1;    // 1 to 6
                String earName = (ear == 1) ? "Left Ear" : "Right Ear";

                if (tvStep != null) tvStep.setText("Step " + (step + 1) + " of 12");
                if (tvEarBadge != null) {
                    tvEarBadge.setText(ear == 1 ? "🎧 Left Ear" : "🎧 Right Ear");
                    tvEarBadge.setTextColor(getColor(ear == 1 ? R.color.primary : R.color.info));
                }
                if (pbProgress != null) pbProgress.setProgress(step + 1);
                if (tvFreq != null) tvFreq.setText(FREQ_NAMES[band - 1]);
                if (tvPrompt != null) tvPrompt.setText("Can you hear the soft tone playing in your " + earName.toLowerCase() + "?");
                if (tvDbVal != null) tvDbVal.setText(DB_STEPS[currentDbIdx[0]] + " dB");

                if (mService != null) {
                    mService.playHearingTone(ear, band, DB_STEPS[currentDbIdx[0]]);
                }
            }
        };

        if (btnDbDown != null) {
            btnDbDown.setOnClickListener(v -> {
                if (currentDbIdx[0] > 0) {
                    currentDbIdx[0]--;
                    int step = currentStep[0];
                    int ear = (step < 6) ? 1 : 2;
                    int band = (step % 6) + 1;
                    if (tvDbVal != null) tvDbVal.setText(DB_STEPS[currentDbIdx[0]] + " dB");
                    if (mService != null) mService.playHearingTone(ear, band, DB_STEPS[currentDbIdx[0]]);
                }
            });
        }

        if (btnDbUp != null) {
            btnDbUp.setOnClickListener(v -> {
                if (currentDbIdx[0] < DB_STEPS.length - 1) {
                    currentDbIdx[0]++;
                    int step = currentStep[0];
                    int ear = (step < 6) ? 1 : 2;
                    int band = (step % 6) + 1;
                    if (tvDbVal != null) tvDbVal.setText(DB_STEPS[currentDbIdx[0]] + " dB");
                    if (mService != null) mService.playHearingTone(ear, band, DB_STEPS[currentDbIdx[0]]);
                }
            });
        }

        if (btnReplay != null) {
            btnReplay.setOnClickListener(v -> {
                int step = currentStep[0];
                int ear = (step < 6) ? 1 : 2;
                int band = (step % 6) + 1;
                if (mService != null) mService.playHearingTone(ear, band, DB_STEPS[currentDbIdx[0]]);
            });
        }

        if (btnHeard != null) {
            btnHeard.setOnClickListener(v -> {
                int step = currentStep[0];
                int ear = (step < 6) ? 1 : 2;
                int band = (step % 6) + 1;
                int chosenDb = DB_STEPS[currentDbIdx[0]];

                testNodes.add(new RealmeProtocol.HearingEnhanceNode(ear, band, chosenDb));
                if (mService != null) mService.pauseHearingTone();

                if (step < 11) {
                    currentStep[0]++;
                    currentDbIdx[0] = 4; // Reset to -25 dB for next frequency band
                    updateUiAndPlayTone.run();
                } else {
                    // All 12 steps complete! Show Results view
                    if (llTestingPanel != null) llTestingPanel.setVisibility(View.GONE);
                    if (llResultsPanel != null) llResultsPanel.setVisibility(View.VISIBLE);

                    int sumL = 0, sumR = 0;
                    for (int i = 0; i < 6; i++) sumL += testNodes.get(i).dbValue;
                    for (int i = 6; i < 12; i++) sumR += testNodes.get(i).dbValue;
                    int avgL = sumL / 6;
                    int avgR = sumR / 6;
                    if (tvResultLeft != null) tvResultLeft.setText(String.format("6 bands (Avg: %+d dB)", avgL));
                    if (tvResultRight != null) tvResultRight.setText(String.format("6 bands (Avg: %+d dB)", avgR));
                }
            });
        }

        if (btnApplyDsp != null) {
            btnApplyDsp.setOnClickListener(v -> {
                if (mService != null) {
                    int uniqueId = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
                    mService.commitHearingProfile(uniqueId, testNodes);
                    if (swGoldenSound != null) swGoldenSound.setChecked(true);
                }
                dialog.dismiss();
                Toast.makeText(MainActivity.this, "Personalized Golden Sound profile applied to earbuds DSP!", Toast.LENGTH_LONG).show();
            });
        }

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.setOnDismissListener(d -> {
            if (mService != null) {
                mService.stopHearingDetection();
            }
            mGoldenHearingDialog = null;
        });

        dialog.show();
        updateUiAndPlayTone.run();
    }
}

