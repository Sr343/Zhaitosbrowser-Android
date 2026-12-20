package com.zhaitos.mobile;

import java.net.URI;
import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.util.regex.Pattern;

public final class Address {
    private static final Pattern SCHEME = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*:.*$");
    private static final Pattern HOST = Pattern.compile("^(?:localhost|(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z0-9-]+)(?::[0-9]{1,5})?(?:[/?#].*)?$", Pattern.CASE_INSENSITIVE);
    private Address() {}
    public static boolean isWeb(String value) {
        if (value == null || value.length() > 8192) return false;
        try {
            URI uri = URI.create(value);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null && uri.getRawUserInfo() == null
                && (uri.getPort() == -1 || (uri.getPort() >= 1 && uri.getPort() <= 65535));
        } catch (IllegalArgumentException ex) { return false; }
    }
    public static String resolve(String raw) {
        if (raw == null || raw.length() > 4096 || raw.codePoints().anyMatch(Character::isISOControl)) return null;
        String input = raw.trim();
        if (input.isEmpty()) return null;
        if (isWeb(input)) return input;
        if (HOST.matcher(input).matches()) {
            String url = "https://" + input;
            return isWeb(url) ? url : null;
        }
        if (SCHEME.matcher(input).matches()) return null;
        try { return "https://duckduckgo.com/?q=" + URLEncoder.encode(input, "UTF-8"); }
        catch (UnsupportedEncodingException ex) { throw new AssertionError(ex); }
    }
}
