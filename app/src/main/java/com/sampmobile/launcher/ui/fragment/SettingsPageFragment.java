package com.sampmobile.launcher.ui.fragment;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.joom.paranoid.Obfuscate;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.sampmobile.launcher.BuildConfig;
import com.sampmobile.launcher.R;
import com.sampmobile.launcher.ui.GameDataImportDialog;
import com.sampmobile.launcher.ui.widget.GtaOptionView;
import com.sampmobile.launcher.ui.widget.GtaSaSliderView;
import com.sampmobile.launcher.ui.widget.GtaTabStrip;
import com.sampmobile.launcher.utils.GameDataImporter;
import com.sampmobile.launcher.utils.LauncherThemeManager;
import com.sampmobile.launcher.utils.Utils;

@Obfuscate
public class SettingsPageFragment extends Fragment implements LauncherThemeManager.ThemeListener {

    private static final int CAT_MULTIPLAYER = 0;
    private static final int CAT_GRAPHICS    = 1;
    private static final int CAT_CAMERA      = 2;
    private static final int CAT_CONTROLS    = 3;
    private static final int CAT_AUDIO       = 4;
    private static final int CAT_HUD_CHAT    = 5;
    private static final int CAT_SCREENSHOTS = 6;
    private static final int CAT_LOGS        = 7;
    private static final int CAT_HELP_ABOUT  = 8;

    private static final String[] CATEGORY_TITLES = {
            "Multiplayer",
            "Graphics",
            "Camera",
            "Controls",
            "Audio",
            "HUD & Chat",
            "Screenshots",
            "Logs",
            "Help & About"
    };

    private int currentCategory = CAT_MULTIPLAYER;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private View rootView;

    private View[] categoryPanels;

    private EditText et_settings_nickname;
    private GtaOptionView samp_version, charset, fps_limit;
    private MaterialAutoCompleteTextView game_version;
    private GtaOptionView dropdown_aspect_ratio, dropdown_visual_fx, dropdown_shadows, dropdown_car_reflections, dropdown_traffic_mode;
    private GtaOptionView dropdown_ped_cam_zoom, dropdown_veh_cam_height;
    private GtaOptionView dropdown_targeting_mode, dropdown_touch_steering, dropdown_touch_layout, dropdown_accelerometer;
    private GtaOptionView dropdown_radio_station, dropdown_voice_mic_mode;
    private GtaOptionView dropdown_crosshair_style, dropdown_font_family;

    private TextView btn_gfx_preset_low, btn_gfx_preset_med, btn_gfx_preset_high, btn_gfx_preset_ultra;
    private TextView btn_open_hud_editor, btn_reset_hud_editor;
    private TextView tv_gamedata_status, btn_import_gamedata_zip;

    private final ActivityResultLauncher<String[]> gameDataZipPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && isAdded()) {
                    GameDataImportDialog.startImport(requireActivity(), uri, this::refreshGameDataStatus);
                }
            });

    private Switch voice, timestamp, fullscreen, displayfps, systemkeyboard;
    private Switch modify_files, fastconnect;
    private Switch headmove_switch, dlmodels_switch, switch_invert_look, switch_auto_climb;
    private Switch switch_frame_limiter, switch_free_cam, switch_first_person_look;
    private Switch switch_bike_steering, switch_vibration, switch_radio_autotune;
    private Switch switch_km_enabled, switch_joypad_invert_x, switch_joypad_invert_y;
    private Switch switch_voice_mic_enable, switch_voice_speaker_list, switch_voice_balancer, switch_voice_filter;
    private Switch switch_show_gta_hud, switch_show_radar, switch_radar_tap_map, switch_show_nametag_weapon;
    private Switch switch_show_death_window, switch_show_nametags, switch_show_button_panel;
    private Switch switch_show_screenshot_btn, switch_gta_subtitles, switch_chat_shadow;

    private View restore_button;
    private View chat_minus, chat_plus;
    private TextView chat_strings;

    private GtaSaSliderView slider_theme_hue;
    private TextView tv_theme_hue_val;

    private GtaSaSliderView font_size_slider, chatposx_slider, chatposy_slider, chatsizex_slider, chatsizey_slider;
    private TextView font_size_value, chatposx_value, chatposy_value, chatsizex_value, chatsizey_value;

    private GtaSaSliderView slider_resolution, slider_draw_distance, slider_brightness;
    private TextView tv_resolution_val, tv_draw_distance_val, tv_brightness_val;

    private GtaSaSliderView slider_cam_sens_x, slider_cam_sens_y, slider_cam_sens_foot, slider_cam_sens_veh, slider_cam_sens_aim;
    private TextView tv_cam_sens_x_val, tv_cam_sens_y_val, tv_cam_sens_foot_val, tv_cam_sens_veh_val, tv_cam_sens_aim_val;

    private GtaSaSliderView slider_joystick_size, slider_shoot_threshold, slider_analog_sens, slider_flick_sens;
    private TextView tv_joystick_size_val, tv_shoot_threshold_val, tv_analog_sens_val, tv_flick_sens_val;

    private GtaSaSliderView slider_sfx_volume, slider_music_volume, slider_voice_volume, slider_voice_mic_volume, slider_voice_btn_size;
    private TextView tv_sfx_volume_val, tv_music_volume_val, tv_voice_volume_val, tv_voice_mic_volume_val, tv_voice_btn_size_val;

    private GtaSaSliderView slider_nametag_size, slider_textlabel_size;
    private TextView tv_nametag_size_val, tv_textlabel_size_val;

    // Screenshots
    private TextView btn_ss_mode_hud, btn_ss_mode_game, tv_screenshots_summary, tv_screenshots_empty;
    private RecyclerView rv_screenshots;
    private final List<File> screenshotFiles = new ArrayList<>();
    private ScreenshotAdapter screenshotAdapter;

    // Logs / feedback
    private TextView tv_diag_status_title, tv_diag_status_desc;

    // Help & About
    private TextView tv_help_mods_body, tv_help_faq_body, tv_help_commands;
    private TextView tv_about_version_line, tv_about_summary;

    private SharedPreferences settings_prefs;
    private RelativeLayout game_version_layout;

    private static final String[] SAMP_VERSION_ITEMS = {"0.3.7", "0.3.7-R4", "0.3.7-R5", "0.3.DL-R1"};
    private static final String[] CHARSET_ITEMS = {"GBK", "UTF-8", "BIG5", "CP1251"};
    private static final String[] FPS_ITEMS = {"Unlimited", "30", "45", "60", "75", "90", "120", "144"};
    private static final int[] FPS_VALUES = {0, 30, 45, 60, 75, 90, 120, 144};
    private static final String[] ASPECT_RATIO_ITEMS = {"Auto (Fit Screen)", "16:9 Widescreen", "20:9 Full Screen", "21:9 Ultrawide", "16:10 Tablet", "4:3 Classic"};
    private static final String[] VISUAL_FX_ITEMS = {"Low", "Medium", "High", "Very High"};
    private static final String[] SHADOWS_ITEMS = {"Off", "Classic", "Advanced Real-Time"};
    private static final String[] CAR_REFL_ITEMS = {"Off", "Low", "Medium", "High"};
    private static final String[] TRAFFIC_ITEMS = {"Sparse", "Moderate", "Dense"};
    private static final String[] PED_ZOOM_ITEMS = {"Near", "Standard", "Far"};
    private static final String[] VEH_CAM_ITEMS = {"Low Angle", "High Angle"};
    private static final String[] TARGETING_ITEMS = {"Lock-On Assist", "Free Aim"};
    private static final String[] STEERING_ITEMS = {"Virtual Stick", "Left/Right Buttons", "Slide Steering"};
    private static final String[] LAYOUT_ITEMS = {"Classic Layout", "Dual-Side Adaptive"};
    private static final String[] ACCEL_ITEMS = {"Off", "Light", "Strong"};
    private static final String[] RADIO_STATION_ITEMS = {
            "Radio Off", "Playback FM", "K-Rose", "K-DST", "Bounce FM",
            "SF-UR", "Radio Los Santos", "Radio X", "CSR 103.9",
            "K-Jah West", "Master Sounds", "WCTR", "Custom Music"
    };
    private static final String[] VOICE_MIC_MODE_ITEMS = {"Hold to Talk", "Tap to Toggle"};
    private static final String[] CROSSHAIR_STYLE_ITEMS = {"Original Classic", "Minimal Cross", "Center Dot", "Cross + Dot", "Hidden"};
    private static final String[] FONT_FAMILY_ITEMS = {"Default", "Classic Bold", "Custom Font"};

    private static final int[] PANEL_LAYOUTS = {
            R.layout.settings_panel_multiplayer,
            R.layout.settings_panel_graphics,
            R.layout.settings_panel_camera,
            R.layout.settings_panel_controls,
            R.layout.settings_panel_audio,
            R.layout.settings_panel_hud_chat,
            R.layout.settings_panel_screenshots,
            R.layout.settings_panel_logs,
            R.layout.settings_panel_help_about
    };

    /**
     * Inflates the settings page piecewise: the frame first, then one panel per {@link #step()}.
     * The launcher runs a step per idle slot, so pre-warming 600+ views never blocks a frame for long.
     */
    public static final class ViewBuilder {
        private final LayoutInflater inflater;
        private final View root;
        private final ViewGroup panels;
        private int next;

        public ViewBuilder(LayoutInflater inflater, ViewGroup parent) {
            this.inflater = inflater;
            this.root = inflater.inflate(R.layout.fragment_settings_page, parent, false);
            this.panels = root.findViewById(R.id.settings_panels);
        }

        /** Inflates the next panel; returns true while panels remain. */
        public boolean step() {
            if (next < PANEL_LAYOUTS.length) {
                inflater.inflate(PANEL_LAYOUTS[next++], panels, true);
            }
            return next < PANEL_LAYOUTS.length;
        }

        public View finish() {
            while (step()) {
            }
            return root;
        }
    }

    private View prebuiltView;

    public SettingsPageFragment() {
    }

    /** Hands over a page view built ahead of time by {@link ViewBuilder}. */
    public void setPrebuiltView(View view) {
        this.prebuiltView = view;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = prebuiltView != null ? prebuiltView : new ViewBuilder(inflater, container).finish();
        prebuiltView = null;
        this.rootView = view;
        settings_prefs = requireActivity().getSharedPreferences("samp_settings", Context.MODE_PRIVATE);

        initViews(view);
        setupCategoryNavigation(view);
        setupListeners(view);
        setWidgetsForSettings();
        populateHelpAndAbout();

        LauncherThemeManager.addListener(this);
        onThemeColorChanged(LauncherThemeManager.getAccentColor(requireContext()));

        return view;
    }

    public void onPageShown() {
        if (!isAdded() || settings_prefs == null) return;
        setWidgetsForSettings();
        if (currentCategory == CAT_SCREENSHOTS) {
            refreshScreenshotGallery();
        } else if (currentCategory == CAT_LOGS) {
            refreshDiagnosticStatus();
        }
    }

    @Override
    public void onDestroyView() {
        LauncherThemeManager.removeListener(this);
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
    }

    @Override
    public void onThemeColorChanged(int accentColor) {
        if (rootView == null || !isAdded()) return;
        LauncherThemeManager.applyThemeToTree(rootView, accentColor);
        updateGraphicsPresetUI();
        updateScreenshotModeUI();
        updateHudEditorButtonUI();
        if (screenshotAdapter != null) {
            screenshotAdapter.notifyDataSetChanged();
        }
    }

    private void initViews(View view) {

        et_settings_nickname = view.findViewById(R.id.et_settings_nickname);
        samp_version = view.findViewById(R.id.samp_version);
        game_version = view.findViewById(R.id.game_version);
        charset = view.findViewById(R.id.charset);
        game_version_layout = view.findViewById(R.id.game_version_layout);

        slider_theme_hue = view.findViewById(R.id.slider_theme_hue);
        tv_theme_hue_val = view.findViewById(R.id.tv_theme_hue_val);
        if (slider_theme_hue != null) {
            slider_theme_hue.setRainbowMode(true);
        }

        btn_gfx_preset_low = view.findViewById(R.id.btn_gfx_preset_low);
        btn_gfx_preset_med = view.findViewById(R.id.btn_gfx_preset_med);
        btn_gfx_preset_high = view.findViewById(R.id.btn_gfx_preset_high);
        btn_gfx_preset_ultra = view.findViewById(R.id.btn_gfx_preset_ultra);

        btn_open_hud_editor = view.findViewById(R.id.btn_open_hud_editor);
        btn_reset_hud_editor = view.findViewById(R.id.btn_reset_hud_editor);

        dropdown_aspect_ratio = view.findViewById(R.id.dropdown_aspect_ratio);
        dropdown_visual_fx = view.findViewById(R.id.dropdown_visual_fx);
        dropdown_shadows = view.findViewById(R.id.dropdown_shadows);
        dropdown_car_reflections = view.findViewById(R.id.dropdown_car_reflections);
        dropdown_traffic_mode = view.findViewById(R.id.dropdown_traffic_mode);
        dropdown_ped_cam_zoom = view.findViewById(R.id.dropdown_ped_cam_zoom);
        dropdown_veh_cam_height = view.findViewById(R.id.dropdown_veh_cam_height);
        dropdown_targeting_mode = view.findViewById(R.id.dropdown_targeting_mode);
        dropdown_touch_steering = view.findViewById(R.id.dropdown_touch_steering);
        dropdown_touch_layout = view.findViewById(R.id.dropdown_touch_layout);
        dropdown_accelerometer = view.findViewById(R.id.dropdown_accelerometer);
        dropdown_radio_station = view.findViewById(R.id.dropdown_radio_station);
        dropdown_voice_mic_mode = view.findViewById(R.id.dropdown_voice_mic_mode);
        dropdown_crosshair_style = view.findViewById(R.id.dropdown_crosshair_style);
        dropdown_font_family = view.findViewById(R.id.dropdown_font_family);

        voice = view.findViewById(R.id.voice_switch);
        timestamp = view.findViewById(R.id.timestamp_switch);
        fullscreen = view.findViewById(R.id.fullscreen_switch);
        displayfps = view.findViewById(R.id.displayfps_switch);
        systemkeyboard = view.findViewById(R.id.systemkeyboard_switch);
        modify_files = view.findViewById(R.id.modify_switch);
        fastconnect = view.findViewById(R.id.fastconnect_switch);

        headmove_switch = view.findViewById(R.id.headmove_switch);
        dlmodels_switch = view.findViewById(R.id.dlmodels_switch);
        switch_invert_look = view.findViewById(R.id.switch_invert_look);
        switch_auto_climb = view.findViewById(R.id.switch_auto_climb);
        switch_frame_limiter = view.findViewById(R.id.switch_frame_limiter);
        switch_free_cam = view.findViewById(R.id.switch_free_cam);
        switch_first_person_look = view.findViewById(R.id.switch_first_person_look);
        switch_bike_steering = view.findViewById(R.id.switch_bike_steering);
        switch_vibration = view.findViewById(R.id.switch_vibration);
        switch_radio_autotune = view.findViewById(R.id.switch_radio_autotune);

        switch_km_enabled = view.findViewById(R.id.switch_km_enabled);
        switch_joypad_invert_x = view.findViewById(R.id.switch_joypad_invert_x);
        switch_joypad_invert_y = view.findViewById(R.id.switch_joypad_invert_y);

        switch_voice_mic_enable = view.findViewById(R.id.switch_voice_mic_enable);
        switch_voice_speaker_list = view.findViewById(R.id.switch_voice_speaker_list);
        switch_voice_balancer = view.findViewById(R.id.switch_voice_balancer);
        switch_voice_filter = view.findViewById(R.id.switch_voice_filter);

        switch_show_gta_hud = view.findViewById(R.id.switch_show_gta_hud);
        switch_show_radar = view.findViewById(R.id.switch_show_radar);
        switch_radar_tap_map = view.findViewById(R.id.switch_radar_tap_map);
        switch_show_nametag_weapon = view.findViewById(R.id.switch_show_nametag_weapon);
        switch_show_death_window = view.findViewById(R.id.switch_show_death_window);
        switch_show_nametags = view.findViewById(R.id.switch_show_nametags);
        switch_show_button_panel = view.findViewById(R.id.switch_show_button_panel);
        switch_show_screenshot_btn = view.findViewById(R.id.switch_show_screenshot_btn);
        switch_gta_subtitles = view.findViewById(R.id.switch_gta_subtitles);
        switch_chat_shadow = view.findViewById(R.id.switch_chat_shadow);

        restore_button = view.findViewById(R.id.restore_button);
        chat_minus = view.findViewById(R.id.chat_minus);
        chat_strings = view.findViewById(R.id.chat_strings);
        chat_plus = view.findViewById(R.id.chat_plus);
        fps_limit = view.findViewById(R.id.fps_limit);

        font_size_slider = view.findViewById(R.id.fontsize_slider);
        font_size_value = view.findViewById(R.id.fontsize_value);
        chatposx_slider = view.findViewById(R.id.chatposx_slider);
        chatposx_value = view.findViewById(R.id.chatposx_value);
        chatposy_slider = view.findViewById(R.id.chatposy_slider);
        chatposy_value = view.findViewById(R.id.chatposy_value);
        chatsizex_slider = view.findViewById(R.id.chatsizex_slider);
        chatsizex_value = view.findViewById(R.id.chatsizex_value);
        chatsizey_slider = view.findViewById(R.id.chatsizey_slider);
        chatsizey_value = view.findViewById(R.id.chatsizey_value);

        slider_resolution = view.findViewById(R.id.slider_resolution);
        tv_resolution_val = view.findViewById(R.id.tv_resolution_val);
        slider_draw_distance = view.findViewById(R.id.slider_draw_distance);
        tv_draw_distance_val = view.findViewById(R.id.tv_draw_distance_val);
        slider_brightness = view.findViewById(R.id.slider_brightness);
        tv_brightness_val = view.findViewById(R.id.tv_brightness_val);

        slider_cam_sens_x = view.findViewById(R.id.slider_cam_sens_x);
        tv_cam_sens_x_val = view.findViewById(R.id.tv_cam_sens_x_val);
        slider_cam_sens_y = view.findViewById(R.id.slider_cam_sens_y);
        tv_cam_sens_y_val = view.findViewById(R.id.tv_cam_sens_y_val);
        slider_cam_sens_foot = view.findViewById(R.id.slider_cam_sens_foot);
        tv_cam_sens_foot_val = view.findViewById(R.id.tv_cam_sens_foot_val);
        slider_cam_sens_veh = view.findViewById(R.id.slider_cam_sens_veh);
        tv_cam_sens_veh_val = view.findViewById(R.id.tv_cam_sens_veh_val);
        slider_cam_sens_aim = view.findViewById(R.id.slider_cam_sens_aim);
        tv_cam_sens_aim_val = view.findViewById(R.id.tv_cam_sens_aim_val);

        slider_joystick_size = view.findViewById(R.id.slider_joystick_size);
        tv_joystick_size_val = view.findViewById(R.id.tv_joystick_size_val);
        slider_shoot_threshold = view.findViewById(R.id.slider_shoot_threshold);
        tv_shoot_threshold_val = view.findViewById(R.id.tv_shoot_threshold_val);
        slider_analog_sens = view.findViewById(R.id.slider_analog_sens);
        tv_analog_sens_val = view.findViewById(R.id.tv_analog_sens_val);
        slider_flick_sens = view.findViewById(R.id.slider_flick_sens);
        tv_flick_sens_val = view.findViewById(R.id.tv_flick_sens_val);

        slider_sfx_volume = view.findViewById(R.id.slider_sfx_volume);
        tv_sfx_volume_val = view.findViewById(R.id.tv_sfx_volume_val);
        slider_music_volume = view.findViewById(R.id.slider_music_volume);
        tv_music_volume_val = view.findViewById(R.id.tv_music_volume_val);
        slider_voice_volume = view.findViewById(R.id.slider_voice_volume);
        tv_voice_volume_val = view.findViewById(R.id.tv_voice_volume_val);
        slider_voice_mic_volume = view.findViewById(R.id.slider_voice_mic_volume);
        tv_voice_mic_volume_val = view.findViewById(R.id.tv_voice_mic_volume_val);
        slider_voice_btn_size = view.findViewById(R.id.slider_voice_btn_size);
        tv_voice_btn_size_val = view.findViewById(R.id.tv_voice_btn_size_val);

        slider_nametag_size = view.findViewById(R.id.slider_nametag_size);
        tv_nametag_size_val = view.findViewById(R.id.tv_nametag_size_val);
        slider_textlabel_size = view.findViewById(R.id.slider_textlabel_size);
        tv_textlabel_size_val = view.findViewById(R.id.tv_textlabel_size_val);

        // Screenshots
        btn_ss_mode_hud = view.findViewById(R.id.btn_ss_mode_hud);
        btn_ss_mode_game = view.findViewById(R.id.btn_ss_mode_game);
        tv_screenshots_summary = view.findViewById(R.id.tv_screenshots_summary);
        tv_screenshots_empty = view.findViewById(R.id.tv_screenshots_empty);
        rv_screenshots = view.findViewById(R.id.rv_screenshots);
        rv_screenshots.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        screenshotAdapter = new ScreenshotAdapter();
        rv_screenshots.setAdapter(screenshotAdapter);

        // Logs / feedback
        tv_diag_status_title = view.findViewById(R.id.tv_diag_status_title);
        tv_diag_status_desc = view.findViewById(R.id.tv_diag_status_desc);

        // Help & About
        tv_help_mods_body = view.findViewById(R.id.tv_help_mods_body);
        tv_help_faq_body = view.findViewById(R.id.tv_help_faq_body);
        tv_help_commands = view.findViewById(R.id.tv_help_commands);
        tv_about_version_line = view.findViewById(R.id.tv_about_version_line);
        tv_about_summary = view.findViewById(R.id.tv_about_summary);

        // Game data one-tap import
        tv_gamedata_status = view.findViewById(R.id.tv_gamedata_status);
        btn_import_gamedata_zip = view.findViewById(R.id.btn_import_gamedata_zip);
        if (btn_import_gamedata_zip != null) {
            btn_import_gamedata_zip.setOnClickListener(v ->
                    gameDataZipPicker.launch(new String[]{"application/zip", "application/octet-stream", "*/*"}));
        }
        refreshGameDataStatus();
    }

    private void refreshGameDataStatus() {
        if (tv_gamedata_status == null || !isAdded()) return;
        List<String> missing = GameDataImporter.findMissingCoreFiles(requireContext().getExternalFilesDir(null));
        if (missing.isEmpty()) {
            tv_gamedata_status.setText("Status: game data ready (pick a .zip anytime to re-import)");
        } else {
            tv_gamedata_status.setText("Status: not ready, missing " + String.join("、", missing));
        }
    }

    private void setupCategoryNavigation(View view) {
        categoryPanels = new View[]{
                view.findViewById(R.id.panel_multiplayer),
                view.findViewById(R.id.panel_graphics),
                view.findViewById(R.id.panel_camera),
                view.findViewById(R.id.panel_controls),
                view.findViewById(R.id.panel_audio),
                view.findViewById(R.id.panel_hud_chat),
                view.findViewById(R.id.panel_screenshots),
                view.findViewById(R.id.panel_logs),
                view.findViewById(R.id.panel_help_about)
        };

        GtaTabStrip tabs = view.findViewById(R.id.settings_tabs);
        tabs.setTabs(CATEGORY_TITLES);
        tabs.setOnTabSelectedListener((index, reselected) -> {
            if (reselected) {
                if (categoryPanels[index] instanceof android.widget.ScrollView) {
                    ((android.widget.ScrollView) categoryPanels[index]).smoothScrollTo(0, 0);
                }
                return;
            }
            switchCategory(index);
            View panel = categoryPanels[index];
            panel.animate().cancel();
            panel.setAlpha(0f);
            panel.setTranslationY(8f * getResources().getDisplayMetrics().density);
            panel.animate().alpha(1f).translationY(0f).setDuration(180).start();
        });
        switchCategory(CAT_MULTIPLAYER);
    }

    private void switchCategory(int catIdx) {
        currentCategory = catIdx;

        for (int i = 0; i < categoryPanels.length; i++) {
            categoryPanels[i].setVisibility((i == catIdx) ? View.VISIBLE : View.GONE);
        }

        if (catIdx == CAT_SCREENSHOTS) {
            refreshScreenshotGallery();
        } else if (catIdx == CAT_LOGS) {
            refreshDiagnosticStatus();
        } else if (catIdx == CAT_HELP_ABOUT) {
            populateHelpAndAbout();
        }
    }

    private void setupListeners(View view) {
        et_settings_nickname.setText(settings_prefs.getString("nick_name", "samp_player"));
        et_settings_nickname.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String nick = s.toString().trim();
                if (!nick.isEmpty()) {
                    savePreference("nick_name", nick);
                }
            }
        });

        // Launcher theme presets and custom slider
        int[][] themePresets = {
                {R.id.btn_theme_gold, 38},
                {R.id.btn_theme_cyan, 186},
                {R.id.btn_theme_green, 145},
                {R.id.btn_theme_red, 355},
                {R.id.btn_theme_purple, 271},
                {R.id.btn_theme_blue, 216}
        };
        for (int[] preset : themePresets) {
            View btn = view.findViewById(preset[0]);
            final int hue = preset[1];
            if (btn != null) {
                btn.setOnClickListener(v -> {
                    if (slider_theme_hue != null) slider_theme_hue.setValue(hue);
                    if (tv_theme_hue_val != null) tv_theme_hue_val.setText(hue + "°");
                    LauncherThemeManager.setHue(requireContext(), hue);
                });
            }
        }
        if (slider_theme_hue != null) {
            int savedHue = LauncherThemeManager.getHue(requireContext());
            slider_theme_hue.setValue(savedHue);
            if (tv_theme_hue_val != null) tv_theme_hue_val.setText(savedHue + "°");
            slider_theme_hue.addOnChangeListener((s, value, fromUser) -> {
                int hue = Math.round(value);
                if (tv_theme_hue_val != null) tv_theme_hue_val.setText(hue + "°");
                if (fromUser) {
                    LauncherThemeManager.setHue(requireContext(), hue);
                }
            });
        }

        bindIndexedDropdown(samp_version, SAMP_VERSION_ITEMS, "samp_version", 3);

        ArrayAdapter<String> charsetAdapter = createDropdownAdapter(CHARSET_ITEMS);
        charset.setAdapter(charsetAdapter);
        charset.setThreshold(0);
        charset.setText(settings_prefs.getString("charset", "GBK"), false);
        charset.setOnClickListener(v -> charset.showDropDown());
        charset.setOnItemClickListener((adapterView, v, i, l) -> savePreference("charset", CHARSET_ITEMS[i]));

        // FPS cap (default 0 = unlimited)
        ArrayAdapter<String> fpsAdapter = createDropdownAdapter(FPS_ITEMS);
        fps_limit.setAdapter(fpsAdapter);
        fps_limit.setThreshold(0);
        fps_limit.setText(fpsValueToLabel(settings_prefs.getInt("fps_limit", 0)), false);
        fps_limit.setOnClickListener(v -> fps_limit.showDropDown());
        fps_limit.setOnItemClickListener((adapterView, v, i, l) -> {
            if (i >= 0 && i < FPS_VALUES.length) {
                savePreference("fps_limit", FPS_VALUES[i]);
            }
        });

        savePreference("game_version", 0);
        if (game_version_layout != null) {
            game_version_layout.setVisibility(View.GONE);
        }

        bindIndexedDropdown(dropdown_aspect_ratio, ASPECT_RATIO_ITEMS, "aspect_ratio", 0);
        bindIndexedDropdownWithPresetSync(dropdown_visual_fx, VISUAL_FX_ITEMS, "gta_visual_fx", 2);
        bindIndexedDropdownWithPresetSync(dropdown_shadows, SHADOWS_ITEMS, "gta_shadows", 1);
        bindIndexedDropdownWithPresetSync(dropdown_car_reflections, CAR_REFL_ITEMS, "gta_car_reflections", 2);
        bindIndexedDropdown(dropdown_traffic_mode, TRAFFIC_ITEMS, "gta_traffic_mode", 2);
        bindIndexedDropdown(dropdown_veh_cam_height, VEH_CAM_ITEMS, "veh_cam_height", 1);
        bindIndexedDropdown(dropdown_targeting_mode, TARGETING_ITEMS, "targeting_mode", 0);
        bindIndexedDropdown(dropdown_touch_steering, STEERING_ITEMS, "touch_steering", 0);
        bindIndexedDropdown(dropdown_touch_layout, LAYOUT_ITEMS, "touch_layout", 0);
        bindIndexedDropdown(dropdown_accelerometer, ACCEL_ITEMS, "accelerometer", 0);
        bindIndexedDropdown(dropdown_radio_station, RADIO_STATION_ITEMS, "radio_station", 0);
        bindIndexedDropdown(dropdown_voice_mic_mode, VOICE_MIC_MODE_ITEMS, "voice_mic_mode", 0);
        bindIndexedDropdown(dropdown_crosshair_style, CROSSHAIR_STYLE_ITEMS, "crosshair_style", 0);
        bindIndexedDropdown(dropdown_font_family, FONT_FAMILY_ITEMS, "font_family", 0);

        // On-foot camera distance 1..3
        ArrayAdapter<String> pedZoomAdapter = createDropdownAdapter(PED_ZOOM_ITEMS);
        dropdown_ped_cam_zoom.setAdapter(pedZoomAdapter);
        dropdown_ped_cam_zoom.setThreshold(0);
        int zoomIdx = Math.min(Math.max(settings_prefs.getInt("ped_cam_zoom", 2) - 1, 0), PED_ZOOM_ITEMS.length - 1);
        dropdown_ped_cam_zoom.setText(PED_ZOOM_ITEMS[zoomIdx], false);
        dropdown_ped_cam_zoom.setOnClickListener(v -> dropdown_ped_cam_zoom.showDropDown());
        dropdown_ped_cam_zoom.setOnItemClickListener((av, v, i, l) -> savePreference("ped_cam_zoom", i + 1));

        // Four graphics presets
        btn_gfx_preset_low.setOnClickListener(v -> applyGraphicsPreset(0, 0, 0, 60, 40, "Battery Saver"));
        btn_gfx_preset_med.setOnClickListener(v -> applyGraphicsPreset(1, 1, 1, 80, 60, "Balanced"));
        btn_gfx_preset_high.setOnClickListener(v -> applyGraphicsPreset(2, 1, 2, 100, 75, "High Quality"));
        btn_gfx_preset_ultra.setOnClickListener(v -> applyGraphicsPreset(3, 2, 3, 100, 100, "Ultra"));

        // Custom button positions (Change Button Position)
        if (btn_open_hud_editor != null) {
            btn_open_hud_editor.setOnClickListener(v -> {
                boolean next = !settings_prefs.getBoolean("open_hud_edit_on_start", false);
                savePreference("open_hud_edit_on_start", next);
                updateHudEditorButtonUI();
                if (next) {
                    Toast.makeText(requireContext(), "On: the button editor will open next time you join (or use the HUD key / /hudedit in game)", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(requireContext(), "Auto-open button editor on join turned off", Toast.LENGTH_SHORT).show();
                }
            });
        }
        if (btn_reset_hud_editor != null) {
            btn_reset_hud_editor.setOnClickListener(v -> {
                showAlertDialog("Delete the custom button layout (Adjustable.cfg) and restore the original GTA:SA button positions?", (d, w) -> {
                    File adjFile = new File(requireContext().getExternalFilesDir(null), "Adjustable.cfg");
                    if (adjFile.exists()) {
                        adjFile.delete();
                    }
                    savePreference("open_hud_edit_on_start", false);
                    updateHudEditorButtonUI();
                    Toast.makeText(requireContext(), "Default button layout restored", Toast.LENGTH_SHORT).show();
                    d.dismiss();
                }, (d, w) -> d.dismiss());
            });
        }

        // Reset chat layout
        view.findViewById(R.id.btn_reset_chat_layout).setOnClickListener(v -> {
            savePreference("font_size", 25.0f);
            savePreference("chat_strings", 8);
            savePreference("chat_posx", 100);
            savePreference("chat_posy", 20);
            savePreference("chat_sizex", 360);
            savePreference("chat_sizey", 110);
            setWidgetsForSettings();
            Toast.makeText(requireContext(), "Chat layout and font size reset to default", Toast.LENGTH_SHORT).show();
        });

        // Screenshot mode toggle
        btn_ss_mode_hud.setOnClickListener(v -> {
            savePreference("screenshot_mode", 0);
            updateScreenshotModeUI();
            Toast.makeText(requireContext(), "Set to: With UI & Chat", Toast.LENGTH_SHORT).show();
        });
        btn_ss_mode_game.setOnClickListener(v -> {
            savePreference("screenshot_mode", 1);
            updateScreenshotModeUI();
            Toast.makeText(requireContext(), "Set to: Game Only", Toast.LENGTH_SHORT).show();
        });
        view.findViewById(R.id.btn_ss_refresh).setOnClickListener(v -> refreshScreenshotGallery());
        view.findViewById(R.id.btn_ss_clear_all).setOnClickListener(v -> confirmClearScreenshots());

        // Feedback action buttons
        view.findViewById(R.id.btn_log_refresh).setOnClickListener(v -> {
            refreshDiagnosticStatus();
            Toast.makeText(requireContext(), "Diagnostics refreshed", Toast.LENGTH_SHORT).show();
        });
        view.findViewById(R.id.btn_log_copy_report).setOnClickListener(v -> copyDiagnosticReport());
        view.findViewById(R.id.btn_log_share).setOnClickListener(v -> shareDiagnosticLogFile());
        view.findViewById(R.id.btn_log_clear).setOnClickListener(v -> confirmClearLogs());

        setupSwitchListeners();
        setupRestoreButton();
        setupChatButtons();
        setupSliders();
        updateGraphicsPresetUI();
        updateScreenshotModeUI();
        updateHudEditorButtonUI();
    }

    private String fpsValueToLabel(int fps) {
        if (fps <= 0) return "Unlimited";
        return String.valueOf(fps);
    }

    private ArrayAdapter<String> createDropdownAdapter(final String[] items) {
        return new ArrayAdapter<String>(requireContext(), R.layout.layout_setting_version, new ArrayList<>(Arrays.asList(items))) {
            private final Filter noOpFilter = new Filter() {
                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();
                    results.values = Arrays.asList(items);
                    results.count = items.length;
                    return results;
                }

                @Override
                protected void publishResults(CharSequence constraint, FilterResults results) {
                    clear();
                    addAll(items);
                    notifyDataSetChanged();
                }
            };

            @NonNull
            @Override
            public Filter getFilter() {
                return noOpFilter;
            }
        };
    }

    private void bindIndexedDropdown(GtaOptionView view, String[] items, String key, int defIdx) {
        if (view == null) return;
        ArrayAdapter<String> adapter = createDropdownAdapter(items);
        view.setAdapter(adapter);
        view.setThreshold(0);
        int idx = Math.min(Math.max(settings_prefs.getInt(key, defIdx), 0), items.length - 1);
        view.setText(items[idx], false);
        view.setOnClickListener(v -> view.showDropDown());
        view.setOnItemClickListener((av, v, i, l) -> savePreference(key, i));
    }

    private void bindIndexedDropdownWithPresetSync(GtaOptionView view, String[] items, String key, int defIdx) {
        if (view == null) return;
        ArrayAdapter<String> adapter = createDropdownAdapter(items);
        view.setAdapter(adapter);
        view.setThreshold(0);
        int idx = Math.min(Math.max(settings_prefs.getInt(key, defIdx), 0), items.length - 1);
        view.setText(items[idx], false);
        view.setOnClickListener(v -> view.showDropDown());
        view.setOnItemClickListener((av, v, i, l) -> {
            savePreference(key, i);
            updateGraphicsPresetUI();
        });
    }

    private void applyGraphicsPreset(int vfx, int shadows, int carRefl, int res, int dd, String label) {
        savePreference("gta_visual_fx", vfx);
        savePreference("gta_shadows", shadows);
        savePreference("gta_car_reflections", carRefl);
        savePreference("gta_resolution", res);
        savePreference("gta_draw_distance", dd);
        setWidgetsForSettings();
        Toast.makeText(requireContext(), "Graphics preset applied: " + label, Toast.LENGTH_SHORT).show();
    }

    private void updateGraphicsPresetUI() {
        if (btn_gfx_preset_low == null || !isAdded()) return;
        int vfx = settings_prefs.getInt("gta_visual_fx", 2);
        int shd = settings_prefs.getInt("gta_shadows", 1);
        int refl = settings_prefs.getInt("gta_car_reflections", 2);
        int res = settings_prefs.getInt("gta_resolution", 100);
        int dd = settings_prefs.getInt("gta_draw_distance", 70);

        int activePreset = -1;
        if (vfx == 0 && shd == 0 && refl == 0 && res == 60 && dd == 40) activePreset = 0;
        else if (vfx == 1 && shd == 1 && refl == 1 && res == 80 && dd == 60) activePreset = 1;
        else if (vfx == 2 && shd == 1 && refl == 2 && res == 100 && dd == 75) activePreset = 2;
        else if (vfx == 3 && shd == 2 && refl == 3 && res == 100 && dd == 100) activePreset = 3;

        TextView[] btns = {btn_gfx_preset_low, btn_gfx_preset_med, btn_gfx_preset_high, btn_gfx_preset_ultra};
        int accentColor = LauncherThemeManager.getAccentColor(requireContext());
        int colorOnAccent = requireContext().getResources().getColor(R.color.launcher_on_accent);
        int colorText = requireContext().getResources().getColor(R.color.launcher_text);

        for (int i = 0; i < btns.length; i++) {
            boolean selected = (i == activePreset);
            btns[i].setBackgroundResource(selected ? R.drawable.launcher_btn_primary : R.drawable.launcher_btn_outline);
            btns[i].setBackgroundTintList(selected ? ColorStateList.valueOf(accentColor) : null);
            btns[i].setTextColor(selected ? colorOnAccent : colorText);
        }
    }

    private void updateHudEditorButtonUI() {
        if (btn_open_hud_editor == null || !isAdded()) return;
        boolean scheduled = settings_prefs.getBoolean("open_hud_edit_on_start", false);
        int accentColor = LauncherThemeManager.getAccentColor(requireContext());
        btn_open_hud_editor.setBackgroundTintList(ColorStateList.valueOf(accentColor));
        btn_open_hud_editor.setText(scheduled
                ? "✓ Scheduled: button editor opens next time you join"
                : "Open Button Editor on Join");
    }

    private void setupSliders() {
        bindSlider(font_size_slider, font_size_value, "font_size", 25, true, "", false);
        bindSlider(chatposx_slider, chatposx_value, "chat_posx", 100, false, "", false);
        bindSlider(chatposy_slider, chatposy_value, "chat_posy", 20, false, "", false);
        bindSlider(chatsizex_slider, chatsizex_value, "chat_sizex", 360, false, "", false);
        bindSlider(chatsizey_slider, chatsizey_value, "chat_sizey", 110, false, "", false);

        bindSlider(slider_resolution, tv_resolution_val, "gta_resolution", 100, false, "%", true);
        bindSlider(slider_draw_distance, tv_draw_distance_val, "gta_draw_distance", 70, false, "%", true);
        bindSlider(slider_brightness, tv_brightness_val, "gta_brightness", 60, false, "%", false);

        bindSlider(slider_cam_sens_x, tv_cam_sens_x_val, "cam_sens_x", 50, false, "%", false);
        bindSlider(slider_cam_sens_y, tv_cam_sens_y_val, "cam_sens_y", 50, false, "%", false);
        bindSlider(slider_cam_sens_foot, tv_cam_sens_foot_val, "cam_sens_foot", 100, false, "%", false);
        bindSlider(slider_cam_sens_veh, tv_cam_sens_veh_val, "cam_sens_veh", 100, false, "%", false);
        bindSlider(slider_cam_sens_aim, tv_cam_sens_aim_val, "cam_sens_aim", 70, false, "%", false);

        bindSlider(slider_joystick_size, tv_joystick_size_val, "joystick_size", 100, false, "%", false);
        bindSlider(slider_shoot_threshold, tv_shoot_threshold_val, "shoot_threshold", 50, false, "%", false);
        bindSlider(slider_analog_sens, tv_analog_sens_val, "analog_sensitivity", 50, false, "%", false);
        bindSlider(slider_flick_sens, tv_flick_sens_val, "flick_sensitivity", 50, false, "%", false);

        bindSlider(slider_sfx_volume, tv_sfx_volume_val, "sfx_volume", 80, false, "%", false);
        bindSlider(slider_music_volume, tv_music_volume_val, "music_volume", 80, false, "%", false);
        bindSlider(slider_voice_volume, tv_voice_volume_val, "voice_volume", 100, false, "%", false);
        bindSlider(slider_voice_mic_volume, tv_voice_mic_volume_val, "voice_mic_volume", 75, false, "%", false);
        bindSlider(slider_voice_btn_size, tv_voice_btn_size_val, "voice_btn_size", 100, false, "%", false);

        bindSlider(slider_nametag_size, tv_nametag_size_val, "nametag_size", 100, false, "%", false);
        bindSlider(slider_textlabel_size, tv_textlabel_size_val, "textlabel_size", 100, false, "%", false);
    }

    private void bindSlider(GtaSaSliderView slider, TextView valueView, String key, int def,
                            boolean asFloat, String suffix, boolean syncPreset) {
        if (slider == null || valueView == null) return;
        slider.clearOnChangeListeners();
        slider.addOnChangeListener((s, value, fromUser) -> {
            valueView.setText(Math.round(value) + suffix);
            if (fromUser) {
                if (asFloat) savePreference(key, value);
                else savePreference(key, Math.round(value));
                if (syncPreset) {
                    updateGraphicsPresetUI();
                }
            }
        });
        syncSlider(slider, valueView, key, def, asFloat, suffix);
    }

    private void syncSlider(GtaSaSliderView slider, TextView valueView, String key, int def, boolean asFloat, String suffix) {
        if (slider == null || valueView == null) return;
        float current = asFloat ? settings_prefs.getFloat(key, def) : settings_prefs.getInt(key, def);
        float clamped = Math.min(Math.max(current, slider.getValueFrom()), slider.getValueTo());
        float step = slider.getStepSize();
        if (step > 0) {
            clamped = slider.getValueFrom() + Math.round((clamped - slider.getValueFrom()) / step) * step;
            clamped = Math.min(Math.max(clamped, slider.getValueFrom()), slider.getValueTo());
        }
        slider.setValue(clamped);
        valueView.setText(Math.round(clamped) + suffix);
    }

    private boolean getDefaultBool(String key) {
        switch (key) {
            case "system_keyboard":
            case "head_move":
            case "auto_climb":
            case "dl_custom_models":
            case "first_person_look":
            case "vibration":
            case "km_enabled":
            case "radio_autotune":
            case "voice_mic_enable":
            case "voice_filter":
            case "voice_speaker_list":
            case "show_gta_hud":
            case "show_radar":
            case "radar_tap_map":
            case "show_death_window":
            case "show_nametags":
            case "show_button_panel":
            case "show_screenshot_btn":
            case "gta_subtitles":
            case "chat_shadow":
                return true;
            default:
                return false;
        }
    }

    private Map<CompoundButton, String> buildSwitchMap() {
        Map<CompoundButton, String> map = new HashMap<>();
        map.put(systemkeyboard, "system_keyboard");
        map.put(timestamp, "timestamp");
        map.put(fullscreen, "fullscreen");
        map.put(displayfps, "display_fps");
        map.put(voice, "voice_chat");
        map.put(fastconnect, "fast_connect");
        map.put(headmove_switch, "head_move");
        map.put(dlmodels_switch, "dl_custom_models");
        map.put(switch_invert_look, "invert_look");
        map.put(switch_auto_climb, "auto_climb");
        map.put(switch_frame_limiter, "frame_limiter");
        map.put(switch_free_cam, "free_cam");
        map.put(switch_first_person_look, "first_person_look");
        map.put(switch_bike_steering, "bike_steering");
        map.put(switch_vibration, "vibration");
        map.put(switch_radio_autotune, "radio_autotune");
        map.put(switch_km_enabled, "km_enabled");
        map.put(switch_joypad_invert_x, "joypad_invert_x");
        map.put(switch_joypad_invert_y, "joypad_invert_y");
        map.put(switch_voice_mic_enable, "voice_mic_enable");
        map.put(switch_voice_speaker_list, "voice_speaker_list");
        map.put(switch_voice_balancer, "voice_balancer");
        map.put(switch_voice_filter, "voice_filter");
        map.put(switch_show_gta_hud, "show_gta_hud");
        map.put(switch_show_radar, "show_radar");
        map.put(switch_radar_tap_map, "radar_tap_map");
        map.put(switch_show_nametag_weapon, "show_nametag_weapon");
        map.put(switch_show_death_window, "show_death_window");
        map.put(switch_show_nametags, "show_nametags");
        map.put(switch_show_button_panel, "show_button_panel");
        map.put(switch_show_screenshot_btn, "show_screenshot_btn");
        map.put(switch_gta_subtitles, "gta_subtitles");
        map.put(switch_chat_shadow, "chat_shadow");
        return map;
    }

    private void setupSwitchListeners() {
        for (Map.Entry<CompoundButton, String> entry : buildSwitchMap().entrySet()) {
            setupSwitch(entry.getKey(), entry.getValue());
        }
        setupSwitchWithWarning(modify_files);
    }

    private void setupSwitch(CompoundButton switchButton, String key) {
        if (switchButton == null) return;
        switchButton.setOnCheckedChangeListener(null);
        switchButton.setChecked(settings_prefs.getBoolean(key, getDefaultBool(key)));
        switchButton.setOnCheckedChangeListener((buttonView, isChecked) -> savePreference(key, isChecked));
    }

    private void setupSwitchWithWarning(CompoundButton switchButton) {
        if (switchButton == null) return;
        switchButton.setOnCheckedChangeListener(null);
        switchButton.setChecked(settings_prefs.getBoolean("modify_files", false));

        switchButton.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked && buttonView.isPressed()) {
                showAlertDialog("With this on, the launcher skips the original-file integrity check. Turn it off if manual data edits cause problems.",
                        (dialog, which) -> dialog.dismiss(), (dialog, which) -> {
                            switchButton.setChecked(false);
                            dialog.dismiss();
                        });
            }
            savePreference("modify_files", isChecked);
        });
    }

    private void setupRestoreButton() {
        restore_button.setOnClickListener(v -> showAlertDialog("Reset all multiplayer, graphics, camera, controls, audio, and UI settings to defaults?", (dialog, which) -> {
            Utils.restoreSettings(requireContext());
            LauncherThemeManager.setHue(requireContext(), LauncherThemeManager.DEFAULT_HUE);
            setWidgetsForSettings();
            Toast.makeText(requireContext(), "All settings reset to defaults", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }, (dialog, which) -> dialog.dismiss()));
    }

    private void setupChatButtons() {
        chat_minus.setOnClickListener(v -> {
            adjustChatStrings(-1);
        });
        chat_plus.setOnClickListener(v -> {
            adjustChatStrings(1);
        });
    }

    private void adjustChatStrings(int delta) {
        int currentValue = settings_prefs.getInt("chat_strings", 8);
        int newValue = currentValue + delta;
        if (newValue < 5 || newValue > 20) return;

        chat_strings.setText(String.valueOf(newValue));
        savePreference("chat_strings", newValue);
    }

    private void setWidgetsForSettings() {
        et_settings_nickname.setText(settings_prefs.getString("nick_name", "samp_player"));

        for (Map.Entry<CompoundButton, String> entry : buildSwitchMap().entrySet()) {
            if (entry.getKey() != null) {
                entry.getKey().setChecked(settings_prefs.getBoolean(entry.getValue(), getDefaultBool(entry.getValue())));
            }
        }
        modify_files.setChecked(settings_prefs.getBoolean("modify_files", false));
        chat_strings.setText(String.valueOf(settings_prefs.getInt("chat_strings", 8)));

        int hue = LauncherThemeManager.getHue(requireContext());
        if (slider_theme_hue != null) slider_theme_hue.setValue(hue);
        if (tv_theme_hue_val != null) tv_theme_hue_val.setText(hue + "°");

        samp_version.setText(SAMP_VERSION_ITEMS[Math.min(Math.max(settings_prefs.getInt("samp_version", 3), 0), SAMP_VERSION_ITEMS.length - 1)], false);
        charset.setText(settings_prefs.getString("charset", "GBK"), false);
        fps_limit.setText(fpsValueToLabel(settings_prefs.getInt("fps_limit", 0)), false);

        setDropdownIdxText(dropdown_aspect_ratio, ASPECT_RATIO_ITEMS, "aspect_ratio", 0);
        setDropdownIdxText(dropdown_visual_fx, VISUAL_FX_ITEMS, "gta_visual_fx", 2);
        setDropdownIdxText(dropdown_shadows, SHADOWS_ITEMS, "gta_shadows", 1);
        setDropdownIdxText(dropdown_car_reflections, CAR_REFL_ITEMS, "gta_car_reflections", 2);
        setDropdownIdxText(dropdown_traffic_mode, TRAFFIC_ITEMS, "gta_traffic_mode", 2);
        dropdown_ped_cam_zoom.setText(PED_ZOOM_ITEMS[Math.min(Math.max(settings_prefs.getInt("ped_cam_zoom", 2) - 1, 0), PED_ZOOM_ITEMS.length - 1)], false);
        setDropdownIdxText(dropdown_veh_cam_height, VEH_CAM_ITEMS, "veh_cam_height", 1);
        setDropdownIdxText(dropdown_targeting_mode, TARGETING_ITEMS, "targeting_mode", 0);
        setDropdownIdxText(dropdown_touch_steering, STEERING_ITEMS, "touch_steering", 0);
        setDropdownIdxText(dropdown_touch_layout, LAYOUT_ITEMS, "touch_layout", 0);
        setDropdownIdxText(dropdown_accelerometer, ACCEL_ITEMS, "accelerometer", 0);
        setDropdownIdxText(dropdown_radio_station, RADIO_STATION_ITEMS, "radio_station", 0);
        setDropdownIdxText(dropdown_voice_mic_mode, VOICE_MIC_MODE_ITEMS, "voice_mic_mode", 0);
        setDropdownIdxText(dropdown_crosshair_style, CROSSHAIR_STYLE_ITEMS, "crosshair_style", 0);
        setDropdownIdxText(dropdown_font_family, FONT_FAMILY_ITEMS, "font_family", 0);

        syncSlider(font_size_slider, font_size_value, "font_size", 25, true, "");
        syncSlider(chatposx_slider, chatposx_value, "chat_posx", 100, false, "");
        syncSlider(chatposy_slider, chatposy_value, "chat_posy", 20, false, "");
        syncSlider(chatsizex_slider, chatsizex_value, "chat_sizex", 360, false, "");
        syncSlider(chatsizey_slider, chatsizey_value, "chat_sizey", 110, false, "");

        syncSlider(slider_resolution, tv_resolution_val, "gta_resolution", 100, false, "%");
        syncSlider(slider_draw_distance, tv_draw_distance_val, "gta_draw_distance", 70, false, "%");
        syncSlider(slider_brightness, tv_brightness_val, "gta_brightness", 60, false, "%");

        syncSlider(slider_cam_sens_x, tv_cam_sens_x_val, "cam_sens_x", 50, false, "%");
        syncSlider(slider_cam_sens_y, tv_cam_sens_y_val, "cam_sens_y", 50, false, "%");
        syncSlider(slider_cam_sens_foot, tv_cam_sens_foot_val, "cam_sens_foot", 100, false, "%");
        syncSlider(slider_cam_sens_veh, tv_cam_sens_veh_val, "cam_sens_veh", 100, false, "%");
        syncSlider(slider_cam_sens_aim, tv_cam_sens_aim_val, "cam_sens_aim", 70, false, "%");

        syncSlider(slider_joystick_size, tv_joystick_size_val, "joystick_size", 100, false, "%");
        syncSlider(slider_shoot_threshold, tv_shoot_threshold_val, "shoot_threshold", 50, false, "%");
        syncSlider(slider_analog_sens, tv_analog_sens_val, "analog_sensitivity", 50, false, "%");
        syncSlider(slider_flick_sens, tv_flick_sens_val, "flick_sensitivity", 50, false, "%");

        syncSlider(slider_sfx_volume, tv_sfx_volume_val, "sfx_volume", 80, false, "%");
        syncSlider(slider_music_volume, tv_music_volume_val, "music_volume", 80, false, "%");
        syncSlider(slider_voice_volume, tv_voice_volume_val, "voice_volume", 100, false, "%");
        syncSlider(slider_voice_mic_volume, tv_voice_mic_volume_val, "voice_mic_volume", 75, false, "%");
        syncSlider(slider_voice_btn_size, tv_voice_btn_size_val, "voice_btn_size", 100, false, "%");

        syncSlider(slider_nametag_size, tv_nametag_size_val, "nametag_size", 100, false, "%");
        syncSlider(slider_textlabel_size, tv_textlabel_size_val, "textlabel_size", 100, false, "%");

        updateGraphicsPresetUI();
        updateScreenshotModeUI();
        updateHudEditorButtonUI();
    }

    private void setDropdownIdxText(GtaOptionView view, String[] items, String key, int defIdx) {
        if (view == null) return;
        int idx = Math.min(Math.max(settings_prefs.getInt(key, defIdx), 0), items.length - 1);
        view.setText(items[idx], false);
    }

    private void updateScreenshotModeUI() {
        if (btn_ss_mode_hud == null || btn_ss_mode_game == null || !isAdded()) return;
        int mode = settings_prefs.getInt("screenshot_mode", 0);
        int accentColor = LauncherThemeManager.getAccentColor(requireContext());
        int colorOnAccent = requireContext().getResources().getColor(R.color.launcher_on_accent);
        int colorText = requireContext().getResources().getColor(R.color.launcher_text);

        boolean isHud = (mode == 0);
        btn_ss_mode_hud.setBackgroundResource(isHud ? R.drawable.launcher_btn_primary : R.drawable.launcher_btn_outline);
        btn_ss_mode_hud.setBackgroundTintList(isHud ? ColorStateList.valueOf(accentColor) : null);
        btn_ss_mode_hud.setTextColor(isHud ? colorOnAccent : colorText);

        btn_ss_mode_game.setBackgroundResource(!isHud ? R.drawable.launcher_btn_primary : R.drawable.launcher_btn_outline);
        btn_ss_mode_game.setBackgroundTintList(!isHud ? ColorStateList.valueOf(accentColor) : null);
        btn_ss_mode_game.setTextColor(!isHud ? colorOnAccent : colorText);
    }

    // ════════════════════════════════════════════════════════════════════════
    //  Screenshots
    // ════════════════════════════════════════════════════════════════════════

    private File getScreenshotsDir() {
        File dir = new File(requireContext().getExternalFilesDir(null), "SAMP/screens");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void refreshScreenshotGallery() {
        Context ctx = getContext();
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        ioExecutor.execute(() -> {
            File extDir = appCtx.getExternalFilesDir(null);
            if (extDir == null) return;
            File dir = new File(extDir, "SAMP/screens");
            if (!dir.exists()) dir.mkdirs();
            File[] files = dir.listFiles((d, name) -> {
                String lower = name.toLowerCase(Locale.US);
                return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
            });

            List<File> list = new ArrayList<>();
            long totalBytes = 0;
            if (files != null) {
                Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                for (File f : files) {
                    list.add(f);
                    totalBytes += f.length();
                }
            }
            final long finalBytes = totalBytes;
            androidx.fragment.app.FragmentActivity act = getActivity();
            if (act != null && isAdded()) {
                act.runOnUiThread(() -> {
                    if (!isAdded() || getView() == null) return;
                    screenshotFiles.clear();
                    screenshotFiles.addAll(list);
                    screenshotAdapter.notifyDataSetChanged();
                    tv_screenshots_empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    tv_screenshots_summary.setText(String.format(Locale.US,
                            "%d screenshots (%.2f MB) · tap an image to preview or save it",
                            list.size(), finalBytes / (1024.0 * 1024.0)));
                });
            }
        });
    }

    private void confirmClearScreenshots() {
        if (screenshotFiles.isEmpty()) {
            Toast.makeText(requireContext(), "Screenshot library is already empty", Toast.LENGTH_SHORT).show();
            return;
        }
        showAlertDialog("Delete all " + screenshotFiles.size() + " screenshots from the library?", (d, w) -> {
            List<File> toDelete = new ArrayList<>(screenshotFiles);
            ioExecutor.execute(() -> {
                for (File f : toDelete) {
                    f.delete();
                }
                androidx.fragment.app.FragmentActivity act = getActivity();
                if (act != null && isAdded()) {
                    act.runOnUiThread(() -> {
                        if (!isAdded() || getContext() == null) return;
                        refreshScreenshotGallery();
                        Toast.makeText(getContext(), "All screenshots cleared", Toast.LENGTH_SHORT).show();
                    });
                }
            });
            d.dismiss();
        }, (d, w) -> d.dismiss());
    }

    private void previewScreenshot(File file) {
        Context ctx = requireContext();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(24, 20, 24, 12);
        box.setBackgroundResource(R.color.launcher_surface);

        ImageView iv = new ImageView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (ctx.getResources().getDisplayMetrics().heightPixels * 0.62f));
        iv.setLayoutParams(lp);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Glide.with(this).load(file).into(iv);
        box.addView(iv);

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), opts);

        TextView meta = new TextView(ctx);
        meta.setPadding(0, 12, 0, 4);
        meta.setGravity(Gravity.CENTER);
        meta.setTextColor(ctx.getResources().getColor(R.color.launcher_text_dim));
        meta.setTextSize(12);
        boolean isClean = file.getName().contains("_game");
        meta.setText(String.format(Locale.US, "%dx%d  ·  %.0f KB  ·  %s",
                opts.outWidth, opts.outHeight, file.length() / 1024.0,
                isClean ? "Game Only" : "With UI & Chat"));
        box.addView(meta);

        new AlertDialog.Builder(ctx)
                .setView(box)
                .setPositiveButton("Save to Gallery", (d, w) -> saveScreenshotToSystemGallery(file))
                .setNeutralButton("Share Screenshot", (d, w) -> shareFile(file, "image/png", "Share game screenshot"))
                .setNegativeButton("Off", (d, w) -> d.dismiss())
                .show();
    }

    private void saveScreenshotToSystemGallery(File file) {
        Context ctx = getContext();
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        ioExecutor.execute(() -> {
            try {
                ContentResolver resolver = appCtx.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, file.getName());
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SAMP-Mobile");
                    values.put(MediaStore.Images.Media.IS_PENDING, 1);
                }
                Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new Exception("Failed to write to gallery");

                try (InputStream in = new FileInputStream(file);
                     OutputStream out = resolver.openOutputStream(uri)) {
                    if (out == null) throw new Exception("Failed to open gallery output stream");
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    resolver.update(uri, values, null, null);
                }
                androidx.fragment.app.FragmentActivity act = getActivity();
                if (act != null && isAdded()) {
                    act.runOnUiThread(() -> {
                        if (!isAdded() || getContext() == null) return;
                        Toast.makeText(getContext(), "Saved to gallery", Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception e) {
                androidx.fragment.app.FragmentActivity act = getActivity();
                if (act != null && isAdded()) {
                    act.runOnUiThread(() -> {
                        if (!isAdded() || getContext() == null) return;
                        Toast.makeText(getContext(), "Save to gallery failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private class ScreenshotAdapter extends RecyclerView.Adapter<ScreenshotAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            ImageView ivThumb;
            TextView tvTitle, tvBadge, tvMeta, btnSave, btnShare, btnDelete;
            VH(View itemView, ImageView ivThumb, TextView tvTitle, TextView tvBadge,
               TextView tvMeta, TextView btnSave, TextView btnShare, TextView btnDelete) {
                super(itemView);
                this.ivThumb = ivThumb;
                this.tvTitle = tvTitle;
                this.tvBadge = tvBadge;
                this.tvMeta = tvMeta;
                this.btnSave = btnSave;
                this.btnShare = btnShare;
                this.btnDelete = btnDelete;
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            Context ctx = parent.getContext();
            float dp = ctx.getResources().getDisplayMetrics().density;

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.launcher_row_bg);
            int pad = (int) (8 * dp);
            card.setPadding(pad, pad, pad, pad);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            int m = (int) (4 * dp);
            lp.setMargins(m, m, m, m);
            card.setLayoutParams(lp);

            ImageView iv = new ImageView(ctx);
            iv.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (105 * dp)));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundResource(R.drawable.launcher_img_clip);
            iv.setClipToOutline(true);
            card.addView(iv);

            LinearLayout titleRow = new LinearLayout(ctx);
            titleRow.setOrientation(LinearLayout.HORIZONTAL);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            titleRow.setPadding(0, (int) (6 * dp), 0, (int) (2 * dp));

            TextView tvTitle = new TextView(ctx);
            tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvTitle.setSingleLine(true);
            tvTitle.setTextColor(ctx.getResources().getColor(R.color.launcher_text));
            tvTitle.setTextSize(11);
            tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
            titleRow.addView(tvTitle);

            TextView tvBadge = new TextView(ctx);
            tvBadge.setBackgroundResource(R.drawable.launcher_btn_outline);
            tvBadge.setPadding((int) (6 * dp), (int) (2 * dp), (int) (6 * dp), (int) (2 * dp));
            tvBadge.setTextColor(LauncherThemeManager.getAccentColor(ctx));
            tvBadge.setTextSize(9);
            tvBadge.setTypeface(Typeface.DEFAULT_BOLD);
            titleRow.addView(tvBadge);
            card.addView(titleRow);

            TextView tvMeta = new TextView(ctx);
            tvMeta.setTextColor(ctx.getResources().getColor(R.color.launcher_text_dim));
            tvMeta.setTextSize(10);
            card.addView(tvMeta);

            LinearLayout btnRow = new LinearLayout(ctx);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setPadding(0, (int) (6 * dp), 0, 0);

            TextView btnSave = makeMiniButton(ctx, "Save", R.drawable.launcher_btn_outline, R.color.launcher_accent);
            TextView btnShare = makeMiniButton(ctx, "Share", R.drawable.launcher_btn_outline, R.color.launcher_text);
            TextView btnDel = makeMiniButton(ctx, "Delete", R.drawable.launcher_btn_danger, R.color.launcher_danger);

            btnRow.addView(btnSave);
            btnRow.addView(btnShare);
            btnRow.addView(btnDel);
            card.addView(btnRow);

            return new VH(card, iv, tvTitle, tvBadge, tvMeta, btnSave, btnShare, btnDel);
        }

        private TextView makeMiniButton(Context ctx, String text, int bgRes, int colorRes) {
            float dp = ctx.getResources().getDisplayMetrics().density;
            TextView tv = new TextView(ctx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (26 * dp), 1f);
            lp.setMargins((int) (2 * dp), 0, (int) (2 * dp), 0);
            tv.setLayoutParams(lp);
            tv.setGravity(Gravity.CENTER);
            tv.setBackgroundResource(bgRes);
            tv.setTextColor(ctx.getResources().getColor(colorRes));
            tv.setTextSize(10);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setText(text);
            return tv;
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            File file = screenshotFiles.get(position);
            int accentColor = LauncherThemeManager.getAccentColor(h.itemView.getContext());
            Glide.with(SettingsPageFragment.this).load(file).centerCrop().into(h.ivThumb);
            String dateStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(file.lastModified()));
            h.tvTitle.setText(dateStr);
            boolean isClean = file.getName().contains("_game");
            h.tvBadge.setText(isClean ? "Game Only" : "With UI & Chat");
            h.tvBadge.setTextColor(accentColor);
            h.btnSave.setTextColor(accentColor);
            h.tvMeta.setText(String.format(Locale.US, "File size: %.0f KB", file.length() / 1024.0));

            h.itemView.setOnClickListener(v -> previewScreenshot(file));
            h.ivThumb.setOnClickListener(v -> previewScreenshot(file));
            h.btnSave.setOnClickListener(v -> saveScreenshotToSystemGallery(file));
            h.btnShare.setOnClickListener(v -> shareFile(file, "image/png", "Share game screenshot"));
            h.btnDelete.setOnClickListener(v -> {
                file.delete();
                refreshScreenshotGallery();
                Toast.makeText(requireContext(), "Screenshot deleted", Toast.LENGTH_SHORT).show();
            });
        }

        @Override
        public int getItemCount() {
            return screenshotFiles.size();
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    //  Logs / feedback and background diagnostics (raw code logs are not shown to the user)
    // ════════════════════════════════════════════════════════════════════════

    private void refreshDiagnosticStatus() {
        Context ctx = getContext();
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        ioExecutor.execute(() -> {
            File baseDir = appCtx.getExternalFilesDir(null);
            if (baseDir == null) return;
            File logcatDir = new File(baseDir, "logcat");
            int logFileCount = 0;
            int crashHits = 0;

            if (logcatDir.exists()) {
                File[] all = logcatDir.listFiles((d, n) -> n.endsWith(".log"));
                if (all != null) {
                    logFileCount = all.length;
                    Arrays.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                    for (int i = 0; i < Math.min(all.length, 3); i++) {
                        crashHits += extractCrashAndErrorLines(all[i]).size();
                    }
                }
            }

            final int finalLogCount = logFileCount;
            final boolean hasCrash = crashHits > 0;
            androidx.fragment.app.FragmentActivity act = getActivity();
            if (act != null && isAdded()) {
                act.runOnUiThread(() -> {
                    if (!isAdded() || getView() == null) return;
                    if (hasCrash) {
                        tv_diag_status_title.setText("Diagnostics: past issues found");
                        tv_diag_status_desc.setText(String.format(Locale.US,
                                "%d diagnostic records were saved in the background. If you just hit a crash or lag, tap \"Copy Feedback Report\" below and send it to support or the developer.",
                                finalLogCount));
                    } else if (finalLogCount > 0) {
                        tv_diag_status_title.setText("Diagnostics: OK");
                        tv_diag_status_desc.setText(String.format(Locale.US,
                                "Self-check passed. %d runtime records archived, no recent crashes.",
                                finalLogCount));
                    } else {
                        tv_diag_status_title.setText("Diagnostics: Ready");
                        tv_diag_status_desc.setText("No fault records yet. Once in game, status is recorded in the background.");
                    }
                });
            }
        });
    }

    private String buildDiagnosticReportText(Context appCtx) {
        File baseDir = appCtx.getExternalFilesDir(null);
        File logcatDir = baseDir != null ? new File(baseDir, "logcat") : null;
        StringBuilder sb = new StringBuilder();
        sb.append("========== SA-MP Mobile Feedback Diagnostics ==========\n");
        sb.append(buildDeviceSummaryLine(appCtx)).append("\n\n");

        File latest = findLatestClientLog(logcatDir);
        if (latest != null && latest.exists()) {
            List<String> crashes = extractCrashAndErrorLines(latest);
            if (!crashes.isEmpty()) {
                sb.append("--- Issue Summary (").append(latest.getName()).append(") ---\n");
                for (String line : crashes) {
                    sb.append(line).append("\n");
                }
                sb.append("\n");
            }
            sb.append("--- Latest Client Run Record (").append(latest.getName()).append(") ---\n");
            sb.append(readFileTail(latest, 160));
        } else {
            sb.append("No client run log yet.\n");
        }
        return sb.toString();
    }

    private void copyDiagnosticReport() {
        Context ctx = getContext();
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        ioExecutor.execute(() -> {
            String report = buildDiagnosticReportText(appCtx);
            androidx.fragment.app.FragmentActivity act = getActivity();
            if (act != null && isAdded()) {
                act.runOnUiThread(() -> {
                    if (!isAdded() || getContext() == null) return;
                    copyTextToClipboard("SA-MP Mobile Feedback", report);
                    Toast.makeText(getContext(), "Feedback report copied to clipboard, ready to paste!", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void shareDiagnosticLogFile() {
        Context ctx = getContext();
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        ioExecutor.execute(() -> {
            try {
                File baseDir = appCtx.getExternalFilesDir(null);
                if (baseDir == null) throw new IllegalStateException("Storage directory unavailable");
                File dir = new File(baseDir, "logcat");
                if (!dir.exists()) dir.mkdirs();
                File reportFile = new File(dir, "SAMP_Feedback_Report.log");
                String report = buildDiagnosticReportText(appCtx);
                try (FileOutputStream fos = new FileOutputStream(reportFile)) {
                    fos.write(report.getBytes(StandardCharsets.UTF_8));
                }
                androidx.fragment.app.FragmentActivity act = getActivity();
                if (act != null && isAdded()) {
                    act.runOnUiThread(() -> {
                        if (!isAdded() || getContext() == null) return;
                        shareFile(reportFile, "text/plain", "Export feedback log file");
                    });
                }
            } catch (Exception e) {
                androidx.fragment.app.FragmentActivity act = getActivity();
                if (act != null && isAdded()) {
                    act.runOnUiThread(() -> {
                        if (!isAdded() || getContext() == null) return;
                        Toast.makeText(getContext(), "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void confirmClearLogs() {
        Context ctx = getContext();
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        showAlertDialog("Clear all historical log cache files?", (d, w) -> {
            ioExecutor.execute(() -> {
                File baseDir = appCtx.getExternalFilesDir(null);
                File logcatDir = baseDir != null ? new File(baseDir, "logcat") : null;
                if (logcatDir != null && logcatDir.exists()) {
                    File[] files = logcatDir.listFiles();
                    if (files != null) {
                        for (File f : files) f.delete();
                    }
                }
                androidx.fragment.app.FragmentActivity act = getActivity();
                if (act != null && isAdded()) {
                    act.runOnUiThread(() -> {
                        if (!isAdded() || getContext() == null) return;
                        refreshDiagnosticStatus();
                        Toast.makeText(getContext(), "Log cache cleared", Toast.LENGTH_SHORT).show();
                    });
                }
            });
            d.dismiss();
        }, (d, w) -> d.dismiss());
    }

    private File findLatestClientLog(File logcatDir) {
        if (logcatDir == null || !logcatDir.exists()) return null;
        File[] files = logcatDir.listFiles((d, name) -> name.startsWith("client_") && name.endsWith(".log"));
        if (files == null || files.length == 0) return null;
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return files[0];
    }

    private String readFileTail(File file, int maxLines) {
        if (file == null || !file.exists()) return "";
        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
                if (lines.size() > maxLines * 2) {
                    lines.subList(0, maxLines).clear();
                }
            }
        } catch (Exception ignored) {}
        int start = Math.max(0, lines.size() - maxLines);
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < lines.size(); i++) {
            sb.append(lines.get(i)).append('\n');
        }
        return sb.toString();
    }

    private List<String> extractCrashAndErrorLines(File file) {
        List<String> result = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            int contextAfterHit = 0;
            while ((line = br.readLine()) != null) {
                String lower = line.toLowerCase(Locale.US);
                boolean hit = lower.contains("crashed") || lower.contains("fatal signal")
                        || lower.contains("backtrace") || lower.contains("[error]")
                        || lower.contains("[critical]") || lower.contains("sigsegv")
                        || lower.contains("sigabrt") || lower.contains("last script command")
                        || lower.contains("last rendered object");
                if (hit) {
                    result.add(line);
                    contextAfterHit = 10;
                } else if (contextAfterHit > 0) {
                    result.add(line);
                    contextAfterHit--;
                }
                if (result.size() > 150) break;
            }
        } catch (Exception ignored) {}
        return result;
    }

    private String buildDeviceSummaryLine(Context appCtx) {
        boolean is64 = android.os.Process.is64Bit();
        String abi = is64 ? "64-bit" : "32-bit";
        File extDir = appCtx.getExternalFilesDir(null);
        long freeMB = 0;
        if (extDir != null && extDir.exists()) {
            StatFs stat = new StatFs(extDir.getAbsolutePath());
            freeMB = (stat.getAvailableBlocksLong() * stat.getBlockSizeLong()) / (1024 * 1024);
        }
        return String.format(Locale.US,
                "Version: v%s (%s) | Device: %s %s | System: Android %s | Free space: %d MB\n"
                + "Mod switches: Modloader=%b, AML=%b, JPatch=%b, MonetLoader=%b, CLEO=%b",
                BuildConfig.VERSION_NAME, abi,
                Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, freeMB,
                settings_prefs.getBoolean("modloader", false),
                settings_prefs.getBoolean("aml_scripts", false),
                settings_prefs.getBoolean("jpatch_enabled", false),
                settings_prefs.getBoolean("monet_scripts", false),
                settings_prefs.getBoolean("cleo_scripts", false));
    }

    // ════════════════════════════════════════════════════════════════════════
    //  Help & About
    // ════════════════════════════════════════════════════════════════════════

    private void populateHelpAndAbout() {
        tv_help_mods_body.setText(
                "1. Where do I enable and manage mods?\n"
                + "Go back to the launcher home screen and open the \"Mods\" section. There you can toggle loaders and manage each mod pack and script.\n\n"
                + "2. How do I install car packs, skins, weapons, and texture/sound mods?\n"
                + "File replacement works without repacking. Put the downloaded mod folder (.dff models, .txd textures, or sounds) into modloader/ in the game data directory, then enable the resource loader in \"Mods\". Original data stays untouched.\n\n"
                + "3. How do I use Lua scripts and native plugins?\n"
                + "• Lua scripts: put .lua files in monetloader/ and enable the script loader in \"Mods\";\n"
                + "• Native plugins & graphics patches: enable them in \"Mods\"; open \"Graphics Patch Settings\" to toggle rendering fixes.\n\n"
                + "4. The game crashes after installing a new mod. What now?\n"
                + "Mods can conflict on model IDs or old scripts may be incompatible. Disable the newest mod in \"Mods\" to get back in, or copy a feedback report from the Logs tab for the developer.");

        tv_help_faq_body.setText(
                "1. How do I use free camera, resize the stick, or move buttons?\n"
                + "• Free camera: enable \"Free Camera (No Auto-Center)\" in Camera settings and the camera stays where you turn it;\n"
                + "• Separate sensitivity: Camera settings has individual on-foot, vehicle, and aiming sensitivity;\n"
                + "• Custom buttons: tap \"Open Button Editor on Join\" in Controls (or the HUD key / /hudedit in game) to drag and scale buttons like single-player.\n\n"
                + "2. How do I change camera distance, aim, block, or ride as passenger?\n"
                + "• Camera distance: tap the camera icon at top right to cycle Near/Standard/Far, or set the default in Camera settings;\n"
                + "• Aim & shoot: with a gun, tap the crosshair button to aim; tap fire for single shots, hold for auto;\n"
                + "• Melee block: unarmed or with a melee weapon, hold the block button to guard;\n"
                + "• Passenger seat: near a vehicle, tap the G icon on the right or press G on the bottom keyboard.\n\n"
                + "3. Server text shows as garbled characters. How do I fix it?\n"
                + "Change \"Server Text Encoding\" in Multiplayer settings: most servers use GBK, some newer ones UTF-8, and Hong Kong/Taiwan servers often BIG5.\n\n"
                + "4. How do I take a clean screenshot without chat or buttons?\n"
                + "Set capture mode to \"Game Only\" in Screenshots, or type /ss game in chat for a clean shot with all UI hidden.");

        tv_help_commands.setText(
                "/ss or /screenshot      Take a screenshot (or F8 on the bottom keyboard)\n"
                + "/ss game               Force a clean shot without UI or chat\n"
                + "/hudedit               Open the touch button position/size editor\n"
                + "/freecam               Toggle free camera (no auto-center)\n"
                + "/headmove              Toggle head following camera direction\n"
                + "/pagesize [5-20]       Set chat lines shown at once\n"
                + "/timestamp             Toggle chat message timestamps\n"
                + "/clearmychat           Clear current chat history\n"
                + "/save [note]           Record current player/vehicle coordinates\n"
                + "/dl                    Toggle nearby vehicle IDs and distances\n"
                + "/dw                    Toggle the kill feed list\n"
                + "/q or /quit            Disconnect and quit the game");

        tv_about_version_line.setText(String.format(Locale.US,
                "SA-MP Mobile Client  ·  Version v%s",
                BuildConfig.VERSION_NAME));

        tv_about_summary.setText(
                "A San Andreas multiplayer launcher and client built for mobile, with full 0.3.7 and 0.3.DL protocol support, native graphics options, a clean screenshot library, and modular extensions.\n\n"
                + "Open-source credits: based on Alyn SA-MP Mobile, thanks to AML / MonetLoader / CLEO and other community projects.");
    }

    // ════════════════════════════════════════════════════════════════════════
    //  Common utility methods
    // ════════════════════════════════════════════════════════════════════════

    private void shareFile(File file, String mimeType, String chooserTitle) {
        if (file == null || !file.exists()) {
            Toast.makeText(requireContext(), "File does not exist", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".provider", file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(mimeType);
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, chooserTitle));
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void copyTextToClipboard(String label, String text) {
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private void savePreference(String key, Object value) {
        SharedPreferences.Editor editor = settings_prefs.edit();

        if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Float) editor.putFloat(key, (Float) value);
        else if (value instanceof String) editor.putString(key, (String) value);

        editor.apply();
        final Context appCtx = requireContext().getApplicationContext();
        ioExecutor.execute(() -> Utils.saveSettings(appCtx));
    }

    private void showAlertDialog(String message, DialogInterface.OnClickListener positiveListener, DialogInterface.OnClickListener negativeListener) {
        new AlertDialog.Builder(requireActivity())
                .setTitle("Notice")
                .setMessage(message)
                .setPositiveButton("OK", positiveListener)
                .setNegativeButton("Cancel", negativeListener)
                .show();
    }
}
