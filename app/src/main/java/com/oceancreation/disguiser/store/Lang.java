package com.oceancreation.disguiser.store;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Tiny two-language string table with instant switching (no resource reload required). */
public final class Lang {

    public static final String ZH = "zh";
    public static final String EN = "en";
    public static final String SYSTEM = "system";

    private static final Map<String, String[]> TABLE = new HashMap<>();
    private static String setting = SYSTEM;
    private static String current = ZH;

    private Lang() {
    }

    private static void p(String key, String zh, String en) {
        TABLE.put(key, new String[]{zh, en});
    }

    static {
        p("app_name", "Disguiser", "Disguiser");

        // bottom navigation
        p("nav_home", "首页", "Home");
        p("nav_manage", "管理", "Manage");
        p("nav_settings", "设置", "Settings");

        // home
        p("home_unit", "个伪装应用", "disguised apps");
        p("home_sign_ready", "签名密钥 · 已就绪", "Signing key · ready");
        p("home_sign_missing", "签名密钥 · 未设置", "Signing key · not set");
        p("home_add", "添加伪装应用", "Add disguised app");
        p("home_games_title", "内置小游戏", "Built-in mini games");
        p("home_games_desc", "4 款 · 俄罗斯方块 / 2048 / 贪吃蛇 / 扫雷", "4 games · Tetris / 2048 / Snake / Minesweeper");
        p("home_how_title", "工作原理", "How it works");
        p("home_how_1", "设置应用名、包名、版本与图标", "Set the app name, package name, version and icon");
        p("home_how_2", "选择启动行为：无操作、打开 Activity 或小游戏", "Choose the launch behavior: do nothing, open an Activity or a mini game");
        p("home_how_3", "用当前签名现场打包 APK 并调起系统安装器", "Build and sign the APK on device, then hand it to the system installer");
        p("home_manage_shortcut", "管理伪装应用", "Manage disguised apps");
        p("home_sign_shortcut", "签名设置", "Signing settings");

        // manage
        p("manage_title", "管理", "Manage");
        p("manage_count", "%d 个伪装应用", "%d disguised apps");
        p("manage_empty", "还没有伪装应用", "No disguised apps yet");
        p("manage_empty_desc", "点击下方按钮创建第一个", "Tap the button below to create your first one");
        p("manage_add", "添加", "Add");
        p("manage_install", "安装", "Install");
        p("manage_delete", "删除", "Delete");
        p("manage_delete_title", "删除伪装应用", "Delete disguised app");
        p("manage_delete_msg", "将删除「%s」的记录以及已生成的 APK。", "This removes the record and the generated APK for \"%s\".");
        p("manage_cancel", "取消", "Cancel");
        p("manage_confirm", "删除", "Delete");
        p("manage_deleted", "已删除", "Deleted");
        p("manage_rescan_done", "已重新扫描", "Rescanned");
        p("manage_rescanning", "正在扫描已安装的伪装应用…", "Scanning installed disguised apps…");
        p("manage_apk_missing", "APK 文件不存在，请重新生成", "The APK file is gone, rebuild it first");
        p("manage_action_none", "启动：无操作", "Launch: do nothing");
        p("manage_action_activity", "启动：打开 %s", "Launch: open %s");
        p("manage_action_game", "启动：小游戏 · %s", "Launch: mini game · %s");
        p("manage_version", "v%s (%d)", "v%s (%d)");
        p("manage_no_icon", "无桌面图标", "No launcher icon");
        p("manage_launch", "启动", "Launch");
        p("manage_not_installed", "尚未安装该应用", "The app is not installed yet");
        p("manage_need_install_permission", "请允许「Disguiser」安装未知应用", "Please allow Disguiser to install unknown apps");
        p("manage_installer_open", "已调起系统安装器", "System installer opened");
        p("conflict_title", "需要先卸载原应用", "Uninstall required first");
        p("conflict_msg", "设备上的 %2$s（%1$s）与当前签名不一致，需要先卸载原应用才能继续安装。", "The installed app %2$s (%1$s) is signed with a different key. Uninstall it before installing.");
        p("conflict_uninstall", "卸载原应用", "Uninstall");
        p("conflict_still_there", "原应用仍在，已暂停安装", "The original app is still installed; installation paused");
        p("priv_working", "正在通过 %s 处理…", "Working via %s…");
        p("priv_install_ok", "已通过 %s 安装", "Installed via %s");
        p("priv_install_fail", "%s 安装失败：%s", "%s install failed: %s");
        p("priv_uninstall_ok", "已通过 %s 卸载", "Uninstalled via %s");
        p("priv_uninstall_fail", "%s 卸载失败：%s", "%s uninstall failed: %s");
        p("manage_uninstall_app", "卸载应用", "Uninstall app");
        p("manage_uninstall_not_installed", "应用未安装", "Not installed");
        p("manage_share", "分享", "Share");
        p("manage_export_template", "导出模板", "Export template");
        p("manage_template_exported", "模板已导出", "Template exported");
        p("manage_template_export_fail", "导出失败：%s", "Export failed: %s");
        p("editor_import_template", "导入模板", "Import template");
        p("editor_template_imported", "模板已导入，可继续修改", "Template imported; edit freely");
        p("editor_template_fail", "模板导入失败：%s", "Template import failed: %s");
        p("sec_privilege", "安装与卸载方式", "Install & uninstall backend");
        p("priv_shizuku", "使用 Shizuku", "Use Shizuku");
        p("priv_dhizuku", "使用 Dhizuku", "Use Dhizuku");
        p("priv_root", "使用 Root", "Use Root (su)");
        p("priv_order_hint", "优先级：Shizuku → Dhizuku → Root → 系统默认安装器", "Priority: Shizuku → Dhizuku → Root → system installer");
        p("priv_state_ready", "已就绪", "Ready");
        p("priv_state_need", "点击授权", "Tap to authorize");
        p("priv_state_unavailable", "不可用（未安装或未运行）", "Unavailable (not installed or not running)");
        p("priv_state_off", "已关闭", "Off");

        // editor
        p("editor_title_add", "添加伪装应用", "Add disguised app");
        p("editor_title_edit", "编辑伪装应用", "Edit disguised app");
        p("sec_icon", "图标", "Icon");
        p("sec_basic", "基本信息", "Basic info");
        p("sec_launch", "启动行为", "Launch behavior");
        p("editor_fill_from_app", "从已安装应用获取", "Fill from installed app");
        p("editor_icon_from_image", "选择图片", "Pick image");
        p("editor_icon_default", "当前使用默认图标", "Using the default icon");
        p("editor_icon_custom", "已选择自定义图标", "Custom icon selected");
        p("icon_show_title", "在桌面显示图标", "Show icon on launcher");
        p("icon_show_desc", "关闭后桌面不显示该应用，仍可由其他应用通过 Activity 入口启动", "When off, the app gets no launcher entry; it can still be started directly through its Activity");
        p("field_label", "应用名称", "App name");
        p("field_package", "包名", "Package name");
        p("field_version_name", "版本名", "Version name");
        p("field_version_code", "版本号", "Version code");
        p("hint_label", "显示在桌面上的名称", "Shown on the launcher");
        p("hint_package", "com.example.app", "com.example.app");
        p("hint_version_name", "1.0.0", "1.0.0");
        p("hint_version_code", "1", "1");
        p("editor_pkg_conflict", "该包名已被本机已安装应用占用，安装时会先卸载原应用", "This package name is already installed; the original app will be uninstalled first");
        p("editor_pkg_self", "该包名属于 Disguiser 自身", "This package name belongs to Disguiser itself");
        p("err_pkg_self", "包名不能与 Disguiser 自身相同", "Package name cannot be Disguiser's own");
        p("opt_none", "无操作", "Do nothing");
        p("opt_none_desc", "显示空白界面并保持在前台", "Show a blank screen and stay in the foreground");
        p("opt_activity", "打开另一个 Activity", "Open another Activity");
        p("opt_activity_desc", "启动后跳转到指定应用的指定 Activity", "Jump to a specific Activity of an app");
        p("opt_game", "启动小游戏", "Start a mini game");
        p("opt_game_desc", "进入内置小游戏并保持焦点", "Enter a built-in mini game and keep focus");
        p("field_target_pkg", "目标包名", "Target package");
        p("hint_target_pkg", "留空表示本应用", "Empty means this app");
        p("field_target_activity", "目标 Activity", "Target Activity");
        p("hint_target_activity", "如 .SettingsActivity 或完整类名", "e.g. .SettingsActivity or a full class name");
        p("field_intent_action", "Intent Action（可选）", "Intent action (optional)");
        p("hint_intent_action", "android.intent.action.VIEW", "android.intent.action.VIEW");
        p("field_data", "Data URI（可选）", "Data URI (optional)");
        p("hint_data", "https://… 或 sms:…", "https://… or sms:…");
        p("editor_generate", "生成并安装", "Build & install");
        p("editor_generating", "正在生成 APK…", "Building APK…");
        p("err_label", "请填写应用名称", "Please enter an app name");
        p("err_package", "包名格式不正确，例如 com.example.app", "Invalid package name, e.g. com.example.app");
        p("err_version_name", "请填写版本名", "Please enter a version name");
        p("err_version_code", "版本号需要是正整数", "Version code must be a positive integer");
        p("err_activity", "请填写目标 Activity", "Please enter the target Activity");
        p("err_build_failed", "生成失败：%s", "Build failed: %s");
        p("no_sign_title", "尚未设置签名密钥", "No signing key yet");
        p("no_sign_msg", "生成伪装 APK 需要签名密钥，现在随机生成一个吗？", "Building a disguised APK needs a signing key. Generate one now?");
        p("action_generate", "随机生成", "Generate");
        p("action_cancel", "取消", "Cancel");
        p("action_ok", "确定", "OK");
        p("build_done", "已生成，正在调起安装器", "Built. Opening the installer…");

        // games
        p("game_tetris", "俄罗斯方块", "Tetris");
        p("game_tetris_desc", "经典消除，随等级提速", "Classic line clearing, speeds up with level");
        p("game_g2048", "2048", "2048");
        p("game_g2048_desc", "滑动合并数字到 2048", "Swipe and merge tiles up to 2048");
        p("game_snake", "贪吃蛇", "Snake");
        p("game_snake_desc", "吃豆变长，别撞墙", "Eat and grow, don't hit the walls");
        p("game_mines", "扫雷", "Minesweeper");
        p("game_mines_desc", "9×9 棋盘，长按插旗", "9×9 board, long press to flag");

        // app picker
        p("picker_title", "选择已安装应用", "Pick an installed app");
        p("picker_empty", "没有可用的应用", "No apps available");
        p("picker_loading", "正在读取应用列表…", "Loading apps…");

        // settings
        p("settings_title", "设置", "Settings");
        p("sec_language", "语言", "Language");
        p("lang_system", "跟随系统", "System");
        p("lang_zh", "简体中文", "简体中文");
        p("lang_en", "English", "English");
        p("sec_signing", "签名", "Signing");
        p("sign_none", "未设置签名密钥", "No signing key");
        p("sign_none_desc", "生成伪装 APK 前需要一把签名密钥。密钥只保存在本机。", "A signing key is required before building APKs. It never leaves this device.");
        p("sign_generate", "随机生成", "Generate");
        p("sign_import", "导入签名", "Import");
        p("sign_export", "导出", "Export");
        p("sign_regenerate", "重新生成", "Regenerate");
        p("sign_remove", "移除", "Remove");
        p("sign_alias", "别名", "Alias");
        p("sign_algorithm", "算法", "Algorithm");
        p("sign_fingerprint", "SHA-256 指纹", "SHA-256 fingerprint");
        p("sign_created", "创建时间", "Created");
        p("sign_source_random", "随机生成", "Generated on device");
        p("sign_source_import", "导入", "Imported");
        p("sign_confirm_regen_title", "重新生成签名密钥？", "Regenerate the signing key?");
        p("sign_confirm_regen_msg", "更换密钥后，已安装的伪装应用无法再用新 APK 覆盖升级，只能卸载重装。", "After changing the key, already installed disguised apps can no longer be updated in place and must be uninstalled first.");
        p("sign_confirm_remove_title", "移除签名密钥？", "Remove the signing key?");
        p("sign_confirm_remove_msg", "移除后无法再生成或更新用这把密钥签名的伪装应用，除非重新导入相同的密钥。", "Once removed, you cannot build or update apps signed with this key unless you import the same key again.");
        p("sign_generating", "正在生成密钥…", "Generating key…");
        p("sign_ready", "签名密钥已就绪", "Signing key is ready");
        p("sign_import_title", "导入签名", "Import signing key");
        p("sign_import_msg", "支持 PKCS#12（.p12 / .pfx）密钥库。请先选择文件并输入密钥库密码。", "Supports PKCS#12 (.p12 / .pfx) keystores. Pick a file and enter the keystore password.");
        p("sign_import_pick", "选择文件", "Choose file");
        p("sign_import_file", "文件", "File");
        p("sign_import_no_file", "尚未选择文件", "No file selected");
        p("sign_import_pwd", "密钥库密码", "Keystore password");
        p("sign_import_ok", "导入", "Import");
        p("sign_import_fail", "导入失败：%s", "Import failed: %s");
        p("sign_import_done", "签名已导入", "Signing key imported");
        p("sign_export_done", "签名已导出", "Signing key exported");
        p("sign_export_fail", "导出失败：%s", "Export failed: %s");
        p("sign_none_to_export", "还没有可导出的签名", "There is no signing key to export");
        p("sign_removed", "已移除", "Removed");
        p("sec_about", "关于", "About");
        p("about_version", "版本", "Version");
        p("about_desc", "在设备上现场打包并签名的伪装应用生成器。", "A generator for disguised apps, built and signed right on the device.");
    }

    public static void init(Context c) {
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences("disguiser", Context.MODE_PRIVATE);
        setting = sp.getString("lang", SYSTEM);
        resolve();
    }

    public static void set(Context c, String value) {
        setting = value;
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences("disguiser", Context.MODE_PRIVATE);
        sp.edit().putString("lang", value).apply();
        resolve();
    }

    public static String setting() {
        return setting;
    }

    public static String localeCode() {
        return current;
    }

    public static boolean isZh() {
        return ZH.equals(current);
    }

    private static void resolve() {
        if (SYSTEM.equals(setting)) {
            String lang = Locale.getDefault().getLanguage();
            current = (lang != null && lang.toLowerCase(Locale.ROOT).startsWith("zh")) ? ZH : EN;
        } else {
            current = setting;
        }
    }

    public static String t(String key) {
        String[] v = TABLE.get(key);
        if (v == null) return key;
        return v[ZH.equals(current) ? 0 : 1];
    }

    public static String f(String key, Object... args) {
        return String.format(Locale.ROOT, t(key), args);
    }
}
