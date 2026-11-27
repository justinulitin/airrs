package com.airrs.service;

import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

/**
 * Redacts likely names and contact details before report text becomes public.
 */
@Service
public class PrivacyFilter {

    private static final String NAME =
            "[A-Z][\\p{L}'-]*(?:\\s+[A-Z][\\p{L}'-]*){0,2}";
    private static final Pattern NAMED_PERSON = Pattern.compile(
            "(?i:(\\b(?:named|called|identified\\s+as|name\\s*:)\\s+))(" + NAME + ")");
    private static final Pattern HONORIFIC_PERSON = Pattern.compile(
            "(?i:(\\b(?:Mr\\.?|Mrs\\.?|Ms\\.?|Miss\\.?|Dr\\.?)\\s+))(" + NAME + ")");
    private static final Pattern MOBILE_NUMBER = Pattern.compile(
            "(?<!\\d)(?:\\+63[\\s.-]?|0)9\\d{2}[\\s.-]?\\d{3}[\\s.-]?\\d{4}(?!\\d)");
    private static final Pattern LANDLINE_NUMBER = Pattern.compile(
            "(?<!\\d)(?:\\+63[\\s.-]?|0)(?:2|3[2-8]|4[2-9]|5[2-8]|6[2-8]|7[2-8]|8[2-8])"
                    + "[\\s().-]?\\d{3,4}[\\s.-]?\\d{4}(?!\\d)");
    private static final Pattern EMAIL_ADDRESS = Pattern.compile(
            "(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final String IPV4_OCTET = "(?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)";
    private static final Pattern IPV4_ADDRESS = Pattern.compile(
            "(?<![\\d.])" + IPV4_OCTET + "(?:\\." + IPV4_OCTET + "){3}(?![\\d.])");
    private static final Pattern IPV6_CANDIDATE = Pattern.compile(
            "(?i)(?<![0-9A-Za-z:])[0-9A-F:]{2,}(?:%[0-9A-Za-z_.-]+)?(?![0-9A-Za-z:])");

    public String sanitize(String text) {
        Objects.requireNonNull(text, "Text to sanitize must not be null.");
        String sanitized = EMAIL_ADDRESS.matcher(text).replaceAll("[hidden]");
        sanitized = IPV4_ADDRESS.matcher(sanitized).replaceAll("[hidden]");
        sanitized = maskIpv6Addresses(sanitized);
        sanitized = MOBILE_NUMBER.matcher(sanitized).replaceAll("[hidden]");
        sanitized = LANDLINE_NUMBER.matcher(sanitized).replaceAll("[hidden]");
        sanitized = NAMED_PERSON.matcher(sanitized).replaceAll("$1[hidden]");
        return HONORIFIC_PERSON.matcher(sanitized).replaceAll("$1[hidden]");
    }

    private static String maskIpv6Addresses(String text) {
        var matcher = IPV6_CANDIDATE.matcher(text);
        StringBuffer sanitized = new StringBuffer();
        while (matcher.find()) {
            String candidate = matcher.group();
            long colonCount = candidate.chars().filter(character -> character == ':').count();
            boolean ipv6Shape = candidate.contains("::") || colonCount >= 7;
            matcher.appendReplacement(
                    sanitized,
                    java.util.regex.Matcher.quoteReplacement(ipv6Shape ? "[hidden]" : candidate));
        }
        matcher.appendTail(sanitized);
        return sanitized.toString();
    }
}
