package com.campus.football.util;

import java.util.UUID;

/**
 * 业务编号生成器。
 * 纯毫秒时间戳在连续提交（自动化回归、批量导入）时会撞数据库唯一键，
 * 统一在此追加 6 位随机码，保证同一毫秒内多次调用也不重复。
 */
public final class NoGen {
    private NoGen() {}

    public static String of(String prefix) {
        return prefix + System.currentTimeMillis()
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
    }
}
