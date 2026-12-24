package io.github.lovest20018.qomolangma;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class SettingsActivity extends Activity implements ModuleSettings.Observer {
    private static final String REPO_URL = "https://github.com/Lovest20018/ximalaya";
    private static final String UPSTREAM_URL = "https://github.com/daxiaamu/Qomolangma";

    private Switch drama;
    private Switch vip;
    private View dramaRow;
    private View vipRow;
    private View statusDot;
    private LinearLayout statusPill;
    private TextView statusTitle;
    private TextView statusHint;
    private SharedPreferences preferences;
    private boolean rendering;
    private boolean darkMode;

    // Palette
    private int colorBg;
    private int colorSurface;
    private int colorBorder;
    private int colorDivider;
    private int colorTextPrimary;
    private int colorTextSecondary;
    private int colorTextMuted;
    private int colorAccent;
    private int colorAccentTrack;
    private int colorSwitchTrackOff;
    private int colorSwitchThumbOff;
    private int colorRipple;

    @Override
    protected void onCreate(Bundle state) {
        int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        darkMode = (night == Configuration.UI_MODE_NIGHT_YES);
        setTheme(darkMode
                ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        initPalette();
        configureSystemBars();

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(20), dp(18), dp(28));

        content.addView(buildHeroCard());

        addSectionHeader(content, "底栏自定义");
        content.addView(buildBottomTabCard());

        statusHint = new TextView(this);
        statusHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        statusHint.setTextColor(colorTextMuted);
        statusHint.setPadding(dp(6), dp(10), dp(6), 0);
        content.addView(statusHint);

        addSectionHeader(content, "已自动生效的净化能力");
        content.addView(buildBuiltInCapabilitiesCard());

        addSectionHeader(content, "关于模块");
        content.addView(buildAboutCard());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(colorBg);
        scroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        setContentView(scroll);
    }

    private void initPalette() {
        if (darkMode) {
            colorBg = 0xFF0B111E;
            colorSurface = 0xFF141E30;
            colorBorder = 0xFF23324D;
            colorDivider = 0xFF1F2D45;
            colorTextPrimary = 0xFFF1F5F9;
            colorTextSecondary = 0xFF94A3B8;
            colorTextMuted = 0xFF7B8CA6;
            colorAccent = 0xFF60A5FA;
            colorAccentTrack = 0xFF1E3A6E;
            colorSwitchTrackOff = 0xFF2A3954;
            colorSwitchThumbOff = 0xFF94A3B8;
            colorRipple = 0x22FFFFFF;
        } else {
            colorBg = 0xFFF2F5FA;
            colorSurface = 0xFFFFFFFF;
            colorBorder = 0xFFE2E8F2;
            colorDivider = 0xFFEDF1F7;
            colorTextPrimary = 0xFF0F172A;
            colorTextSecondary = 0xFF526075;
            colorTextMuted = 0xFF738299;
            colorAccent = 0xFF2563EB;
            colorAccentTrack = 0xFFBFDBFE;
            colorSwitchTrackOff = 0xFFD5DCE8;
            colorSwitchThumbOff = 0xFFFFFFFF;
            colorRipple = 0x140F172A;
        }
    }

    @SuppressWarnings("deprecation")
    private void configureSystemBars() {
        Window window = getWindow();
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(Build.VERSION.SDK_INT >= 30 ? Color.TRANSPARENT : colorBg);
            window.setNavigationBarColor(Build.VERSION.SDK_INT >= 30 ? Color.TRANSPARENT : colorBg);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            View decor = window.getDecorView();
            decor.post(() -> {
                WindowInsetsController controller = window.getInsetsController();
                if (controller != null) {
                    int lightFlags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    controller.setSystemBarsAppearance(darkMode ? 0 : lightFlags, lightFlags);
                }
            });
        } else if (!darkMode) {
            View decor = window.getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                    | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    private View buildHeroCard() {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(20), dp(20), dp(20), dp(18));

        GradientDrawable heroBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF10203D, 0xFF19325C, 0xFF234273});
        heroBg.setCornerRadius(dp(22));
        heroBg.setStroke(dp(1), darkMode ? 0xFF2D4C82 : 0x33FFFFFF);
        hero.setBackground(heroBg);
        hero.setElevation(dp(4));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView iconView = new ImageView(this);
        iconView.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        iconView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable iconClip = new GradientDrawable();
        iconClip.setCornerRadius(dp(14));
        iconClip.setColor(0xFF142542);
        iconView.setBackground(iconClip);
        iconView.setClipToOutline(true);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        iconLp.setMarginEnd(dp(16));
        topRow.addView(iconView, iconLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView appTitle = new TextView(this);
        appTitle.setText(getApplicationInfo().loadLabel(getPackageManager()));
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setTextColor(0xFFFFFFFF);
        titleCol.addView(appTitle);

        TextView subtitle = new TextView(this);
        subtitle.setText("v" + getVersionName() + " · 喜马拉雅 10.0.0.3+ 净化模块");
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        subtitle.setTextColor(0xFFB9CCE8);
        subtitle.setPadding(0, dp(3), 0, 0);
        titleCol.addView(subtitle);

        topRow.addView(titleCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(topRow);

        statusPill = new LinearLayout(this);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPill.setPadding(dp(12), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.topMargin = dp(16);

        statusDot = new View(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.setMarginEnd(dp(8));
        statusPill.addView(statusDot, dotLp);

        statusTitle = new TextView(this);
        statusTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusTitle.setTypeface(Typeface.DEFAULT_BOLD);
        statusPill.addView(statusTitle);

        hero.addView(statusPill, pillLp);
        renderConnectionStatus(false);

        return hero;
    }

    private View buildBottomTabCard() {
        LinearLayout card = createCardContainer();

        SwitchRow dramaControl = buildSwitchRow(
                ModuleSettings.HIDE_DRAMA,
                "隐藏「刷剧」入口",
                "移除底栏刷剧/视频页签，自动修复默认选中与蒙层卡顿");
        drama = dramaControl.toggle;
        dramaRow = dramaControl.row;
        card.addView(dramaRow);

        card.addView(createDivider());

        SwitchRow vipControl = buildSwitchRow(
                ModuleSettings.HIDE_VIP,
                "隐藏「会员」入口",
                "移除底栏会员营销页签，保留正常播放与核心功能");
        vip = vipControl.toggle;
        vipRow = vipControl.row;
        card.addView(vipRow);

        return card;
    }

    private View buildBuiltInCapabilitiesCard() {
        LinearLayout card = createCardContainer();
        card.addView(buildCapabilityRow(
                "开屏与商业弹窗净化",
                "跳过冷/热启开屏广告，统一拦截 26+ 频控弹窗与 RN 营销弹窗"));
        card.addView(createDivider());
        card.addView(buildCapabilityRow(
                "页面推广与积分横幅清理",
                "清理首页、播放页与「我的」页推广卡片及听歌积分/月票横幅"));
        card.addView(createDivider());
        card.addView(buildCapabilityRow(
                "隐私协议与推送免打扰",
                "首次启动自动同意隐私协议，默认关闭专属推荐与热点资讯推送"));
        return card;
    }

    private View buildAboutCard() {
        LinearLayout card = createCardContainer();

        card.addView(buildInfoRow("维护者", "Lovest20018", null, false));
        card.addView(createDivider());

        String pkg = getPackageName();
        card.addView(buildInfoRow("模块包名", pkg + "（点击复制）", () -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("package", pkg));
                Toast.makeText(this, "已复制包名：" + pkg, Toast.LENGTH_SHORT).show();
            }
        }, false));
        card.addView(createDivider());

        card.addView(buildInfoRow("项目主页", REPO_URL, () -> openUrl(REPO_URL), true));
        card.addView(createDivider());

        card.addView(buildInfoRow("开源致谢", "基于 大侠阿木 / Qomolangma（GPL-3.0）",
                () -> openUrl(UPSTREAM_URL), true));
        return card;
    }

    private LinearLayout createCardContainer() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colorSurface);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), colorBorder);
        card.setBackground(bg);
        card.setClipToOutline(true);
        return card;
    }

    private void addSectionHeader(LinearLayout parent, String text) {
        TextView header = new TextView(this);
        header.setText(text);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextColor(colorTextMuted);
        header.setPadding(dp(6), dp(22), dp(6), dp(8));
        parent.addView(header);
    }

    private View createDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(colorDivider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.setMarginStart(dp(18));
        lp.setMarginEnd(dp(18));
        divider.setLayoutParams(lp);
        return divider;
    }

    private SwitchRow buildSwitchRow(String key, String title, String summary) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(15), dp(16), dp(15));
        row.setBackground(createRowRipple());
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(colorTextPrimary);
        texts.addView(titleView);

        TextView summaryView = new TextView(this);
        summaryView.setText(summary);
        summaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        summaryView.setTextColor(colorTextSecondary);
        summaryView.setPadding(0, dp(3), 0, 0);
        texts.addView(summaryView);

        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.setMarginEnd(dp(12));
        row.addView(texts, textLp);

        Switch toggle = new Switch(this);
        toggle.setEnabled(false);
        toggle.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{colorAccent, colorSwitchThumbOff}));
        toggle.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{colorAccentTrack, colorSwitchTrackOff}));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (rendering || preferences == null) {
                return;
            }
            try {
                if (preferences.edit().putBoolean(key, checked).commit()) {
                    return;
                }
            } catch (RuntimeException ignored) {
                // Restore the control if the framework could not save the setting.
            }
            rendering = true;
            toggle.setChecked(!checked);
            rendering = false;
            Toast.makeText(this, "保存失败，请重试。", Toast.LENGTH_SHORT).show();
        });
        row.addView(toggle);

        row.setOnClickListener(view -> {
            if (toggle.isEnabled()) {
                toggle.toggle();
            } else {
                Toast.makeText(this, "请先在 LSPosed 中启用模块。", Toast.LENGTH_SHORT).show();
            }
        });
        return new SwitchRow(row, toggle);
    }

    private View buildCapabilityRow(String title, String detail) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(14), dp(18), dp(14));

        TextView badge = new TextView(this);
        badge.setText("✓");
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(darkMode ? 0xFF34D399 : 0xFF059669);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setColor(darkMode ? 0x2634D399 : 0x1A059669);
        badge.setBackground(badgeBg);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(dp(24), dp(24));
        badgeLp.setMarginEnd(dp(14));
        row.addView(badge, badgeLp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(colorTextPrimary);
        texts.addView(titleView);

        TextView detailView = new TextView(this);
        detailView.setText(detail);
        detailView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        detailView.setTextColor(colorTextSecondary);
        detailView.setPadding(0, dp(2), 0, 0);
        texts.addView(detailView);

        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View buildInfoRow(String label, String value, Runnable onClick, boolean showArrow) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(14), dp(18), dp(14));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        labelView.setTypeface(Typeface.DEFAULT_BOLD);
        labelView.setTextColor(colorTextPrimary);
        texts.addView(labelView);

        TextView valueView = new TextView(this);
        valueView.setText(value);
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        valueView.setTextColor(showArrow ? colorAccent : colorTextSecondary);
        valueView.setPadding(0, dp(2), 0, 0);
        texts.addView(valueView);

        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (showArrow) {
            TextView arrow = new TextView(this);
            arrow.setText("›");
            arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            arrow.setTextColor(colorTextMuted);
            arrow.setPadding(dp(8), 0, 0, 0);
            row.addView(arrow);
        }

        if (onClick != null) {
            row.setBackground(createRowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(view -> onClick.run());
        }
        return row;
    }

    private RippleDrawable createRowRipple() {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(colorRipple), null, mask);
    }

    private void renderConnectionStatus(boolean connected) {
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setCornerRadius(dp(12));
        pillBg.setColor(connected ? 0x2B22C55E : 0x2EE85D4A);
        pillBg.setStroke(dp(1), connected ? 0x664ADE80 : 0x66F87171);
        statusPill.setBackground(pillBg);

        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(connected ? 0xFF4ADE80 : 0xFFF87171);
        statusDot.setBackground(dotBg);

        statusTitle.setTextColor(connected ? 0xFFD1FAE5 : 0xFFFEE2E2);
        statusTitle.setText(connected
                ? "LSPosed 已连接 · 配置可实时写入"
                : "等待 LSPosed 连接 · 请在管理器中启用模块");
    }

    @Override
    protected void onStart() {
        super.onStart();
        ((ModuleSettings) getApplication()).observe(this);
    }

    @Override
    protected void onStop() {
        ((ModuleSettings) getApplication()).observe(null);
        super.onStop();
    }

    @Override
    public void onSettingsChanged(SharedPreferences current) {
        preferences = current;
        rendering = true;
        boolean connected = current != null;
        drama.setEnabled(connected);
        vip.setEnabled(connected);
        float alpha = connected ? 1.0f : 0.55f;
        dramaRow.setAlpha(alpha);
        vipRow.setAlpha(alpha);
        if (connected) {
            drama.setChecked(current.getBoolean(ModuleSettings.HIDE_DRAMA, false));
            vip.setChecked(current.getBoolean(ModuleSettings.HIDE_VIP, false));
        }
        renderConnectionStatus(connected);
        statusHint.setText(connected
                ? "提示：修改底栏开关后，请彻底强退并重新打开喜马拉雅以生效。"
                : "提示：请先在 LSPosed 中启用「珠穆朗玛 Plus」并勾选「喜马拉雅」。");
        rendering = false;
    }

    private void openUrl(String address) {
        Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(address));
        browser.addCategory(Intent.CATEGORY_BROWSABLE);
        try {
            startActivity(browser);
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, "没有可打开链接的应用。", Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    private String getVersionName() {
        try {
            PackageInfo info = Build.VERSION.SDK_INT >= 33
                    ? getPackageManager().getPackageInfo(
                            getPackageName(), PackageManager.PackageInfoFlags.of(0))
                    : getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName != null ? info.versionName : "3.2";
        } catch (PackageManager.NameNotFoundException ignored) {
            return "3.2";
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class SwitchRow {
        final View row;
        final Switch toggle;

        SwitchRow(View row, Switch toggle) {
            this.row = row;
            this.toggle = toggle;
        }
    }
}
