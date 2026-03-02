package com.engati.dsms.migration.script.executor.hbase;

import java.util.ArrayList;
import java.util.List;

public final class HBaseCommandParser {

    private HBaseCommandParser() {
    }

    public static HBaseCommand parse(String line) {
        String normalized = trimTerminator(line.trim());
        int split = normalized.indexOf(' ');
        String verb = split < 0 ? normalized : normalized.substring(0, split);
        String rest = split < 0 ? "" : normalized.substring(split + 1).trim();

        List<String> args = parseArgs(rest);
        return new HBaseCommand(normalized, verb.toLowerCase(), List.copyOf(args));
    }

    private static String trimTerminator(String value) {
        return value.endsWith(";") ? value.substring(0, value.length() - 1).trim() : value;
    }

    private static List<String> parseArgs(String value) {
        if (value.isBlank()) {
            return List.of();
        }

        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingle = false;
        boolean inDouble = false;

        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);

            if (ch == '\'' && !inDouble) {
                inSingle = !inSingle;
                continue;
            }
            if (ch == '"' && !inSingle) {
                inDouble = !inDouble;
                continue;
            }

            if (ch == ',' && !inSingle && !inDouble) {
                appendArg(args, current);
                current.setLength(0);
                continue;
            }

            current.append(ch);
        }

        appendArg(args, current);
        return args;
    }

    private static void appendArg(List<String> args, StringBuilder current) {
        String arg = current.toString().trim();
        if (!arg.isBlank()) {
            args.add(arg);
        }
    }
}
