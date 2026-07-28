package com.dmadmin.dmp;

/**
 * DMP 命令日志脱敏工具：避免把 USERID 中的明文密码写入界面或日志文件。
 */
public final class DmpCommandLogMasker {

    private static final String PASSWORD_MASK = "******";

    private DmpCommandLogMasker() {
    }

    /**
     * 脱敏单个命令参数。
     * 支持两种形式：
     * <ul>
     *   <li>{@code user/password@host:port}</li>
     *   <li>{@code USERID=user/password@host:port}</li>
     * </ul>
     *
     * @param arg 原始命令参数
     * @return 脱敏后的命令参数；非 USERID 参数原样返回
     */
    public static String maskUserid(String arg) {
        if (arg == null || arg.isEmpty()) {
            return arg;
        }

        String prefix = "";
        String value = arg;
        int eq = arg.indexOf('=');
        if (eq >= 0) {
            prefix = arg.substring(0, eq + 1);
            value = arg.substring(eq + 1);
        }

        int slash = value.indexOf('/');
        int at = slash < 0 ? -1 : value.indexOf('@', slash + 1);
        if (slash < 0 || at < 0) {
            return arg;
        }

        return prefix + value.substring(0, slash + 1) + PASSWORD_MASK + value.substring(at);
    }

    /**
     * 脱敏整条命令中的 USERID 参数。
     *
     * @param command 原始命令数组
     * @return 新的命令数组，不修改入参
     */
    public static String[] maskCommand(String[] command) {
        if (command == null) {
            return null;
        }
        String[] masked = command.clone();
        for (int i = 0; i < masked.length; i++) {
            if (looksLikeUserid(masked[i])) {
                masked[i] = maskUserid(masked[i]);
            }
        }
        return masked;
    }

    private static boolean looksLikeUserid(String arg) {
        if (arg == null) {
            return false;
        }
        if (arg.startsWith("USERID=")) {
            return true;
        }
        return arg.indexOf('=') < 0 && arg.indexOf('/') >= 0 && arg.indexOf('@') >= 0;
    }
}
