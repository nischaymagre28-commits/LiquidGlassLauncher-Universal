package com.liquidglass.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.os.Build;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Loads ALL launchable apps (both system apps and downloaded apps),
 * assigns brand-matched liquid glass colors and custom 3D glyph identifiers.
 */
public class AppRepository {

    public static List<AppInfo> loadAllApps(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        String selfPkg = ctx.getPackageName();

        Intent mainIntent = new Intent(Intent.ACTION_MAIN);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved;
        try {
            resolved = pm.queryIntentActivities(mainIntent, 0);
        } catch (Throwable t) {
            resolved = new ArrayList<>();
        }

        Set<String> seen = new HashSet<>();
        List<AppInfo> result = new ArrayList<>();

        for (ResolveInfo ri : resolved) {
            if (ri == null || ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            String cls = ri.activityInfo.name;
            if (pkg == null || cls == null || pkg.equals(selfPkg)) continue;

            String key = pkg + "/" + cls;
            if (!seen.add(key)) continue;

            String label;
            try {
                CharSequence cs = ri.loadLabel(pm);
                label = (cs != null && cs.length() > 0) ? cs.toString().trim() : pkg;
            } catch (Throwable ignored) {
                label = pkg;
            }

            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            boolean isSystem = ai != null && (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            int cat = -1;
            if (ai != null && Build.VERSION.SDK_INT >= 26) {
                cat = ai.category;
            }

            String glyphKey = resolveGlyphKey(pkg, label, cat);
            int brandColor = resolveBrandColor(pkg, glyphKey, label);
            result.add(new AppInfo(label, pkg, cls, isSystem, cat, brandColor, glyphKey));
        }

        // Apply custom saved order first, then alphabetical
        Collator collator = Collator.getInstance(Locale.getDefault());
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(result, (a, b) -> collator.compare(a.label, b.label));

        String orderCsv = Prefs.get(ctx).getAppOrder();
        if (orderCsv != null && !orderCsv.isEmpty()) {
            Map<String, Integer> orderMap = new HashMap<>();
            String[] parts = orderCsv.split(",");
            for (int i = 0; i < parts.length; i++) {
                orderMap.put(parts[i], i);
            }
            Collections.sort(result, (a, b) -> {
                Integer ia = orderMap.get(a.getKey());
                Integer ib = orderMap.get(b.getKey());
                if (ia != null && ib != null) return Integer.compare(ia, ib);
                if (ia != null) return -1;
                if (ib != null) return 1;
                return collator.compare(a.label, b.label);
            });
        }
        return result;
    }

    public static List<AppInfo> selectDockApps(Context ctx, List<AppInfo> allApps, int dockCount) {
        List<AppInfo> dock = new ArrayList<>();
        if (allApps.isEmpty()) return dock;

        Set<String> used = new HashSet<>();
        String saved = Prefs.get(ctx).getDockOrder();
        if (saved != null && !saved.isEmpty()) {
            String[] keys = saved.split(",");
            for (String k : keys) {
                if (dock.size() >= dockCount) break;
                for (AppInfo app : allApps) {
                    if (app.getKey().equals(k) && used.add(app.getKey())) {
                        dock.add(app);
                        break;
                    }
                }
            }
        }

        if (dock.size() < dockCount) {
            // Smart default favorites: Phone, Messages, WhatsApp, Chrome/Browser, Camera
            List<String> preferredGlyphs = Arrays.asList("phone", "messages", "whatsapp", "browser", "camera", "music");
            for (String g : preferredGlyphs) {
                if (dock.size() >= dockCount) break;
                for (AppInfo app : allApps) {
                    if (g.equals(app.glyphKey) && used.add(app.getKey())) {
                        dock.add(app);
                        break;
                    }
                }
            }
        }

        for (AppInfo app : allApps) {
            if (dock.size() >= dockCount) break;
            if (used.add(app.getKey())) {
                dock.add(app);
            }
        }
        return dock;
    }

    public static void saveDockOrder(Context ctx, List<AppInfo> dockApps) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < dockApps.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(dockApps.get(i).getKey());
        }
        Prefs.get(ctx).setDockOrder(sb.toString());
    }

    public static String resolveGlyphKey(String pkg, String label, int category) {
        String p = pkg.toLowerCase(Locale.ROOT);
        String l = label.toLowerCase(Locale.ROOT);

        // Specific popular apps first
        if (p.contains("whatsapp.w4b")) return "whatsapp";
        if (p.contains("whatsapp")) return "whatsapp";
        if (p.contains("facebook.orca") || p.contains("messenger")) return "messenger";
        if (p.contains("facebook")) return "facebook";
        if (p.contains("instagram")) return "instagram";
        if (p.contains("youtube.music") || l.contains("yt music")) return "ytmusic";
        if (p.contains("youtube")) return "youtube";
        if (p.contains("telegram")) return "telegram";
        if (p.contains("snapchat")) return "snapchat";
        if (p.contains("twitter") || p.contains("com.x.")) return "twitter";
        if (p.contains("musically") || p.contains("tiktok") || p.contains("moj") || p.contains("josh")) return "tiktok";
        if (p.contains("discord")) return "discord";
        if (p.contains("linkedin")) return "linkedin";
        if (p.contains("reddit")) return "reddit";
        if (p.contains("pinterest")) return "pinterest";
        if (p.contains("spotify")) return "spotify";
        if (p.contains("netflix")) return "netflix";
        if (p.contains("amazon.avod") || p.contains("primevideo") || l.contains("prime video")) return "prime";
        if (p.contains("hotstar") || p.contains("jiohotstar")) return "video";
        if (p.contains("jiosaavn") || p.contains("gaana") || p.contains("wynk") || p.contains("resso") || p.contains("music")) return "music";
        if (p.contains("vlc") || p.contains("mxtech") || p.contains("videoplayer")) return "video";
        if (p.contains("phonepe") || p.contains("paytm") || p.contains("paisa") || p.contains("gpay") || p.contains("bhim") || p.contains("upi") || l.contains("pay")) return "wallet";
        if (p.contains("amazon") || p.contains("flipkart") || p.contains("meesho") || p.contains("myntra") || p.contains("shop")) return "shopping";
        if (p.contains("zomato") || p.contains("swiggy") || p.contains("food") || p.contains("blinkit") || p.contains("zepto")) return "food";
        if (p.contains("uber") || p.contains("ola") || p.contains("rapido")) return "car";
        if (p.contains("zoom") || p.contains("tachyon") || l.equals("meet") || p.contains("teams")) return "videocall";
        if (p.contains("truecaller")) return "phone";
        if (p.contains("gemini") || p.contains("bard") || p.contains("openai") || p.contains("chatgpt") || p.contains("copilot") || p.contains("claude")) return "sparkle";
        if (p.contains("googlequicksearchbox") || l.equals("google")) return "search";
        if (p.contains("vending") || l.contains("play store") || p.contains("market") || p.contains("appstore")) return "playstore";
        if (p.contains("gmail") || p.contains("email") || p.contains("mail") || l.contains("mail")) return "mail";
        if (p.contains("maps") || l.contains("maps")) return "maps";
        if (p.contains("drive")) return "drive";
        if (p.contains("translate")) return "translate";
        if (p.contains("docs") || p.contains("word") || p.contains("office") || p.contains("pdf")) return "document";
        if (p.contains("keep") || p.contains("notes") || p.contains("memo") || l.contains("note")) return "notes";
        if (p.contains("calendar") || l.contains("calendar")) return "calendar";
        if (p.contains("deskclock") || p.contains("alarmclock") || p.contains(".clock") || l.equals("clock")) return "clock";
        if (p.contains("calculator") || l.contains("calc")) return "calculator";
        if (p.contains("camera") || l.contains("camera")) return "camera";
        if (p.contains("gallery") || p.contains("photos") || p.contains("albums") || l.contains("photos") || l.contains("gallery")) return "gallery";
        if (p.contains("dialer") || p.contains("telecom") || p.contains("incallui") || l.equals("phone")) return "phone";
        if (p.contains("messaging") || p.contains("mms") || p.contains("sms") || l.equals("messages") || l.equals("message")) return "messages";
        if (p.contains("contacts") || l.contains("contacts")) return "contacts";
        if (p.contains("chrome") || p.contains("browser") || p.contains("firefox") || p.contains("brave") || p.contains("opera") || p.contains("edge") || l.contains("browser")) return "browser";
        if (p.contains("settings") || l.equals("settings")) return "settings";
        if (p.contains("filemanager") || p.contains("documentsui") || p.contains("files") || l.contains("files") || l.contains("my files")) return "files";
        if (p.contains("weather") || l.contains("weather")) return "weather";
        if (p.contains("recorder") || p.contains("soundrec") || l.contains("recorder")) return "mic";
        if (p.contains("compass") || l.contains("compass")) return "compass";
        if (p.contains("flashlight") || p.contains("torch") || l.contains("torch")) return "flashlight";
        if (p.contains("radio") || p.contains("fm")) return "radio";
        if (p.contains("download")) return "download";
        if (p.contains("health") || p.contains("fitness") || p.contains("pedometer") || l.contains("fit")) return "heart";
        if (p.contains("security") || p.contains("cleaner") || p.contains("safecenter") || p.contains("shield") || p.contains("antivirus") || p.contains("vpn")) return "shield";
        if (p.contains("bank") || p.contains("sbi") || p.contains("hdfc") || p.contains("icici") || p.contains("axis") || p.contains("kotak") || l.contains("bank")) return "bank";
        if (p.contains("news") || l.contains("news")) return "news";
        if (p.contains("theme") || l.contains("theme")) return "palette";
        if (p.contains("share") || p.contains("nearby") || p.contains("xender")) return "share";
        if (p.contains("sim") || p.contains("stk")) return "sim";
        if (p.contains("home") && p.contains("google")) return "home";
        if (p.contains("book") || p.contains("kindle") || l.contains("books")) return "book";

        // Games detection
        if (Build.VERSION.SDK_INT >= 26) {
            if (category == ApplicationInfo.CATEGORY_GAME) return "game";
            if (category == ApplicationInfo.CATEGORY_AUDIO) return "music";
            if (category == ApplicationInfo.CATEGORY_VIDEO) return "video";
            if (category == ApplicationInfo.CATEGORY_IMAGE) return "gallery";
            if (category == ApplicationInfo.CATEGORY_MAPS) return "maps";
            if (category == ApplicationInfo.CATEGORY_NEWS) return "news";
        }
        if (p.contains("game") || p.contains("pubg") || p.contains("bgmi") || p.contains("freefire")
                || p.contains("roblox") || p.contains("minecraft") || p.contains("supercell")
                || p.contains("clash") || p.contains("cod") || p.contains("ludo") || p.contains("chess")
                || p.contains("carrom") || p.contains("racing") || p.contains("subway") || p.contains("candy")
                || l.contains("game")) {
            return "game";
        }

        // Dynamic extracted icon fallback (still encased in the exact photorealistic liquid glass orb!)
        return "dynamic";
    }

    public static int resolveBrandColor(String pkg, String glyphKey, String label) {
        String p = pkg.toLowerCase(Locale.ROOT);
        switch (glyphKey) {
            case "whatsapp": return Color.parseColor("#FF1BE86C");
            case "phone": return Color.parseColor("#FF19EB78");
            case "messages": return Color.parseColor("#FF28A5FF");
            case "facebook": return Color.parseColor("#FF1877F2");
            case "messenger": return Color.parseColor("#FF8E44FF");
            case "instagram": return Color.parseColor("#FFFF2E93");
            case "youtube": return Color.parseColor("#FFFF2442");
            case "ytmusic": return Color.parseColor("#FFFF2E55");
            case "telegram": return Color.parseColor("#FF2AABEE");
            case "snapchat": return Color.parseColor("#FFFFEA28");
            case "twitter": return Color.parseColor("#FF4DC4FF");
            case "tiktok": return Color.parseColor("#FF00F2EA");
            case "discord": return Color.parseColor("#FF6875FF");
            case "linkedin": return Color.parseColor("#FF0A85E2");
            case "reddit": return Color.parseColor("#FFFF5722");
            case "pinterest": return Color.parseColor("#FFE60023");
            case "spotify": return Color.parseColor("#FF1ED760");
            case "netflix": return Color.parseColor("#FFFF1A2E");
            case "prime": return Color.parseColor("#FF00A8E1");
            case "video": return p.contains("hotstar") ? Color.parseColor("#FF2F6BFF") : Color.parseColor("#FFFF3B6B");
            case "music": return Color.parseColor("#FFB53BFF");
            case "wallet": return p.contains("phonepe") ? Color.parseColor("#FF7C3AED")
                    : p.contains("paytm") ? Color.parseColor("#FF00BAF2")
                    : Color.parseColor("#FF1BE89E");
            case "shopping": return p.contains("flipkart") ? Color.parseColor("#FF2874F0")
                    : p.contains("meesho") ? Color.parseColor("#FFFF2E88")
                    : Color.parseColor("#FFFF9900");
            case "food": return p.contains("swiggy") ? Color.parseColor("#FFFF7A18") : Color.parseColor("#FFFF2D47");
            case "car": return Color.parseColor("#FF39E8A8");
            case "videocall": return Color.parseColor("#FF00C982");
            case "sparkle": return Color.parseColor("#FF66A6FF");
            case "search": return Color.parseColor("#FF42A5FF");
            case "playstore": return Color.parseColor("#FF15DFB4");
            case "mail": return Color.parseColor("#FFFF4558");
            case "maps": return Color.parseColor("#FF26E07F");
            case "drive": return Color.parseColor("#FF19B5FE");
            case "translate": return Color.parseColor("#FF3D8BFF");
            case "document": return Color.parseColor("#FF2E8BFF");
            case "notes": return Color.parseColor("#FFFFC933");
            case "calendar": return Color.parseColor("#FF3D9BFF");
            case "clock": return Color.parseColor("#FF3BE2FF");
            case "calculator": return Color.parseColor("#FF12EB6E"); // Iconic emerald green like reference photo!
            case "camera": return Color.parseColor("#FF9FB4C7");
            case "gallery": return Color.parseColor("#FFFF57B2");
            case "contacts": return Color.parseColor("#FF37B2FF");
            case "browser": return Color.parseColor("#FF28C6FF");
            case "settings": return Color.parseColor("#FF80A4B8");
            case "files": return Color.parseColor("#FFFFB020");
            case "weather": return Color.parseColor("#FF38C8FF");
            case "mic": return Color.parseColor("#FFFF4F6D");
            case "compass": return Color.parseColor("#FF20E6B8");
            case "flashlight": return Color.parseColor("#FFFFD84D");
            case "radio": return Color.parseColor("#FFFF6B3D");
            case "download": return Color.parseColor("#FF1EE89A");
            case "heart": return Color.parseColor("#FFFF3864");
            case "shield": return Color.parseColor("#FF1CE87A");
            case "bank": return Color.parseColor("#FF2998FF");
            case "news": return Color.parseColor("#FFFF6B4A");
            case "palette": return Color.parseColor("#FFC84BFF");
            case "share": return Color.parseColor("#FF2EE6D6");
            case "sim": return Color.parseColor("#FF22E5A0");
            case "home": return Color.parseColor("#FF2DD4BF");
            case "book": return Color.parseColor("#FF58B4FF");
            case "game": return pickGameAccent(pkg + label);
            default: return Color.parseColor("#FF22E588"); // overridden dynamically from real app icon!
        }
    }

    private static int pickGameAccent(String seed) {
        int[] gameColors = {
                Color.parseColor("#FF00F0A8"),
                Color.parseColor("#FFFF3D7F"),
                Color.parseColor("#FF7C4DFF"),
                Color.parseColor("#FFFF9100"),
                Color.parseColor("#FF00C8FF")
        };
        int h = Math.abs(seed.hashCode());
        return gameColors[h % gameColors.length];
    }
}
