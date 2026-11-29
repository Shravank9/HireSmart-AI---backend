package com.hiresmart.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DeviceParserUtil {

    private static final Pattern ANDROID_BUILD_PATTERN = Pattern.compile(";\\s*([A-Za-z0-9_\\-\\s]+?)\\s+Build/", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANDROID_MODEL_FALLBACK = Pattern.compile(";\\s*([A-Za-z0-9_\\-\\s]+?)\\s*\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANDROID_VER_PATTERN = Pattern.compile("Android\\s+([0-9\\.]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BROWSER_VERSION_PATTERN = Pattern.compile("(Chrome|Firefox|Edg|Version|OPR)\\/([0-9\\.]+)", Pattern.CASE_INSENSITIVE);

    public static class DeviceInfo {
        private final String deviceModel;
        private final String os;
        private final String browser;

        public DeviceInfo(String deviceModel, String os, String browser) {
            this.deviceModel = deviceModel;
            this.os = os;
            this.browser = browser;
        }

        public String getDeviceModel() { return deviceModel; }
        public String getOs() { return os; }
        public String getBrowser() { return browser; }

        public String getFullDisplayString() {
            return deviceModel + " • " + os + " • " + browser;
        }
    }

    public static DeviceInfo parseUserAgent(String ua, String clientOverride) {
        String cleanUa = (ua != null) ? ua : "";
        String os = detectOs(cleanUa);
        String browser = detectBrowser(cleanUa);
        String deviceModel;

        if (clientOverride != null && !clientOverride.trim().isEmpty() && !clientOverride.equalsIgnoreCase("undefined") && !clientOverride.equalsIgnoreCase("null")) {
            deviceModel = clientOverride.trim();
        } else {
            deviceModel = detectDeviceModel(cleanUa);
        }

        return new DeviceInfo(deviceModel, os, browser);
    }

    private static String detectDeviceModel(String ua) {
        if (ua == null || ua.isBlank()) {
            return "Standard Client Device";
        }

        // 1. Android devices with hardware model in UA
        if (ua.contains("Android")) {
            Matcher buildMatcher = ANDROID_BUILD_PATTERN.matcher(ua);
            if (buildMatcher.find()) {
                String candidate = buildMatcher.group(1).trim();
                if (!candidate.equalsIgnoreCase("K") && candidate.length() > 2) {
                    return resolveBrandPrefix(candidate);
                }
            }
            Matcher altMatcher = ANDROID_MODEL_FALLBACK.matcher(ua);
            if (altMatcher.find()) {
                String candidate = altMatcher.group(1).trim();
                if (!candidate.equalsIgnoreCase("K") && !candidate.equalsIgnoreCase("wv") && !candidate.equalsIgnoreCase("Mobile") && candidate.length() > 2) {
                    return resolveBrandPrefix(candidate);
                }
            }
            return "Android Smartphone";
        }

        // 2. iOS devices
        if (ua.contains("iPhone")) {
            return "Apple iPhone";
        }
        if (ua.contains("iPad")) {
            return "Apple iPad";
        }

        // 3. Desktop / Laptop OS
        if (ua.contains("Windows NT 10.0") || ua.contains("Windows NT 11.0")) {
            boolean is64 = ua.contains("Win64") || ua.contains("x64");
            return "Windows PC / Laptop" + (is64 ? " (64-bit)" : "");
        }
        if (ua.contains("Macintosh") || ua.contains("Mac OS X")) {
            return "Apple Mac Workstation / MacBook";
        }
        if (ua.contains("CrOS")) {
            return "Google Chromebook";
        }
        if (ua.contains("Linux")) {
            return "Linux PC / Workstation";
        }

        return "Web Browser Client";
    }

    private static String resolveBrandPrefix(String model) {
        String upper = model.toUpperCase();
        if (upper.startsWith("SM-") || upper.startsWith("GT-") || upper.startsWith("SCH-")) {
            return "Samsung Galaxy (" + model + ")";
        }
        if (upper.startsWith("PIXEL")) {
            return "Google " + model;
        }
        if (upper.startsWith("REDMI") || upper.startsWith("MI ") || upper.startsWith("POCO") || upper.matches("^[0-9]{5,10}[A-Z0-9]+$")) {
            return "Xiaomi / Redmi (" + model + ")";
        }
        if (upper.startsWith("ONEPLUS") || upper.startsWith("CPH") || upper.startsWith("KB2") || upper.startsWith("IN2")) {
            return "OnePlus / Oppo (" + model + ")";
        }
        if (upper.startsWith("V2") || upper.startsWith("V1") || upper.startsWith("VIVO")) {
            return "Vivo (" + model + ")";
        }
        if (upper.startsWith("RMX")) {
            return "Realme (" + model + ")";
        }
        if (upper.startsWith("MOTO") || upper.startsWith("XT")) {
            return "Motorola (" + model + ")";
        }
        return model;
    }

    private static String detectOs(String ua) {
        if (ua == null || ua.isBlank()) return "Standard OS";

        if (ua.contains("Android")) {
            Matcher verMatcher = ANDROID_VER_PATTERN.matcher(ua);
            return verMatcher.find() ? "Android " + verMatcher.group(1) : "Android OS";
        }
        if (ua.contains("iPhone") || ua.contains("iPad")) {
            if (ua.contains("OS ")) {
                int start = ua.indexOf("OS ") + 3;
                int end = ua.indexOf(" ", start);
                if (end > start) {
                    return "iOS " + ua.substring(start, end).replace('_', '.');
                }
            }
            return "iOS";
        }
        if (ua.contains("Windows NT 10.0")) {
            return "Windows 11 / 10";
        }
        if (ua.contains("Windows NT 6.3")) {
            return "Windows 8.1";
        }
        if (ua.contains("Windows NT 6.1")) {
            return "Windows 7";
        }
        if (ua.contains("Macintosh") || ua.contains("Mac OS X")) {
            return "macOS";
        }
        if (ua.contains("CrOS")) {
            return "ChromeOS";
        }
        if (ua.contains("Linux")) {
            return "Linux";
        }
        return "Desktop OS";
    }

    private static String detectBrowser(String ua) {
        if (ua == null || ua.isBlank()) return "Web Browser";

        boolean isMobile = ua.contains("Mobile");
        String suffix = isMobile ? " (Mobile)" : "";

        if (ua.contains("Edg/")) {
            Matcher m = Pattern.compile("Edg\\/([0-9\\.]+)").matcher(ua);
            return (m.find() ? "Microsoft Edge " + m.group(1).split("\\.")[0] : "Microsoft Edge") + suffix;
        }
        if (ua.contains("OPR/") || ua.contains("Opera")) {
            return "Opera Browser" + suffix;
        }
        if (ua.contains("Chrome/")) {
            Matcher m = Pattern.compile("Chrome\\/([0-9\\.]+)").matcher(ua);
            return (m.find() ? "Google Chrome " + m.group(1).split("\\.")[0] : "Google Chrome") + suffix;
        }
        if (ua.contains("Safari/") && !ua.contains("Chrome/")) {
            Matcher m = Pattern.compile("Version\\/([0-9\\.]+)").matcher(ua);
            return (m.find() ? "Apple Safari " + m.group(1).split("\\.")[0] : "Apple Safari") + suffix;
        }
        if (ua.contains("Firefox/")) {
            Matcher m = Pattern.compile("Firefox\\/([0-9\\.]+)").matcher(ua);
            return (m.find() ? "Mozilla Firefox " + m.group(1).split("\\.")[0] : "Mozilla Firefox") + suffix;
        }
        return "Web Browser" + suffix;
    }
}
