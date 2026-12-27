package com.rentHub.shared.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Every home is in Nepal, so appointments are shown in Nepal time wherever the server runs. */
public final class NepalTime {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kathmandu");
    private static final DateTimeFormatter TEXT = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.ENGLISH);

    private NepalTime() {}

    public static ZonedDateTime at(Instant instant) {
        return instant.atZone(ZONE);
    }

    /** For example "Tue 5 Jan, 3:00 PM". */
    public static String format(Instant instant) {
        return TEXT.format(at(instant));
    }
}
