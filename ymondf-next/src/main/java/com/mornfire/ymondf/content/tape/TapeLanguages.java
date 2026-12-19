package com.mornfire.ymondf.content.tape;

import java.util.List;
import java.util.Locale;

/**
 * 审听带多语配音支持：把玩家客户端语言归一到我们提供配音的六种语言。
 * 缺省回退中文（zh_cn）。
 */
public final class TapeLanguages {

    public static final String DEFAULT = "zh_cn";
    public static final List<String> ALL = List.of("zh_cn", "en_us", "ja_jp", "ko_kr", "zh_tw",
            "zh_hk");

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT;
        }
        String code = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return ALL.contains(code) ? code : DEFAULT;
    }

    private TapeLanguages() {
    }
}
