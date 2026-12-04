package com.yinclient.ui.clickgui;

/** "há 5 min", "há 2 dias": quanto tempo passou, em poucas palavras. */
final class RelativeTime {

    private static final long MINUTE = 60000L;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;

    private RelativeTime() {
    }

    static String since(long then, long now) {
        long passed = Math.max(0, now - then);
        if (passed < MINUTE) {
            return "agora mesmo";
        }
        if (passed < HOUR) {
            return "há " + passed / MINUTE + " min";
        }
        if (passed < DAY) {
            return "há " + passed / HOUR + " h";
        }
        long days = passed / DAY;
        return days == 1 ? "há 1 dia" : "há " + days + " dias";
    }
}
