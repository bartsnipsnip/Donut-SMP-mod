package com.donutprofit.util;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Locale;

public final class NumberFormatUtil {
    private static final NumberFormat INT_FMT = NumberFormat.getIntegerInstance(Locale.US);
    private static final DecimalFormat MONEY_FMT = new DecimalFormat("#,##0.00");
    private static final DecimalFormat COMPACT_FMT = new DecimalFormat("0.##");

    private NumberFormatUtil() {}

    public static String formatInt(int value) {
        return INT_FMT.format(value);
    }

    public static String formatMoney(double value) {
        if (value < 0) {
            return "-$" + MONEY_FMT.format(Math.abs(value));
        }
        return "$" + MONEY_FMT.format(value);
    }

    public static String formatSignedMoney(double value) {
        if (value > 0) {
            return "+$" + MONEY_FMT.format(value);
        }
        if (value < 0) {
            return "-$" + MONEY_FMT.format(Math.abs(value));
        }
        return "$0.00";
    }

    public static String formatMoneyCompact(double value) {
        double abs = Math.abs(value);
        String prefix = value < 0 ? "-$" : "$";
        if (abs >= 1_000_000_000) {
            return prefix + COMPACT_FMT.format(abs / 1_000_000_000.0) + "B";
        }
        if (abs >= 1_000_000) {
            return prefix + COMPACT_FMT.format(abs / 1_000_000.0) + "M";
        }
        if (abs >= 10_000) {
            return prefix + COMPACT_FMT.format(abs / 1_000.0) + "K";
        }
        return prefix + INT_FMT.format(Math.round(abs));
    }

    public static String formatSignedCompact(double value) {
        if (value > 0) {
            return "+" + formatMoneyCompact(value);
        }
        return formatMoneyCompact(value);
    }
}
