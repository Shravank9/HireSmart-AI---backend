package com.hiresmart.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DeviceParserUtil {

    private static final Pattern ANDROID_MODEL_PATTERN = Pattern.compile(";\\s*([A-Za-z0-9_\\-\\s]+?)\\s+Build/", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANDROID_ALT_PATTERN = Pattern.compile(";\\s*([A-Za-z0-9_\\-\\s]+?)\\s*\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANDROID_VERSION_PATTERN = Pattern.compile("Android\\s+([0-9\\.]+)", Pattern.CASE_INSENSITIVE);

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
        if (clientOverride != null && !clientOverride.trim().isEmpty() && !clientOverride.equalsIgnoreCase("undefined")) {
            String cleanOverride = clientOverride.trim();
            return new DeviceInfo(cleanOverride, detectOs(ua), detectBrowser(ua));
        }

        if (ua == null || ua.isBlank()) {
            return new DeviceInfo("Standard Client Device", "Web Environment", "Browser");
        }

        String os = detectOs(ua);
        String deviceModel = "Desktop Computer";
        String browser = detectBrowser(ua);

        // Android Hardware Model Number Extraction (e.g., 221990opl, Pixel 8, SM-G998B)
        if (ua.contains("Android")) {
            Matcher modelMatcher = ANDROID_MODEL_PATTERN.matcher(ua);
            if (modelMatcher.find()) {
                deviceModel = modelMatcher.group(1).trim();
            } else {
                Matcher altMatcher = ANDROID_ALT_PATTERN.matcher(ua);
                if (altMatcher.find()) {
                    String candidate = altMatcher.group(1).trim();
                    if (!candidate.equalsIgnoreCase("wv") && !candidate.equalsIgnoreCase("Mobile") && candidate.length() > 2) {
                        deviceModel = candidate;
                    } else {
                        deviceModel = "Android Mobile Device";
                    }
                } else {
                    deviceModel = "Android Mobile Device";
                }
            }
        } else if (ua.contains("iPhone")) {
            deviceModel = "Apple iPhone";
        } else if (ua.contains("iPad")) {
            deviceModel = "Apple iPad";
        } else if (ua.contains("Windows NT 10.0") || ua.contains("Windows NT 11.0")) {
            deviceModel = "Windows PC (x64 / ARM)";
        } else if (ua.contains("Macintosh")) {
            deviceModel = "Apple Mac Workstation";
        } else if (ua.contains("Linux")) {
            deviceModel = "Linux Workstation";
        }

        return new DeviceInfo(deviceModel, os, browser);
    }

    private static String detectOs(String ua) {
        if (ua == null) return "Unknown OS";
        if (ua.contains("Android")) {
            Matcher verMatcher = ANDROID_VERSION_PATTERN.matcher(ua);
            return verMatcher.find() ? "Android " + verMatcher.group(1) : "Android OS";
        } else if (ua.contains("iPhone") || ua.contains("iPad")) {
            if (ua.contains("OS ")) {
                int start = ua.indexOf("OS ") + 3;
                int end = ua.indexOf(" ", start);
                if (end > start) {
                    return "iOS " + ua.substring(start, end).replace('_', '.');
                }
            }
            return "iOS";
        } else if (ua.contains("Windows NT 10.0")) {
            return "Windows 10 / 11";
        } else if (ua.contains("Macintosh")) {
            return "macOS";
        } else if (ua.contains("Linux")) {
            return "Linux";
        }
        return "Standard OS";
    }

    private static String detectBrowser(String ua) {
        if (ua == null) return "Web Browser";
        if (ua.contains("Edg/")) {
            return "Microsoft Edge";
        } else if (ua.contains("Chrome/") && ua.contains("Mobile")) {
            return "Chrome Mobile";
        } else if (ua.contains("Chrome/")) {
            return "Google Chrome";
        } else if (ua.contains("Safari/") && !ua.contains("Chrome/")) {
            return "Apple Safari";
        } else if (ua.contains("Firefox/")) {
            return "Mozilla Firefox";
        }
        return "Web Browser";
    }
}
