package com.dmadmin.util;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SQL 脚本文件读取工具：优先按 UTF-8 解码，失败时回退到 GB18030。
 */
public final class SqlScriptReader {

    private static final Charset FALLBACK_CHARSET = Charset.forName("GB18030");

    private SqlScriptReader() {
    }

    /**
     * 读取 SQL 文件内容。
     *
     * @param file SQL 文件路径
     * @return 文件文本内容
     * @throws IOException 读取或解码失败
     */
    public static String readSqlFile(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            text = new String(bytes, FALLBACK_CHARSET);
        }
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            return text.substring(1);
        }
        return text;
    }
}
