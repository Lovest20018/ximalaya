package io.github.lovest20018.qomolangma;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.ProviderInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Trace;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.RadioButton;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedInterface.Hooker;
import io.github.libxposed.api.XposedInterface.Invoker;
import io.github.libxposed.api.XposedModule;

public final class PopupControl extends XposedModule {
    private static final String PACKAGE = "com.ximalaya.ting.android";
    private static final String APP = PACKAGE + ".";
    private static final String PLAYER_PROCESS = PACKAGE + ":player";
    private static final String MAIN = "host.activity.MainActivity";
    private static final String HOME = "main.fragment.find.HomePageFragment";
    private static final String MINE = "main.mine.fragment.MineFragmentV9";
    private static final String PRIVACY = "host.activity.PrivacyHintActivity";
    private static final String HOST_APPLICATION = "host.MainApplication";
    private static final String TAG = "XmPopupControl";
    private static final long BUILD = 10835L;
    private static final String LISTEN_TASK_MESSAGES = "host.manager.freeListen.f";
    private static final Set<String> AD_APK_DOWNLOAD_SERVICES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "com.qq.e.comm.DownloadService",
                    "com.tencent.ams.comm.DownloadService",
                    "com.kwad.sdk.api.proxy.app.DownloadService",
                    "com.bytedance.sdk.openadsdk.downloadnew.ApiDownloadHandlerService",
                    "com.ss.android.socialbase.downloader.downloader.CSJDownloadService",
                    "com.ss.android.socialbase.downloader.downloader.CSJIndependentProcessDownloadService")));
    private static final Set<String> STARTUP_AD_PROVIDERS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "com.tencentmusic.ad.TMEAdsContentProvider",
                    "com.qq.e.comm.GDTFileProvider",
                    "com.bytedance.sdk.openadsdk.TTFileProvider",
                    "com.bytedance.pangle.FileProvider",
                    APP + "adsdk.external.DownloadFileProvider")));
    // Functional paywall / sound-quality / sleep-aid dialogs allowed through CommercialDialogProvider.
    private static final Set<String> ALLOWED_COMMERCIAL_POPUP_IDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "10502011", "10502012", // VipPayCheckPointDialog
                    "10507001", "10507002", // SVipPayCheckPointDialog
                    "10505001", "10505002", // FreeTransferToPaidDialog
                    "10506001",             // SleepAidNotifyDialog
                    "10503003", "10503004", "10503005", // VipSoundEffectAndQualityNotifyDialog
                    "10506002"              // VipDolbySoundQualityNotifyDialog
            )));

    private final Set<String> loggedStartupSkips = ConcurrentHashMap.newKeySet();
    private final Set<View> adjustedTabs = Collections.newSetFromMap(new WeakHashMap<>());
    private String processName;
    private boolean installed;

    @Override
    public void onModuleLoaded(ModuleLoadedParam loaded) {
        processName = loaded.getProcessName();
    }

    @Override
    public void onPackageReady(PackageReadyParam ready) {
        boolean mainProcess = PACKAGE.equals(processName);
        if (!PACKAGE.equals(ready.getPackageName())
                || (!mainProcess && !PLAYER_PROCESS.equals(processName))) {
            return;
        }
        try {
            Method attach = Application.class.getDeclaredMethod("attach", Context.class);
            hook(attach).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                Object result = chain.proceed();
                Context context = (Context) chain.getArg(0);
                if (!installed && PACKAGE.equals(context.getPackageName())) {
                    PackageInfo target = context.getPackageManager().getPackageInfo(PACKAGE, 0);
                    installed = true;
                    ClassLoader loader = context.getClassLoader();
                    long versionCode = target.getLongVersionCode();
                    if (mainProcess) {
                        installCommonMainHooks(loader);
                        if (versionCode == BUILD) {
                            installVerifiedBuildHooks(loader);
                        } else {
                            installDynamicMainHooks(context, target);
                        }
                    } else if (versionCode == BUILD) {
                        skipPlayerAdBootstrap(loader);
                    } else {
                        installDynamicPlayerHooks(context, target);
                    }
                }
                return result;
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not initialize module", ex);
        }
    }

    /**
     * Plain-symbol and framework hooks that do not depend on obfuscated short names.
     * Installed on 10.0.0.3 and all subsequent versions without a version gate.
     */
    private void installCommonMainHooks(ClassLoader loader) {
        skipStartupAdProviders(loader);
        blockAdApkDownloadServices();
        skipPlainAdvertisingPreloads(loader);
        configureBottomTabs(loader);
        installPlainMainPopups(loader);
        installPlainLottieFilter(loader);
    }

    /**
     * Fast-path hooks verified directly against Ximalaya 10.0.0.3 (build 10835).
     */
    private void installVerifiedBuildHooks(ClassLoader loader) {
        skipStartupAdBootstrap(loader, methodOrNull(loader, "host.manager.ad.y", "c", Context.class));
        removeStartupWaits(loader);
        disableRecommendationPush(loader,
                methodOrNull(loader, "opensdk.util.w", "b", Context.class));
        skipObfuscatedAdvertisingPreloads(loader);
        replace(loader, "host.manager.downloadapk.DownloadServiceManage", "b", null,
                "Ad APK downloader startup", Context.class);
        installConsentHook(loader,
                methodOrNull(loader, "host.fragment.other.PrivacyPolicyDialogFragment", "a"),
                methodOrNull(loader, "host.manager.a.e", "c",
                        APP + "host.activity.base.BaseFragmentActivity2", APP + "framework.a.a"),
                methodOrNull(loader, "host.manager.a.e", "e",
                        APP + "host.activity.base.BaseFragmentActivity2", APP + "framework.a.a"));
        disableHomeRewardEntry(loader);
        removeHomeCampaignTabs(loader, methodOrNull(loader, HOME, "a", List.class));
        prepareCaller(loader, HOME, "a", APP + HOME, List.class);
        prepareCaller(loader, HOME + "$a", "a", Void.class);
        prepareCaller(loader, HOME, "g");
        prepareCaller(loader, HOME, "D");
        disableHomeFeedPromotions(loader);
        showCachedHomeBeforeRefresh(loader);
        disablePlaybackPromotions(loader);
        disableListenPointsReminders(loader);
        disableListenRewardBanners(loader);
        installMineHooksOnEntry(loader, () -> disableMinePromotionsVerified(loader));

        replace(loader, PRIVACY, "g", false, "Initial sign-in suggestion");
        replace(loader, "host.manager.ad.bv", "b", true, "Foreground splash", Activity.class);
        replace(loader, "host.manager.ad.bv", "d", null, "foreground splash rules refresh");
        replace(loader, "host.manager.ad.videoad.l", "b", null, "reward video settings prefetch");
        replace(loader, "host.manager.ad.br", "a", null, "startup ad reporting configuration");
        replace(loader, "main.fragment.find.a", "a", null, "Free-listen welfare envelope",
                APP + "host.fragment.BaseFragment2");

        replace(loader, "host.manager.cg", "a", null, "New-user offer", Context.class);
        replace(loader, "host.manager.cg", "a", null, "New-user offer configuration",
                APP + "host.model.setting.InterestCardSwitchInfo$PopInfo");
        replace(loader, "main.fragment.find.dialog.a", "a", null, "Home SVIP offer",
                APP + "main.fragment.find.child.staggered.RecommendFragmentStaggered");

        hookCommercialDialogDispatcher(methodOrNull(loader, "host.commercial.c$a", "a",
                String.class, APP + "host.commercial.b", APP + "host.fragment.BaseFragment2",
                String.class, String.class));

        replace(loader, "host.manager.appcomment.a", "d", null, "App-rating prompt");
        replace(loader, "main.mine.c.f", "a", null, "Favorites-tab rename tip",
                View.class, Activity.class);

        prepareCaller(loader, PRIVACY, "startMainActivity");
        prepareCaller(loader, "host.manager.a.e", "a",
                APP + "host.activity.base.BaseFragmentActivity2", APP + "framework.a.a");
        Log.i(TAG, "Installed full hooks for verified build " + BUILD);
    }

    /**
     * DexKit-backed hooks for future Ximalaya versions beyond build 10835.
     */
    private void installDynamicMainHooks(Context context, PackageInfo target) {
        ClassLoader loader = context.getClassLoader();
        try {
            Map<CompatibilityHooks.Rule, Method> resolved = CompatibilityHooks.resolveMain(
                    context, target, getModuleApplicationInfo());

            hookResolvedReplace(resolved, CompatibilityHooks.Rule.FOREGROUND_SPLASH, true,
                    "Foreground splash");
            Method fgSplash = resolved.get(CompatibilityHooks.Rule.FOREGROUND_SPLASH);
            if (fgSplash != null) {
                prepareCaller(loader, fgSplash.getDeclaringClass().getName().substring(APP.length()),
                        "onActivityResumed", Activity.class);
            }
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.FOREGROUND_SPLASH_RULES, null,
                    "foreground splash rules refresh");
            hookCommercialDialogDispatcher(resolved.get(CompatibilityHooks.Rule.COMMERCIAL_DIALOG_SHOW));
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.PRIVACY_LOGIN_SUGGESTION, false,
                    "Initial sign-in suggestion");
            prepareCaller(loader, PRIVACY, "startMainActivity");

            hookResolvedReplace(resolved, CompatibilityHooks.Rule.NEW_USER_OFFER, null,
                    "New-user offer");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.NEW_USER_OFFER_CONFIG, null,
                    "New-user offer configuration");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.FREE_LISTEN_ENVELOPE, null,
                    "Free-listen welfare envelope");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.HOME_SVIP_OFFER, null,
                    "Home SVIP offer");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.RATING, null,
                    "App-rating prompt");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.FAVORITES_RENAME_TIP, null,
                    "Favorites-tab rename tip");

            hookResolvedReplace(resolved, CompatibilityHooks.Rule.LISTEN_POINTS, null,
                    "listen points message processing");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.LISTEN_POINTS_FLAG, false,
                    "stored listen points reminder flag");
            Method rewardPayload = resolved.get(CompatibilityHooks.Rule.LISTEN_REWARD_PAYLOAD);
            if (rewardPayload != null) {
                hook(rewardPayload).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(RewardReminderMessage.FILTER_PAYLOAD);
            }

            hookResolvedReplace(resolved, CompatibilityHooks.Rule.TME_AD_BOOTSTRAP, null,
                    "automatic TME ad bootstrap");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.TME_SPLASH_PRELOAD, null,
                    "TME splash ad preload");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.REWARD_VIDEO_PREFETCH_TME, null,
                    "TME reward video prefetch");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.REWARD_VIDEO_PREFETCH_FREE, null,
                    "free-listen reward video prefetch");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.REWARD_VIDEO_SETTINGS, null,
                    "reward video settings prefetch");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.STARTUP_AD_REPORT, null,
                    "startup ad reporting configuration");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.AD_APK_DOWNLOADER, null,
                    "Ad APK downloader startup");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.SPLASH_AD_TELEMETRY, null,
                    "launcher splash ad telemetry");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.HOME_SIGN_REWARD_ANIM, null,
                    "home sign-in reward animation");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.HOME_REWARD_RESUME, null,
                    "home reward resume and exposure tracking");
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.PLAY_V5_CASH_REWARD,
                    Collections.emptyList(), "V5 playback cash reward registration");

            Method adAgg = resolved.get(CompatibilityHooks.Rule.STARTUP_AD_AGGREGATION);
            if (adAgg != null) {
                skipStartupAdBootstrap(loader, adAgg);
            }

            Method tabSetter = resolved.get(CompatibilityHooks.Rule.HOME_CAMPAIGN_TABS);
            if (tabSetter != null) {
                removeHomeCampaignTabs(loader, tabSetter);
            }

            Method feedFilter = resolved.get(CompatibilityHooks.Rule.HOME_FEED_FILTER);
            if (feedFilter != null) {
                installHomeFeedFilter(loader, feedFilter);
            }

            Method interactiveBox = resolved.get(CompatibilityHooks.Rule.PLAY_INTERACTIVE_BOX);
            if (interactiveBox != null) {
                installInteractiveBoxFilter(interactiveBox);
            }

            Method pushPrefs = resolved.get(CompatibilityHooks.Rule.PUSH_PREFS_GET);
            if (pushPrefs != null) {
                disableRecommendationPush(loader, pushPrefs);
            }

            Method consentAgree = resolved.get(CompatibilityHooks.Rule.CONSENT_AGREE);
            Method consentDialog = resolved.get(CompatibilityHooks.Rule.CONSENT_SHOW_DIALOG);
            if (consentAgree != null && consentDialog != null) {
                Method consentProceed = findConsentProceedMethod(consentDialog);
                if (consentProceed != null) {
                    installConsentHook(loader, consentAgree, consentDialog, consentProceed);
                }
            }

            installMineHooksOnEntry(loader, () -> {
                hookResolvedReplace(resolved, CompatibilityHooks.Rule.MINE_SATISFACTION_SURVEY, null,
                        "My Page satisfaction survey");
                hookResolvedReplace(resolved, CompatibilityHooks.Rule.MINE_NATIVE_AD, null,
                        "My Page native ad request");
                hookResolvedReplace(resolved, CompatibilityHooks.Rule.MINE_FREE_LISTEN_REQ, null,
                        "My Page free-listening campaign request");
                hookResolvedReplace(resolved, CompatibilityHooks.Rule.MINE_FREE_LISTEN_DELIVERY, null,
                        "My Page free-listening campaign delivery");
                hookResolvedReplace(resolved, CompatibilityHooks.Rule.MINE_WELFARE_DELIVERY, null,
                        "My Page welfare campaign delivery");
                installPlainMineModelFilters(loader);
            });

            Log.i(TAG, "DexKit dynamic hooks for build " + target.getLongVersionCode()
                    + ": " + resolved.size() + " resolved");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not resolve dynamic hooks for build "
                    + target.getLongVersionCode(), ex);
            installMineHooksOnEntry(loader, () -> installPlainMineModelFilters(loader));
        }
    }

    private void installDynamicPlayerHooks(Context context, PackageInfo target) {
        try {
            Map<CompatibilityHooks.Rule, Method> resolved = CompatibilityHooks.resolvePlayer(
                    context, target, getModuleApplicationInfo());
            hookResolvedReplace(resolved, CompatibilityHooks.Rule.PLAYER_AD_BOOTSTRAP, null,
                    "player-process ad installation tracking startup");
            Log.i(TAG, "DexKit player hooks for build " + target.getLongVersionCode()
                    + ": " + resolved.size() + " resolved");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not resolve player hooks", ex);
        }
    }

    private void hookResolvedReplace(Map<CompatibilityHooks.Rule, Method> resolved,
            CompatibilityHooks.Rule rule, Object value, String action) {
        Method target = resolved.get(rule);
        if (target == null) {
            return;
        }
        try {
            hook(target).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                Log.i(TAG, "Skipped " + action);
                return value;
            });
        } catch (RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not hook resolved " + rule, ex);
        }
    }

    private void installPlainMainPopups(ClassLoader loader) {
        replace(loader, MAIN, "canSkipSplashAd", true, "Cold-start splash");
        prepareCaller(loader, MAIN, "onCreate", Bundle.class);

        replace(loader, "host.push.NotificationPermissionOpenManager", "a", null,
                "In-app notification permission suggestion", APP + MAIN);
        replace(loader, "host.push.NotificationPermissionOpenManager", "b", null,
                "Home notification permission suggestion", APP + MAIN);

        hookTarget(loader, MAIN, "gotoInterestCardByNative", chain -> {
            Log.i(TAG, "Skipped initial personalization questionnaire");
            Object activity = chain.getThisObject();
            method(loader, MAIN, "onCustomPageDismissed").invoke(activity);
            method(loader, MAIN, "tryToShowChildProtectDialog").invoke(activity);
            return null;
        }, APP + "host.model.setting.InterestCardSwitchInfo");

        hookTarget(loader, MAIN, "showSubscribeGuideDialog", chain -> {
            Log.i(TAG, "Skipped automatic subscription suggestion");
            method(loader, MAIN, "showOtherDialogs").invoke(chain.getThisObject());
            return null;
        });

        String recall = "host.model.newuser.RecallUserManager";
        String callbackType = APP + recall + "$OnCheckCallBack";
        hookTarget(loader, recall, "checkNeedShowRecallDlg", chain -> {
            Log.i(TAG, "Skipped returning-user offer");
            Object callback = chain.getArg(0);
            if (callback != null) {
                method(loader, recall + "$OnCheckCallBack", "onCheckCallBack",
                        boolean.class).invoke(callback, false);
            }
            return null;
        }, callbackType);

        replace(loader, "host.manager.application.ApplicationManager", "precisEyeInit", null,
                "PrecisEye ad collection startup");
    }

    private void hookCommercialDialogDispatcher(Method showDialog) {
        if (showDialog == null) {
            return;
        }
        try {
            hook(showDialog).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                Object dialogData = chain.getArg(1);
                String popupId = extractCommercialPopupId(dialogData);
                if (popupId != null && ALLOWED_COMMERCIAL_POPUP_IDS.contains(popupId)) {
                    return chain.proceed();
                }
                Log.i(TAG, "Skipped commercial popup " + (popupId == null ? "unknown" : popupId));
                return false;
            });
        } catch (RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not hook CommercialDialogProvider.showDialog", ex);
        }
    }

    private static String extractCommercialPopupId(Object dialogData) {
        if (dialogData == null) {
            return null;
        }
        try {
            Method getter = dialogData.getClass().getMethod("c");
            if (getter.getReturnType() == String.class) {
                Object value = getter.invoke(dialogData);
                if (value instanceof String && isNumericId((String) value)) {
                    return (String) value;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Fall back to data-class toString() parsing for future builds.
        }
        String text = dialogData.toString();
        String marker = "popupId=";
        int start = text.indexOf(marker);
        if (start < 0) {
            return null;
        }
        start += marker.length();
        int end = text.indexOf(',', start);
        if (end < 0) {
            end = text.indexOf(')', start);
        }
        return end > start ? text.substring(start, end).trim() : null;
    }

    private static boolean isNumericId(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    private void disableRecommendationPush(ClassLoader loader, Method getPreferences) {
        if (getPreferences == null) {
            return;
        }
        String settings = "main.fragment.myspace.other.setting.PushSettingFragment";
        String model = "host.model.setting.PushSettingModel";
        String callback = APP + "opensdk.datatrasfer.d";
        String pending = "need_sync_push_setting";
        String recommend = "exclusivePush";
        String hotNews = "pushHotNews";
        try {
            Class<?> prefsClass = getPreferences.getReturnType();
            Method read = prefsClass.getMethod("c", String.class, boolean.class);
            Method write = prefsClass.getMethod("a", String.class, boolean.class);
            Method fetchSettings = method(loader, settings, "a", boolean.class, callback);
            Method cacheSettings = method(loader, settings, "b", APP + model);
            Method syncSettings = method(loader, settings, "a", Context.class);
            Method getStatus = method(loader, model, "getRet");
            Method recommendsEnabled = method(loader, model, "isExclusiveRecommend");
            Method hotNewsEnabled = method(loader, model, "isHotNews");
            Method setRecommendations = method(loader, model, "setExclusiveRecommend", boolean.class);
            Method setHotNews = method(loader, model, "setHotNews", boolean.class);
            Class<?> callbackType = Class.forName(callback, false, loader);
            AtomicBoolean requested = new AtomicBoolean();

            hookTarget(loader, settings, "a", chain -> {
                Context context = (Context) chain.getArg(0);
                if (context == null) {
                    return chain.proceed();
                }
                Context app = context.getApplicationContext();
                if (app == null) {
                    return chain.proceed();
                }
                Object prefs = getPreferences.invoke(null, app);
                if (!(Boolean) read.invoke(prefs, recommend, true)
                        && !(Boolean) read.invoke(prefs, hotNews, true)) {
                    return chain.proceed();
                }
                if ((Boolean) read.invoke(prefs, pending, false)) {
                    write.invoke(prefs, recommend, false);
                    write.invoke(prefs, hotNews, false);
                } else if (requested.compareAndSet(false, true)) {
                    Object listener = Proxy.newProxyInstance(loader, new Class<?>[] {callbackType},
                            (proxy, called, args) -> {
                                if (called.getDeclaringClass() == Object.class) {
                                    switch (called.getName()) {
                                        case "equals": return proxy == args[0];
                                        case "hashCode": return System.identityHashCode(proxy);
                                        default: return "RecommendationPushCallback";
                                    }
                                }
                                if ("onError".equals(called.getName())) {
                                    Log.w(TAG, "Could not read current push notification settings");
                                    return null;
                                }
                                if (!"onSuccess".equals(called.getName()) || args == null
                                        || args[0] == null) {
                                    return null;
                                }
                                try {
                                    Object response = args[0];
                                    if ((Integer) getStatus.invoke(response) != 0) {
                                        Log.w(TAG, "Push notification settings could not be loaded");
                                        return null;
                                    }
                                    boolean serverEnabled = (Boolean) recommendsEnabled.invoke(response)
                                            || (Boolean) hotNewsEnabled.invoke(response);
                                    boolean localPending = (Boolean) read.invoke(prefs, pending, false);
                                    if (!localPending) {
                                        setRecommendations.invoke(response, false);
                                        setHotNews.invoke(response, false);
                                        cacheSettings.invoke(null, response);
                                    } else {
                                        write.invoke(prefs, recommend, false);
                                        write.invoke(prefs, hotNews, false);
                                    }
                                    if (serverEnabled || localPending) {
                                        write.invoke(prefs, pending, true);
                                        syncSettings.invoke(null, app);
                                        Log.i(TAG, "Requested native sync for recommendation notifications");
                                    }
                                } catch (ReflectiveOperationException | RuntimeException ex) {
                                    Log.w(TAG, "Could not apply recommendation push settings", ex);
                                }
                                return null;
                            });
                    fetchSettings.invoke(null, false, listener);
                }
                return chain.proceed();
            }, Context.class);

            hookTarget(loader, settings, "initUi", chain -> {
                Object result = chain.proceed();
                Object fragment = chain.getThisObject();
                View recommendationRow = viewField(fragment, "m");
                View hotNewsRow = viewField(fragment, "n");
                if (recommendationRow != null) {
                    recommendationRow.setVisibility(View.GONE);
                }
                if (hotNewsRow != null) {
                    hotNewsRow.setVisibility(View.GONE);
                }
                return result;
            }, Bundle.class);

            hookTarget(loader, settings + "$3", "a", chain -> {
                Object result = chain.proceed();
                Log.i(TAG, "App acknowledged push settings sync");
                return result;
            }, org.json.JSONObject.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not configure recommendation push settings", ex);
        }
    }

    private void removeStartupWaits(ClassLoader loader) {
        String playBarInit = APP + "host.activity.-$$Lambda$MainActivity$dok52FE26xFNLR7JxXWXS-pIIMY";
        hookTarget(loader, "host.manager.p.a", "a", chain -> {
            Runnable task = (Runnable) chain.getArg(0);
            long delayMillis = (Long) chain.getArg(1);
            if (delayMillis == 1500 && task != null && playBarInit.equals(task.getClass().getName())) {
                Log.i(TAG, "Removed 1500 ms first-launch play bar delay");
                return chain.proceed(new Object[] {task, 0L});
            }
            return chain.proceed();
        }, Runnable.class, long.class);

        String memberSplash = "host.manager.membersplash.e";
        replace(loader, memberSplash, "a", null, "membership splash preparation", Activity.class);
        hookTarget(loader, memberSplash, "e", chain -> {
            Activity activity = (Activity) chain.getArg(0);
            if (activity != null && (APP + MAIN).equals(activity.getClass().getName())) {
                return false;
            }
            return chain.proceed();
        }, Activity.class);
    }

    private void skipPlainAdvertisingPreloads(ClassLoader loader) {
        String sdkInit = "adsdk.bridge.util.sdkinit.";
        hookTarget(loader, sdkInit + "BaseSDKInitHelper", "preloadSDKAsync", chain -> {
            String helper = chain.getThisObject().getClass().getSimpleName();
            if (loggedStartupSkips.add("preload:" + helper)) {
                Log.i(TAG, "Skipped ad SDK prewarm: " + helper);
            }
            return null;
        }, Context.class, APP + "adsdk.external.mediation.IInitParams");
        replace(loader, sdkInit + "TMESDKInitHelper", "preInitSDK", null,
                "legacy TME ad SDK prewarm", Context.class,
                APP + "adsdk.external.mediation.ITMEInitParams");
        replace(loader, "adsdk.AdSDK", "preLoadAsyncConfig", null,
                "splash ad configuration prefetch", Activity.class);
        replace(loader, "adsdk.AdSDK", "preloadSplashAd", null,
                "splash ad prefetch", Activity.class, APP + "adsdk.external.XmSplashAdParams");
        replace(loader, "adsdk.download.manager.XmAdApkPageInfoManager", "checkIsInstall", null,
                "ad APK installation scan");
        replace(loader, "adsdk.download.install.XmAdOtherInstallManager", "initOpenAPPInstallList",
                null, "ad APK installation tracking preload");
        replace(loader, "host.manager.rn.WelfareHomePreloadManager", "a", null,
                "automatic welfare page preload");
        skipReactAdPrewarm(loader);
        skipFeedAdPreload(loader);
    }

    private void skipObfuscatedAdvertisingPreloads(ClassLoader loader) {
        replace(loader, "host.manager.ad.videoad.q", "a", null,
                "TME reward video prefetch", String.class, String.class);
        replace(loader, "host.manager.ad.videoad.r", "a", null,
                "free-listen reward video prefetch", String.class, String.class);
        replace(loader, "host.manager.ad.bw", "a", null,
                "automatic TME ad bootstrap and audience listener", Context.class);
        replace(loader, "host.manager.ad.bw", "a", null, "TME splash ad preload",
                Context.class, boolean.class, String.class);
        replace(loader, "host.fragment.ad.e", "a", null, "launcher splash ad telemetry",
                Activity.class, Intent.class, String.class);
    }

    private void skipStartupAdBootstrap(ClassLoader loader, Method adAggregationInit) {
        if (adAggregationInit == null) {
            return;
        }
        String manager = "host.manager.application.ApplicationManager";
        String feedAds = "main.fragment.find.child.a.";
        String recommendation = "main.fragment.find.child.staggered.RecommendFragmentStaggered";
        ThreadLocal<Boolean> buildingRecommendation = new ThreadLocal<>();
        hookTarget(loader, recommendation, "initUi", chain -> {
            buildingRecommendation.set(true);
            try {
                return chain.proceed();
            } finally {
                buildingRecommendation.remove();
            }
        }, Bundle.class);
        try {
            hook(adAggregationInit).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                if (Boolean.TRUE.equals(buildingRecommendation.get())) {
                    if (loggedStartupSkips.add("recommendation-ad-bootstrap")) {
                        Log.i(TAG, "Skipped ad SDK initialization during recommendation setup");
                    }
                    return null;
                }
                for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
                    String caller = frame.getClassName();
                    if ((APP + manager).equals(caller)
                            || (APP + "host.fragment.ad.d").equals(caller)
                            || (APP + "host.fragment.ad.SplashAdFragmentNew").equals(caller)) {
                        if (loggedStartupSkips.add("ad-aggregation:" + caller)) {
                            Log.i(TAG, "Skipped automatic ad aggregation initialization from " + caller);
                        }
                        return null;
                    }
                }
                return chain.proceed();
            });
        } catch (RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not hook ad aggregation initialization", ex);
        }
        try {
            Class<?> callback = Class.forName(APP + feedAds + "g", false, loader);
            for (String owner : new String[] {"a", "b", "c", "d", "h"}) {
                tryDeoptimizeConstructor(loader, feedAds + owner, callback);
            }
            tryDeoptimizeConstructor(loader, feedAds + "k", callback, int.class);
            try {
                Class<?> helperH = Class.forName(APP + feedAds + "h", false, loader);
                tryDeoptimizeConstructor(loader, feedAds + "i", callback, helperH);
            } catch (ClassNotFoundException | LinkageError ignored) {
                // Optional on other builds.
            }
        } catch (ClassNotFoundException | LinkageError ex) {
            Log.w(TAG, "Could not prepare the recommendation ad constructors", ex);
        }
        prepareCaller(loader, recommendation, "initUi", Bundle.class);
    }

    private void tryDeoptimizeConstructor(ClassLoader loader, String owner, Class<?>... params) {
        try {
            deoptimize(Class.forName(APP + owner, false, loader).getDeclaredConstructor(params));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Optional constructor on other builds.
        }
    }

    private void skipPlayerAdBootstrap(ClassLoader loader) {
        replace(loader, "host.manager.ad.y", "e", null,
                "player-process ad installation tracking startup", Context.class);
        prepareCaller(loader, HOST_APPLICATION + "$11", "run");
    }

    private void skipReactAdPrewarm(ClassLoader loader) {
        String bridge = "com.tencentmusic.ad.integration.react.TMEReactAdManagerModule";
        try {
            Class<?> context = Class.forName("com.facebook.react.bridge.ReactApplicationContext",
                    false, loader);
            Constructor<?> constructor = Class.forName(bridge, false, loader)
                    .getDeclaredConstructor(context);
            Method initialized = Class.forName("com.tencentmusic.ad.TMEAds", false, loader)
                    .getDeclaredMethod("isInitialized");
            hook(initialized).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
                    if (bridge.equals(frame.getClassName()) && "<init>".equals(frame.getMethodName())) {
                        if (loggedStartupSkips.add("react-ad-bridge")) {
                            Log.i(TAG, "Skipped implicit TME ad initialization from the React bridge");
                        }
                        return false;
                    }
                }
                return chain.proceed();
            });
            deoptimize(constructor);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not skip React ad prewarming", ex);
        }
    }

    private void skipStartupAdProviders(ClassLoader loader) {
        try {
            Class<?> application = Class.forName(APP + HOST_APPLICATION, false, loader);
            Field providerList = application.getDeclaredField("mBoundApplication_provider");
            providerList.setAccessible(true);
            hookTarget(loader, HOST_APPLICATION, "initProviders", chain -> {
                Object owner = chain.getThisObject();
                List<?> original = (List<?>) providerList.get(owner);
                if (original != null && !original.isEmpty()) {
                    List<Object> retained = new ArrayList<>(original);
                    retained.removeIf(provider -> provider instanceof ProviderInfo
                            && STARTUP_AD_PROVIDERS.contains(((ProviderInfo) provider).name));
                    int skipped = original.size() - retained.size();
                    if (skipped > 0) {
                        providerList.set(owner, retained);
                        Log.i(TAG, "Skipped " + skipped + " startup ad providers");
                    }
                }
                return chain.proceed();
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not filter startup ad providers", ex);
        }
    }

    private void skipFeedAdPreload(ClassLoader loader) {
        String feedPackage = "adsdk.aggregationsdk.feedad.";
        String helper = feedPackage + "RtbFeedAdSDKHelper";
        String callbackType = APP + helper + "$DeferredLoadCallback";
        try {
            Field wrapper = Class.forName(APP + helper, false, loader).getDeclaredField("mFeedWrapper");
            wrapper.setAccessible(true);
            Method isEmpty = method(loader, feedPackage + "FeedAd", "isNull");
            Method emptyAd = method(loader, feedPackage + "FeedAd", "emptyAd");
            Method dispatch = method(loader, helper, "dispatchDeferredResult",
                    callbackType, java.util.List.class);
            hookTarget(loader, helper, "preloadSDKAd", chain -> {
                Object owner = chain.getThisObject();
                Object ad = wrapper.get(owner);
                if (ad != null && !(Boolean) isEmpty.invoke(ad)) {
                    emptyAd.invoke(ad);
                    Object callback = chain.getArg(0);
                    if (callback != null) {
                        dispatch.invoke(owner, callback, (Object) null);
                    }
                    if (loggedStartupSkips.add("feed-ad-preload")) {
                        Log.i(TAG, "Skipped third-party feed ad preload");
                    }
                }
                return null;
            }, callbackType);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not initialize the feed ad preloader filter", ex);
        }
    }

    private void blockAdApkDownloadServices() {
        try {
            Class<?> contextImpl = Class.forName("android.app.ContextImpl");
            for (Method method : contextImpl.getDeclaredMethods()) {
                boolean startsService = "startServiceCommon".equals(method.getName())
                        && method.getReturnType() == ComponentName.class;
                boolean bindsService = "bindServiceCommon".equals(method.getName())
                        && method.getReturnType() == boolean.class;
                if ((!startsService && !bindsService) || method.getParameterCount() == 0
                        || method.getParameterTypes()[0] != Intent.class) {
                    continue;
                }
                hook(method).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Intent intent = (Intent) chain.getArg(0);
                    ComponentName component = intent == null ? null : intent.getComponent();
                    if (component == null || !PACKAGE.equals(component.getPackageName())
                            || !AD_APK_DOWNLOAD_SERVICES.contains(component.getClassName())) {
                        return chain.proceed();
                    }
                    if (loggedStartupSkips.add(component.getClassName())) {
                        Log.i(TAG, "Blocked ad APK download service: " + component.getClassName());
                    }
                    return startsService ? null : false;
                });
            }
        } catch (ClassNotFoundException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not initialize the ad APK service filter", ex);
        }
    }

    private void configureBottomTabs(ClassLoader loader) {
        try {
            SharedPreferences preferences = getRemotePreferences(ModuleSettings.FILE);
            boolean hideDrama = preferences.getBoolean(ModuleSettings.HIDE_DRAMA, false);
            boolean hideVip = preferences.getBoolean(ModuleSettings.HIDE_VIP, false);
            Log.i(TAG, "Bottom tabs: hide drama=" + hideDrama + ", hide VIP=" + hideVip);
            if (!hideDrama && !hideVip) {
                return;
            }
            Class<?> mainClass = Class.forName(APP + MAIN, false, loader);
            Field fCategory = fieldOrNull(mainClass, "mRbCategory");
            Field fQuickListen = fieldOrNull(mainClass, "mRbQuickListen");
            Field fVip = fieldOrNull(mainClass, "mRbVip");
            Field fHome = fieldOrNull(mainClass, "mRbHomePage");
            Field fMine = fieldOrNull(mainClass, "mRbMineAndListen");
            Field fPlay = fieldOrNull(mainClass, "mRbPlay");

            Hooker applyVisibility = chain -> {
                Object result = chain.proceed();
                Object activity = chain.getThisObject();
                View home = getView(activity, fHome);
                View mine = getView(activity, fMine);
                View play = getView(activity, fPlay);
                if (hideDrama) {
                    View category = getView(activity, fCategory);
                    View quickListen = getView(activity, fQuickListen);
                    hideBottomTab(category, pickNeighbor(category, play, home, mine));
                    if (quickListen != null && quickListen != category) {
                        hideBottomTab(quickListen, pickNeighbor(quickListen, play, home, mine));
                    }
                }
                if (hideVip) {
                    View vip = getView(activity, fVip);
                    hideBottomTab(vip, pickNeighbor(vip, play, home, mine));
                }
                return result;
            };
            hookTarget(loader, MAIN, "initUi", applyVisibility);
            hookTarget(loader, MAIN, "updateQuickListenTab", applyVisibility);
            hookTarget(loader, MAIN, "changeNovelOrVipOrCategoryV2TabForce", applyVisibility);
            hookTarget(loader, MAIN, "onResume", applyVisibility);

            // Redirect default/saved tab selection away from hidden tabs so startup never stalls
            // or lands on a hidden RadioButton.
            hookTarget(loader, MAIN, "setRadioButtonCheckedSafe", chain -> {
                Object activity = chain.getThisObject();
                Object targetTab = chain.getArg(0);
                if (targetTab != null && Boolean.TRUE.equals(chain.getArg(1))) {
                    View category = getView(activity, fCategory);
                    View quickListen = getView(activity, fQuickListen);
                    View vip = getView(activity, fVip);
                    boolean blocked = (hideDrama && (targetTab == category || targetTab == quickListen))
                            || (hideVip && targetTab == vip);
                    if (blocked) {
                        View home = getView(activity, fHome);
                        if (home instanceof RadioButton) {
                            Log.i(TAG, "Redirected hidden default bottom tab selection to Home");
                            return chain.proceed(new Object[] {home, Boolean.TRUE});
                        }
                    }
                }
                return chain.proceed();
            }, RadioButton.class, boolean.class);

            if (hideDrama) {
                replace(loader, MAIN, "checkToShowQuickListenGuideView", null,
                        "QuickListen bottom-tab guide overlay");
                replace(loader, MAIN, "checkQuickListenTabForce", null,
                        "forced switch to hidden QuickListen/Drama tab", Bundle.class);
            }
            if (hideVip) {
                replace(loader, MAIN, "playVipTabSvipGuideTransitionThenRefresh", null,
                        "VIP bottom-tab transition guide");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not configure bottom-tab hooks", ex);
        }
    }

    private static View pickNeighbor(View hidden, View play, View home, View mine) {
        if (hidden == null || !(hidden.getParent() instanceof ViewGroup)) {
            return home;
        }
        ViewGroup group = (ViewGroup) hidden.getParent();
        int hiddenIdx = group.indexOfChild(hidden);
        int playIdx = play == null ? -1 : group.indexOfChild(play);
        if (playIdx >= 0 && hiddenIdx > playIdx) {
            return mine != null ? mine : home;
        }
        return home != null ? home : mine;
    }

    private void hideBottomTab(View hidden, View neighbor) {
        if (hidden == null || hidden.getVisibility() == View.GONE) {
            return;
        }
        if (neighbor != null && hidden.getParent() == neighbor.getParent()
                && hidden.getLayoutParams() instanceof LinearLayout.LayoutParams
                && neighbor.getLayoutParams() instanceof LinearLayout.LayoutParams
                && !adjustedTabs.contains(neighbor)) {
            LinearLayout.LayoutParams hiddenSize =
                    (LinearLayout.LayoutParams) hidden.getLayoutParams();
            LinearLayout.LayoutParams neighborSize =
                    (LinearLayout.LayoutParams) neighbor.getLayoutParams();
            if (hiddenSize.width == 0 && neighborSize.width == 0 && hiddenSize.weight > 0f) {
                neighborSize.weight += hiddenSize.weight;
                neighbor.setLayoutParams(neighborSize);
                adjustedTabs.add(neighbor);
            }
        }
        hidden.setVisibility(View.GONE);
    }

    private void installPlainLottieFilter(ClassLoader loader) {
        try {
            Method animation = Class.forName("com.airbnb.lottie.LottieAnimationView", false, loader)
                    .getDeclaredMethod("setAnimation", String.class);
            hook(animation).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                if ("lottie/host_home_red_packet_lottie.json".equals(chain.getArg(0))) {
                    Log.i(TAG, "Skipped home red packet animation asset load");
                    return null;
                }
                return chain.proceed();
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not resolve the home red packet animation loader", ex);
        }
    }

    private void disableHomeRewardEntry(ClassLoader loader) {
        String owner = "main.manager.s";
        skipRegistration(loader, "host.manager.play.j", "host.manager.play.j$b", owner,
                "home reward configuration listener registration");
        skipRegistration(loader, "opensdk.player.a", "opensdk.player.a$b", owner,
                "home reward player connection listener registration");
        replace(loader, owner, "a", null, "home reward configuration refresh");
        replace(loader, owner, "j", null, "home reward resume and exposure tracking");
        replace(loader, owner, "onConnected", null, "home reward delayed player callback");
        hookTarget(loader, owner, "b", chain -> {
            hideEntryView(viewField(chain.getThisObject(), "c"));
            return null;
        }, int.class);
        hookTarget(loader, owner, "q", chain -> {
            hideEntryView(viewField(chain.getThisObject(), "e"));
            return null;
        });
        replace(loader, owner, "p", null, "Home rewarded-video button setup");
        replace(loader, owner, "onClick", null, "Home rewarded-video click", View.class);
        replace(loader, HOME, "bf", null, "home sign-in reward configuration");
        replace(loader, HOME, "bn", null, "home sign-in reward animation");
        prepareCaller(loader, HOME, "onMyResume");
        try {
            Constructor<?> constructor = Class.forName(APP + owner, false, loader)
                    .getDeclaredConstructor(ViewGroup.class, Context.class);
            deoptimize(constructor);
            hook(constructor)
                    .setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object result = chain.proceed();
                        hideEntryView(viewField(chain.getThisObject(), "c"));
                        hideEntryView(viewField(chain.getThisObject(), "e"));
                        return result;
                    });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not initialize the home reward entry filter", ex);
        }
    }

    private void removeHomeCampaignTabs(ClassLoader loader, Method tabSetter) {
        if (tabSetter == null) {
            return;
        }
        String model = "host.model.homepage.HomePageTabModel";
        try {
            Method itemType = method(loader, model, "getItemType");
            Method url = method(loader, model, "getUrl");
            Method id = method(loader, model, "getId");
            Method activeCover = method(loader, model, "getActiveCoverPath");
            Method inactiveCover = method(loader, model, "getUnactiveCoverPath");
            Class<?> tabClass = itemType.getDeclaringClass();
            hook(tabSetter).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                List<?> tabs = (List<?>) chain.getArg(0);
                if (tabs == null || tabs.isEmpty()) {
                    return chain.proceed();
                }
                List<Object> filtered = new ArrayList<>(tabs.size());
                for (Object tab : tabs) {
                    if (tabClass.isInstance(tab) && "h5".equals(itemType.invoke(tab))
                            && isHomeCampaignTab((String) url.invoke(tab), id.invoke(tab),
                                    hasTabCover(activeCover.invoke(tab))
                                            || hasTabCover(inactiveCover.invoke(tab)))) {
                        continue;
                    }
                    filtered.add(tab);
                }
                if (filtered.isEmpty() || filtered.size() == tabs.size()) {
                    Log.d(TAG, "Checked home tab configuration: " + tabs.size() + " tabs");
                    return chain.proceed();
                }
                Log.i(TAG, "Removed " + (tabs.size() - filtered.size()) + " home campaign tab(s)");
                return chain.proceed(new Object[] {filtered});
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not initialize the home campaign tab filter", ex);
        }
    }

    private static boolean isHomeCampaignTab(String url, Object id, boolean hasCover) {
        if (url == null) {
            return false;
        }
        Uri route = Uri.parse(url);
        String path = route.getPath();
        if ("html5-97".equals(id) && "bff.xibostudy.com".equalsIgnoreCase(route.getHost())
                && "/link".equals(path)) {
            return true;
        }
        return "pages.ximalaya.com".equalsIgnoreCase(route.getHost())
                && path != null && path.startsWith("/mkt/act/")
                && ("html5-406".equals(id) || hasCover);
    }

    private static boolean hasTabCover(Object url) {
        return url instanceof String && !((String) url).isEmpty();
    }

    private void disablePlaybackPromotions(ClassLoader loader) {
        String v5 = "main.playpage.playv5.";
        String legacy = "main.playpage.playy.YPlayFragment";
        replace(loader, v5 + "y", "a", Collections.emptyList(),
                "V5 playback cash reward registration", APP + v5 + "c");
        replace(loader, legacy, "W", null, "legacy playback cash reward registration");

        replace(loader, v5 + "PlayV5Fragment", "aW", null, "V5 playback VIP banner registration");
        replace(loader, legacy, "aO", null, "legacy playback VIP banner registration");

        skipRegistration(loader, "ad.uve.a", "ad.uve.a.b", "main.a.a.b.d",
                "playback VIP banner business registration");
    }

    private void disableListenPointsReminders(ClassLoader loader) {
        skipRegistration(loader, "host.manager.account.m", "host.xchat.a.b", LISTEN_TASK_MESSAGES,
                "listen points message listener registration");
        prepareCaller(loader, LISTEN_TASK_MESSAGES, "a", Context.class);
        try {
            deoptimize(Class.forName(APP + LISTEN_TASK_MESSAGES, false, loader)
                    .getDeclaredConstructor(Context.class));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not prepare listen points listener constructor", ex);
        }

        replace(loader, LISTEN_TASK_MESSAGES, "a", null, "listen points message processing",
                APP + "host.xchat.model.message.ImBroadcastMessage", boolean.class);
        replace(loader, "host.manager.ak.b", "a", null, "listen points audio prompt scheduling",
                long.class, String.class);
        replace(loader, LISTEN_TASK_MESSAGES, "d", false, "stored listen points reminder flag");
    }

    private void disableListenRewardBanners(ClassLoader loader) {
        String accountManager = "host.manager.account.m";
        hookTarget(loader, accountManager, "b", RewardReminderMessage.FILTER_PAYLOAD, String.class);
        prepareCaller(loader, accountManager, "b",
                APP + "host.xchat.model.message.ImBroadcastMessage", boolean.class);

        String taskType = APP + "host.manager.notification.PushTask";
        try {
            Class<?> task = Class.forName(taskType, false, loader);
            Field title = task.getField("c");
            Field subtitle = task.getField("d");
            Method businessCode = task.getMethod("b");
            hookTarget(loader, "host.manager.notification.c", "a", chain -> {
                Object notification = chain.getArg(0);
                if (notification != null && RewardReminderMessage.matches(
                        (String) title.get(notification), (String) subtitle.get(notification),
                        (String) businessCode.invoke(notification))) {
                    Log.i(TAG, "Skipped listen reward reminder before enqueue");
                    return null;
                }
                return chain.proceed();
            }, taskType);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not resolve listen reward banner data", ex);
        }

        installInteractiveBoxFilter(methodOrNull(loader,
                "main.playpage.audioplaypage.components.others.c", "V"));
    }

    private void installInteractiveBoxFilter(Method initProviders) {
        if (initProviders == null) {
            return;
        }
        String boxProvider = APP + "main.playpage.audioplaypage.components.others.interactivebox.";
        try {
            Field providers = findMapField(initProviders.getDeclaringClass(), "x");
            if (providers == null) {
                return;
            }
            hook(initProviders).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                Object result = chain.proceed();
                Map<?, ?> registered = (Map<?, ?>) providers.get(chain.getThisObject());
                if (registered != null) {
                    removeRewardBox(registered, 4, boxProvider + "i");
                    removeRewardBox(registered, 6, boxProvider + "h");
                }
                return result;
            });
        } catch (RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not resolve listen reward interactive box providers", ex);
        }
    }

    private static Field findMapField(Class<?> owner, String preferredName) {
        try {
            Field preferred = owner.getDeclaredField(preferredName);
            if (Map.class.isAssignableFrom(preferred.getType())) {
                preferred.setAccessible(true);
                return preferred;
            }
        } catch (NoSuchFieldException ignored) {
            // Fall through to scan for a unique Map field.
        }
        Field unique = null;
        for (Field field : owner.getDeclaredFields()) {
            if (Map.class.isAssignableFrom(field.getType())) {
                if (unique != null) {
                    return null;
                }
                unique = field;
            }
        }
        if (unique != null) {
            unique.setAccessible(true);
        }
        return unique;
    }

    private static void removeRewardBox(Map<?, ?> providers, int key, String type) {
        Object provider = providers.get(key);
        if (provider != null && type.equals(provider.getClass().getName())) {
            providers.remove(key);
            Log.i(TAG, "Removed listen reward interactive box provider " + key);
        }
    }

    private void skipRegistration(ClassLoader loader, String owner, String argumentType,
            String implementation, String action) {
        hookTarget(loader, owner, "a", chain -> {
            Object listener = chain.getArg(0);
            if (listener != null && (APP + implementation).equals(listener.getClass().getName())) {
                Log.i(TAG, "Skipped " + action);
                return null;
            }
            return chain.proceed();
        }, APP + argumentType);
    }

    private void installMineHooksOnEntry(ClassLoader loader, Runnable installer) {
        AtomicBoolean installedMineHooks = new AtomicBoolean();
        try {
            Method onCreate = method(loader, MINE, "onCreate", Bundle.class);
            hook(onCreate).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                if (installedMineHooks.compareAndSet(false, true)) {
                    installer.run();
                    Log.i(TAG, "Installed My Page hooks on entry");
                }
                return chain.proceed();
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not defer My Page hooks", ex);
            installer.run();
        }
    }

    private void disableMinePromotionsVerified(ClassLoader loader) {
        replace(loader, MINE, "R", null, "My Page satisfaction survey", APP + MINE);
        String manager = "main.mine.a.c";
        String fragment = APP + "host.fragment.BaseFragment2";
        replace(loader, manager, "a", null, "My Page native ad request",
                ViewGroup.class, ViewGroup.class, fragment);
        replace(loader, manager, "a", null, "My Page free-listening campaign request",
                ViewGroup.class, fragment, Runnable.class);
        replace(loader, manager, "a", null, "My Page free-listening campaign delivery",
                ViewGroup.class, fragment, APP + "host.model.freelisten.MyPageDisplayInfo",
                APP + "host.manager.freeListen.b");
        replace(loader, manager, "a", null, "My Page welfare campaign delivery",
                ViewGroup.class, fragment, APP + "host.model.freelisten.MyPageWelfareInfo");
        installPlainMineModelFilters(loader);
    }

    private void installPlainMineModelFilters(ClassLoader loader) {
        replace(loader, "host.model.account.HomePageModelNew", "getWidgetBanner", null,
                "My Page VIP checkout campaign data");
        try {
            MinePagePromotions promotions = new MinePagePromotions(loader);
            hookTarget(loader, "host.model.account.HomePageModelNew", "getServiceModule", chain -> {
                Object module = chain.proceed();
                promotions.filterShortcuts(module);
                return module;
            });
            hookTarget(loader, "host.model.account.VipCardEntrance", "getCardInfo",
                    chain -> promotions.filterMemberOffers((List<?>) chain.proceed()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not resolve My Page campaign models", ex);
        }
    }

    private void disableHomeFeedPromotions(ClassLoader loader) {
        String manager = "main.fragment.find.child.staggered.m";
        String callback = APP + "opensdk.datatrasfer.d";
        replace(loader, manager, "B", null, "home new-user gift pendant request");
        replace(loader, manager, "C", null, "home VIP renewal card request");
        replace(loader, "host.manager.ad.s", "d", null, "home promotion preview");
        prepareCaller(loader, manager, "a", boolean.class, boolean.class, boolean.class,
                boolean.class, callback);
        installHomeFeedFilter(loader,
                methodOrNull(loader, manager, "a", ArrayList.class, List.class, boolean.class));
        prepareCaller(loader, "main.fragment.find.child.staggered.RecommendFragmentStaggered", "K");
    }

    private void installHomeFeedFilter(ClassLoader loader, Method feedAddMethod) {
        if (feedAddMethod == null) {
            return;
        }
        try {
            HomeFeedPromotions promotions = new HomeFeedPromotions(loader);
            hook(feedAddMethod).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                List<?> items = (List<?>) chain.getArg(1);
                List<?> filtered = promotions.filter(items);
                return filtered == items ? chain.proceed()
                        : chain.proceed(new Object[] {chain.getArg(0), filtered, chain.getArg(2)});
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not initialize the home feed promotion filter", ex);
        }
    }

    private void showCachedHomeBeforeRefresh(ClassLoader loader) {
        String staggered = "main.fragment.find.child.staggered.";
        String fragment = staggered + "RecommendFragmentStaggered";
        String manager = staggered + "m";
        String model = "main.model.rec.RecommendModelNew";
        String callback = APP + "opensdk.datatrasfer.d";
        try {
            Method load = method(loader, fragment, "loadData");
            Method getActivity = load.getDeclaringClass().getMethod("getActivity");
            Method getView = load.getDeclaringClass().getMethod("getView");
            Field controller = load.getDeclaringClass().getDeclaredField("h");
            controller.setAccessible(true);
            Method cached = method(loader, manager, "k");
            Method headers = method(loader, model, "getHeader");
            Method body = method(loader, model, "getBody");
            Method refresh = method(loader, manager, "a", boolean.class, boolean.class,
                    boolean.class, boolean.class, callback);
            ThreadLocal<View> firstCachedLoad = new ThreadLocal<>();
            hook(refresh).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                View view = firstCachedLoad.get();
                if (view == null || !Boolean.FALSE.equals(chain.getArg(0))
                        || !Boolean.FALSE.equals(chain.getArg(1))
                        || !Boolean.TRUE.equals(chain.getArg(2))
                        || !Boolean.FALSE.equals(chain.getArg(3)) || chain.getArg(4) != null) {
                    return chain.proceed();
                }
                if (!view.getViewTreeObserver().isAlive()) {
                    return chain.proceed();
                }
                Object receiver = chain.getThisObject();
                firstCachedLoad.remove();
                new AfterHomeDraw(view, () -> {
                    Trace.beginSection("Qomolangma: initial home refresh");
                    try {
                        refresh.invoke(receiver, false, false, true, false, null);
                    } catch (ReflectiveOperationException | RuntimeException ex) {
                        Log.w(TAG, "Could not run the deferred home refresh", ex);
                    } finally {
                        Trace.endSection();
                    }
                }).schedule();
                Log.i(TAG, "Scheduled the initial home refresh after cached content");
                return null;
            });
            hook(load).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(new Hooker() {
                private boolean checked;

                @Override
                public Object intercept(Chain chain) throws Throwable {
                    if (checked || Looper.myLooper() != Looper.getMainLooper()) {
                        return chain.proceed();
                    }
                    checked = true;
                    Object owner = chain.getThisObject();
                    Activity activity = (Activity) getActivity.invoke(owner);
                    Intent launch = activity == null ? null : activity.getIntent();
                    if (launch == null || !Intent.ACTION_MAIN.equals(launch.getAction())
                            || !launch.hasCategory(Intent.CATEGORY_LAUNCHER)) {
                        return chain.proceed();
                    }
                    Object snapshot = cached.invoke(controller.get(owner));
                    View view = (View) getView.invoke(owner);
                    boolean usable = view != null && snapshot != null
                            && itemCount(headers.invoke(snapshot)) + itemCount(body.invoke(snapshot)) >= 5;
                    Log.i(TAG, usable ? "Home is binding the application-preloaded cache"
                            : "Home is using the original cache-miss path");
                    Trace.beginSection(usable ? "Qomolangma: bind cached home"
                            : "Qomolangma: home without ready cache");
                    if (usable) {
                        firstCachedLoad.set(view);
                    }
                    try {
                        return chain.proceed();
                    } finally {
                        firstCachedLoad.remove();
                        Trace.endSection();
                    }
                }
            });
            prepareCaller(loader, fragment, "loadData");
            prepareCaller(loader, manager, "a", boolean.class, boolean.class, boolean.class,
                    callback);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not configure cache-first home refresh", ex);
        }
    }

    private static int itemCount(Object items) {
        return items instanceof List ? ((List<?>) items).size() : 0;
    }

    private static final class AfterHomeDraw implements ViewTreeObserver.OnDrawListener, Runnable {
        private static final long DRAW_TIMEOUT_MS = 1000;

        private final Handler handler = new Handler(Looper.getMainLooper());
        private final View view;
        private final Runnable refresh;
        private boolean drawScheduled;
        private boolean drawFinished;
        private boolean finished;

        AfterHomeDraw(View view, Runnable refresh) {
            this.view = view;
            this.refresh = refresh;
        }

        void schedule() {
            view.getViewTreeObserver().addOnDrawListener(this);
            handler.postDelayed(this, DRAW_TIMEOUT_MS);
        }

        @Override
        public void onDraw() {
            if (drawScheduled || !view.isShown()) {
                return;
            }
            drawScheduled = true;
            if (Build.VERSION.SDK_INT >= 29 && view.isHardwareAccelerated()) {
                view.getViewTreeObserver().registerFrameCommitCallback(() -> handler.post(this::afterDraw));
            } else {
                handler.post(this::afterDraw);
            }
        }

        private void afterDraw() {
            drawFinished = true;
            run();
        }

        @Override
        public void run() {
            if (finished) {
                return;
            }
            finished = true;
            handler.removeCallbacks(this);
            ViewTreeObserver observer = view.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnDrawListener(this);
            }
            Log.i(TAG, drawFinished ? "Cached home draw finished; resuming the initial refresh"
                    : "Home draw wait expired; resuming the initial refresh");
            refresh.run();
        }
    }

    private static Method findConsentProceedMethod(Method originalDialog) {
        Class<?>[] expectedParams = originalDialog.getParameterTypes();
        Method found = null;
        for (Method candidate : originalDialog.getDeclaringClass().getDeclaredMethods()) {
            if (candidate.isSynthetic()
                    && java.lang.reflect.Modifier.isStatic(candidate.getModifiers())
                    && candidate.getReturnType() == void.class
                    && Arrays.equals(candidate.getParameterTypes(), expectedParams)) {
                if (found != null) {
                    return null;
                }
                found = candidate;
            }
        }
        if (found != null) {
            found.setAccessible(true);
        }
        return found;
    }

    private void installConsentHook(ClassLoader loader, Method agree, Method originalDialog,
            Method proceed) {
        if (agree == null || originalDialog == null || proceed == null) {
            return;
        }
        try {
            hook(originalDialog).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                Activity activity = (Activity) chain.getArg(0);
                Object controller = chain.getThisObject();
                Object callback = chain.getArg(1);
                boolean scheduled = new Handler(Looper.getMainLooper()).post(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    try {
                        agree.invoke(null);
                        proceed.invoke(null, activity, callback);
                        Log.i(TAG, "Completed the selected first-run consent flow");
                    } catch (ReflectiveOperationException ex) {
                        Log.e(TAG, "First-run consent flow failed", ex);
                        try {
                            getInvoker(originalDialog).setType(Invoker.Type.ORIGIN)
                                    .invoke(controller, activity, callback);
                        } catch (ReflectiveOperationException | RuntimeException fallbackError) {
                            Log.e(TAG, "Could not restore the original dialog", fallbackError);
                        }
                    }
                });
                return scheduled ? null : chain.proceed();
            });
        } catch (RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not locate the first-run consent flow", ex);
        }
    }

    private void prepareCaller(ClassLoader loader, String owner, String name,
            Object... parameterTypes) {
        try {
            deoptimize(method(loader, owner, name, parameterTypes));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.w(TAG, "Could not prepare " + owner + "." + name, ex);
        }
    }

    private void replace(ClassLoader loader, String owner, String name,
            Object value, String action, Object... parameterTypes) {
        hookTarget(loader, owner, name, chain -> {
            Log.i(TAG, "Skipped " + action);
            return value;
        }, parameterTypes);
    }

    private void hookTarget(ClassLoader loader, String owner, String name, Hooker callback,
            Object... parameterTypes) {
        try {
            hook(method(loader, owner, name, parameterTypes))
                    .setExceptionMode(ExceptionMode.PROTECTIVE).intercept(callback);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Log.e(TAG, "Could not hook " + owner + "." + name, ex);
        }
    }

    private static Method methodOrNull(ClassLoader loader, String owner, String name,
            Object... parameterTypes) {
        try {
            return method(loader, owner, name, parameterTypes);
        } catch (ReflectiveOperationException | LinkageError ex) {
            Log.w(TAG, "Could not resolve " + owner + "." + name, ex);
            return null;
        }
    }

    private static Method method(ClassLoader loader, String owner, String name,
            Object... parameterTypes) throws ReflectiveOperationException {
        Class<?>[] types = new Class<?>[parameterTypes.length];
        for (int index = 0; index < types.length; index++) {
            Object type = parameterTypes[index];
            types[index] = type instanceof Class<?> ? (Class<?>) type
                    : Class.forName((String) type, false, loader);
        }
        Method method = Class.forName(APP + owner, false, loader).getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    private static Field fieldOrNull(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException ex) {
            Log.w(TAG, "Could not resolve field " + owner.getName() + "." + name);
            return null;
        }
    }

    private static View getView(Object owner, Field field) {
        if (owner == null || field == null) {
            return null;
        }
        try {
            Object value = field.get(owner);
            return value instanceof View ? (View) value : null;
        } catch (IllegalAccessException ex) {
            return null;
        }
    }

    private static View viewField(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (View) field.get(owner);
    }

    private static void hideEntryView(View entry) {
        if (entry == null) {
            return;
        }
        entry.setVisibility(View.GONE);
        entry.setOnClickListener(null);
        entry.setClickable(false);
    }
}
