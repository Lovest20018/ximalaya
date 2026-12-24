package io.github.lovest20018.qomolangma;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.view.View;
import android.view.ViewGroup;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.enums.StringMatchType;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.query.matchers.ParameterMatcher;
import org.luckypray.dexkit.query.matchers.ParametersMatcher;
import org.luckypray.dexkit.result.MethodData;
import org.luckypray.dexkit.result.MethodDataList;

import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class CompatibilityHooks {
    private static final String TARGET = "com.ximalaya.ting.android";
    private static final String CACHE_FILE = "qomolangma_dexkit";
    private static final String SCHEMA = "4";

    enum Rule {
        COLD_SPLASH(false, TARGET + ".host.activity.", boolean.class.getName(), false,
                new Object[0],
                "guiyin=no_ggzs", "is_display", "MainActivity : HomeReachAbUtil coldAdFree"),
        FOREGROUND_SPLASH(false, TARGET + ".host.manager.ad.", boolean.class.getName(), false,
                new Object[] {Activity.class},
                "skip_hot_splash_for_picture_in_picture", "hot_splash_skipped_for_pip"),
        FOREGROUND_SPLASH_RULES(false, TARGET + ".host.manager.ad.", void.class.getName(), false,
                new Object[0],
                "CacheSplashAd2", "splashShowStrategy", "adLoadingIntervalTime"),
        COMMERCIAL_DIALOG_SHOW(false, TARGET + ".host.commercial.", boolean.class.getName(), false,
                new Object[] {String.class, null, TARGET + ".host.fragment.BaseFragment2",
                        String.class, String.class},
                "showDialog:try to find target dialog or dialogView, popupId:",
                "showDialog:try to use rn dialog, popupId:"),
        PRIVACY_LOGIN_SUGGESTION(false, TARGET + ".host.activity.", boolean.class.getName(), false,
                new Object[0],
                "key_has_strong_show_login_guide"),
        NEW_USER_OFFER(false, TARGET + ".host.manager.", void.class.getName(), false,
                new Object[] {Context.class},
                "KEY_NEW_USER_RIGHTS_DIALOG_", "ShowNewUserRightsDialog"),
        NEW_USER_OFFER_CONFIG(false, TARGET + ".host.manager.", void.class.getName(), false,
                new Object[] {TARGET + ".host.model.setting.InterestCardSwitchInfo$PopInfo"}),
        FREE_LISTEN_ENVELOPE(false, TARGET + ".main.fragment.find.", void.class.getName(), true,
                new Object[] {TARGET + ".host.fragment.BaseFragment2"},
                "freeListenFireworkDialogEnable"),
        HOME_SVIP_OFFER(false, TARGET + ".main.fragment.find.dialog.", void.class.getName(), true,
                new Object[] {TARGET + ".main.fragment.find.child.staggered.RecommendFragmentStaggered"},
                "HomeRecSVIPGuideDialog"),
        RATING(false, TARGET + ".host.manager.appcomment.", void.class.getName(), false,
                new Object[0],
                "app_comment_last_time", "AppCommentManager"),
        FAVORITES_RENAME_TIP(false, TARGET + ".main.mine.c.", void.class.getName(), false,
                new Object[] {View.class, Activity.class},
                "key_mine_subscribe_tab_guide", "SubscribeTabGuideUtil"),
        LISTEN_POINTS(false, TARGET + ".host.manager.freeListen.", void.class.getName(), false,
                new Object[] {TARGET + ".host.xchat.model.message.ImBroadcastMessage", boolean.class},
                "listenTaskType", "needOuterPush", "pointNum"),
        LISTEN_POINTS_FLAG(false, TARGET + ".host.manager.freeListen.", boolean.class.getName(), true,
                new Object[0],
                "isNeedNotifyForListenTask"),
        LISTEN_REWARD_PAYLOAD(false, TARGET + ".host.manager.account.",
                TARGET + ".host.manager.notification.PushTask", false,
                new Object[] {String.class},
                "mainTitle", "subTitle", "pushOnBright", "bizCode"),
        HOME_CAMPAIGN_TABS(false, TARGET + ".main.fragment.find.", void.class.getName(), false,
                new Object[] {List.class},
                "1__setTabData__tabs.size = ", "2__setTabData__tabs.size = "),
        HOME_SIGN_REWARD_ANIM(false, TARGET + ".main.fragment.find.", void.class.getName(), false,
                new Object[0],
                "home_sign_animation", "key_sign_effect_count", "key_sign_effect_time"),
        HOME_FEED_FILTER(false, TARGET + ".main.fragment.find.child.staggered.",
                void.class.getName(), false,
                new Object[] {ArrayList.class, List.class, boolean.class},
                "fixedSlice", "recommendList", "addData(body): pending="),
        PLAY_V5_CASH_REWARD(false, TARGET + ".main.playpage.playv5.", List.class.getName(), false,
                new Object[] {null},
                "V5ListenTaskComponent", "v5.listen-task-float"),
        PLAY_INTERACTIVE_BOX(false, TARGET + ".main.playpage.audioplaypage.components.others.",
                void.class.getName(), false,
                new Object[0],
                "like_guide_box_switch"),
        MINE_SATISFACTION_SURVEY(false, TARGET + ".main.mine.fragment.", void.class.getName(), true,
                new Object[] {TARGET + ".main.mine.fragment.MineFragmentV9"},
                "myPage", "mySpace9.0"),
        MINE_NATIVE_AD(false, TARGET + ".main.mine.a.", void.class.getName(), false,
                new Object[] {ViewGroup.class, ViewGroup.class,
                        TARGET + ".host.fragment.BaseFragment2"},
                "[广告] 发起聚合广告请求 pos=15"),
        MINE_FREE_LISTEN_REQ(false, TARGET + ".main.mine.a.", void.class.getName(), false,
                new Object[] {ViewGroup.class, TARGET + ".host.fragment.BaseFragment2",
                        Runnable.class},
                "[MyPageDisplay] 发起请求 currentRewardIndex="),
        MINE_FREE_LISTEN_DELIVERY(false, TARGET + ".main.mine.a.", void.class.getName(), false,
                new Object[] {ViewGroup.class, TARGET + ".host.fragment.BaseFragment2",
                        TARGET + ".host.model.freelisten.MyPageDisplayInfo", null},
                "[渲染] 展示免模入口 styleType="),
        MINE_WELFARE_DELIVERY(false, TARGET + ".main.mine.a.", void.class.getName(), false,
                new Object[] {ViewGroup.class, TARGET + ".host.fragment.BaseFragment2",
                        TARGET + ".host.model.freelisten.MyPageWelfareInfo"},
                "网赚 Banner 挤占"),
        TME_AD_BOOTSTRAP(false, TARGET + ".host.manager.ad.", void.class.getName(), false,
                new Object[] {Context.class},
                "tmeSdkInitSycn", "tmeSdkInitAsycn"),
        TME_SPLASH_PRELOAD(false, TARGET + ".host.manager.ad.", void.class.getName(), false,
                new Object[] {Context.class, boolean.class, String.class},
                "TMEAdManager", "preloadSplashAd start, source="),
        REWARD_VIDEO_PREFETCH_TME(false, TARGET + ".host.manager.ad.videoad.",
                void.class.getName(), true,
                new Object[] {String.class, String.class},
                "TMERewardVideoAdUtil-- : preloadRewardVideoAd start, positionId="),
        REWARD_VIDEO_PREFETCH_FREE(false, TARGET + ".host.manager.ad.videoad.",
                void.class.getName(), false,
                new Object[] {String.class, String.class},
                "FreeModeTMERewardPreloadManager",
                " : preloadAd skip freeListenV2 not open, positionId="),
        REWARD_VIDEO_SETTINGS(false, TARGET + ".host.manager.ad.videoad.",
                void.class.getName(), false,
                new Object[0],
                "key_reward_video_config_version"),
        STARTUP_AD_REPORT(false, TARGET + ".host.manager.ad.", void.class.getName(), true,
                new Object[0],
                "trackVentConfig", "initTrackVentConfig"),
        AD_APK_DOWNLOADER(false, TARGET + ".host.manager.downloadapk.", void.class.getName(), false,
                new Object[] {Context.class},
                "DownloadServiceManage-checkDownAll"),
        STARTUP_AD_AGGREGATION(false, TARGET + ".host.manager.ad.", void.class.getName(), true,
                new Object[] {Context.class},
                "AdResLoadThreadBackStage", "splash_async_adx_dsp", "AdSDKManager : initTime  "),
        SPLASH_AD_TELEMETRY(false, TARGET + ".host.fragment.ad.", void.class.getName(), true,
                new Object[] {Activity.class, Intent.class, String.class},
                "mReffer : itingUri = ", " , mReffer = "),
        PUSH_PREFS_GET(false, TARGET + ".opensdk.util.", null, true,
                new Object[] {Context.class},
                "ting_data_mmkv"),
        CONSENT_SHOW_DIALOG(false, TARGET + ".host.manager.a.", void.class.getName(), false,
                new Object[] {TARGET + ".host.activity.base.BaseFragmentActivity2", null},
                "PrivacyPolicy"),
        CONSENT_AGREE(false, TARGET + ".host.fragment.other.", void.class.getName(), true,
                new Object[0],
                "privacy_policy_last_version", "privacy_policy_disabled"),
        HOME_REWARD_RESUME(false, TARGET + ".main.manager.", void.class.getName(), false,
                new Object[0],
                "首页免字曝光", "newHomePage", "freeListen"),
        PLAYER_AD_BOOTSTRAP(true, TARGET + ".host.manager.ad.", void.class.getName(), true,
                new Object[] {Context.class},
                "enableInitInstallRecordToOtherProcessV2");

        final boolean playerProcess;
        final String namespace;
        final String returnType;
        final boolean isStatic;
        final Object[] paramSpecs;
        final String[] strings;

        Rule(boolean playerProcess, String namespace, String returnType, boolean isStatic,
                Object[] paramSpecs, String... strings) {
            this.playerProcess = playerProcess;
            this.namespace = namespace;
            this.returnType = returnType;
            this.isStatic = isStatic;
            this.paramSpecs = paramSpecs;
            this.strings = strings;
        }

        String[] resolvedParamNames() {
            String[] names = new String[paramSpecs.length];
            for (int i = 0; i < paramSpecs.length; i++) {
                Object spec = paramSpecs[i];
                if (spec == null) {
                    names[i] = null;
                } else if (spec instanceof Class<?>) {
                    names[i] = ((Class<?>) spec).getName();
                } else {
                    names[i] = (String) spec;
                }
            }
            return names;
        }

        boolean accepts(Method method) {
            if (!method.getDeclaringClass().getName().startsWith(namespace)) {
                return false;
            }
            if (Modifier.isStatic(method.getModifiers()) != isStatic) {
                return false;
            }
            if (returnType != null && !method.getReturnType().getName().equals(returnType)) {
                return false;
            }
            Class<?>[] actual = method.getParameterTypes();
            if (actual.length != paramSpecs.length) {
                return false;
            }
            String[] expected = resolvedParamNames();
            for (int i = 0; i < actual.length; i++) {
                if (expected[i] != null && !actual[i].getName().equals(expected[i])) {
                    return false;
                }
            }
            return true;
        }
    }

    private CompatibilityHooks() {}

    static Map<Rule, Method> resolveMain(Context context, PackageInfo target, ApplicationInfo module)
            throws ReflectiveOperationException {
        return resolve(context, target, module, false);
    }

    static Map<Rule, Method> resolvePlayer(Context context, PackageInfo target,
            ApplicationInfo module) throws ReflectiveOperationException {
        return resolve(context, target, module, true);
    }

    private static Map<Rule, Method> resolve(Context context, PackageInfo target,
            ApplicationInfo module, boolean playerProcess) throws ReflectiveOperationException {
        ApplicationInfo app = context.getApplicationInfo();
        ClassLoader loader = context.getClassLoader();
        String cacheKeyPrefix = playerProcess ? "player:" : "main:";
        SharedPreferences cache = context.getSharedPreferences(CACHE_FILE, Context.MODE_PRIVATE);
        String fingerprint = SCHEMA + "|" + target.getLongVersionCode() + "|"
                + target.lastUpdateTime + "|" + app.sourceDir;
        Map<Rule, Method> cached = readCache(cache, cacheKeyPrefix, fingerprint, loader,
                playerProcess);
        if (cached != null) {
            return cached;
        }

        loadDexKit(module);
        Map<Rule, Method> found = new EnumMap<>(Rule.class);
        try (DexKitBridge bridge = DexKitBridge.create(loader, false)) {
            for (Rule rule : Rule.values()) {
                if (rule.playerProcess != playerProcess) {
                    continue;
                }
                MethodMatcher matcher = MethodMatcher.create();
                if (rule.returnType != null) {
                    matcher.returnType(rule.returnType);
                }
                ParametersMatcher params = ParametersMatcher.create().count(rule.paramSpecs.length);
                for (String paramName : rule.resolvedParamNames()) {
                    if (paramName == null) {
                        params.add(ParameterMatcher.create());
                    } else {
                        params.add(paramName);
                    }
                }
                matcher.params(params);
                if (rule.strings.length > 0) {
                    matcher.usingStrings(Arrays.asList(rule.strings), StringMatchType.Equals);
                }
                MethodDataList matches = bridge.findMethod(FindMethod.create()
                        .searchPackages(rule.namespace.substring(0, rule.namespace.length() - 1))
                        .matcher(matcher));
                Method unique = null;
                boolean ambiguous = false;
                for (MethodData data : matches) {
                    try {
                        Method candidate = data.getMethodInstance(loader);
                        if (rule.accepts(candidate)) {
                            if (unique != null) {
                                ambiguous = true;
                                break;
                            }
                            unique = candidate;
                        }
                    } catch (ReflectiveOperationException | LinkageError ignored) {
                        // Ignore unresolvable candidates.
                    }
                }
                if (unique != null && !ambiguous) {
                    unique.setAccessible(true);
                    found.put(rule, unique);
                }
            }
        }

        SharedPreferences.Editor edit = cache.edit()
                .putString(cacheKeyPrefix + "apk", fingerprint);
        for (Rule rule : Rule.values()) {
            if (rule.playerProcess != playerProcess) {
                continue;
            }
            Method match = found.get(rule);
            edit.putString(cacheKeyPrefix + rule.name(),
                    match == null ? "" : serializeMethod(match));
        }
        edit.apply();
        return found;
    }

    private static Map<Rule, Method> readCache(SharedPreferences cache, String prefix,
            String fingerprint, ClassLoader loader, boolean playerProcess) {
        if (!fingerprint.equals(cache.getString(prefix + "apk", null))) {
            return null;
        }
        Map<Rule, Method> found = new EnumMap<>(Rule.class);
        for (Rule rule : Rule.values()) {
            if (rule.playerProcess != playerProcess) {
                continue;
            }
            String entry = cache.getString(prefix + rule.name(), null);
            if (entry == null) {
                return null;
            }
            if (entry.isEmpty()) {
                continue;
            }
            try {
                Method cached = deserializeMethod(entry, loader);
                if (cached == null || !rule.accepts(cached)) {
                    return null;
                }
                cached.setAccessible(true);
                found.put(rule, cached);
            } catch (ReflectiveOperationException | LinkageError ex) {
                return null;
            }
        }
        return found;
    }

    private static String serializeMethod(Method method) {
        StringBuilder sb = new StringBuilder();
        sb.append(method.getDeclaringClass().getName())
                .append('#')
                .append(method.getName())
                .append('#');
        Class<?>[] params = method.getParameterTypes();
        for (int i = 0; i < params.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(params[i].getName());
        }
        return sb.toString();
    }

    private static Method deserializeMethod(String entry, ClassLoader loader)
            throws ReflectiveOperationException {
        int first = entry.indexOf('#');
        int second = entry.indexOf('#', first + 1);
        if (first < 1 || second <= first + 1) {
            return null;
        }
        Class<?> owner = Class.forName(entry.substring(0, first), false, loader);
        String name = entry.substring(first + 1, second);
        String paramPart = entry.substring(second + 1);
        Class<?>[] params;
        if (paramPart.isEmpty()) {
            params = new Class<?>[0];
        } else {
            String[] names = paramPart.split(",");
            params = new Class<?>[names.length];
            for (int i = 0; i < names.length; i++) {
                params[i] = loadType(names[i], loader);
            }
        }
        return owner.getDeclaredMethod(name, params);
    }

    private static Class<?> loadType(String name, ClassLoader loader)
            throws ClassNotFoundException {
        switch (name) {
            case "boolean": return boolean.class;
            case "byte": return byte.class;
            case "char": return char.class;
            case "short": return short.class;
            case "int": return int.class;
            case "long": return long.class;
            case "float": return float.class;
            case "double": return double.class;
            case "void": return void.class;
            default: return Class.forName(name, false, loader);
        }
    }

    private static void loadDexKit(ApplicationInfo module) {
        try {
            System.loadLibrary("dexkit");
        } catch (UnsatisfiedLinkError firstFailure) {
            if (module.nativeLibraryDir == null) {
                throw firstFailure;
            }
            System.load(new File(module.nativeLibraryDir, "libdexkit.so").getAbsolutePath());
        }
    }
}
