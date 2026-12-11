package com.aniket.aniketfitness.util;

import java.net.URI;
import java.util.regex.Pattern;

public final class YouTubeUtil {

    private static final Pattern VIDEO_ID =
            Pattern.compile("^[A-Za-z0-9_-]{11}$");

    private YouTubeUtil() {}

    public static String extractVideoId(String url) {

        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException(
                    "YouTube URL is required."
            );
        }

        try {
            URI uri = URI.create(url.trim());

            String host = uri.getHost();

            if (host == null) {
                throw new IllegalArgumentException("Invalid URL.");
            }

            host = host.toLowerCase();

            String id = null;

            if (host.equals("youtu.be")) {

                id = uri.getPath().replace("/", "");

            } else if (
                    host.equals("youtube.com")
                    || host.equals("www.youtube.com")
                    || host.equals("m.youtube.com")
                    || host.equals("youtube-nocookie.com")
                    || host.equals("www.youtube-nocookie.com")
            ) {

                String path = uri.getPath();

                if ("/watch".equals(path)) {

                    String query = uri.getRawQuery();

                    if (query != null) {
                        for (String param : query.split("&")) {
                            String[] pair = param.split("=", 2);

                            if (pair.length == 2
                                    && pair[0].equals("v")) {
                                id = pair[1];
                                break;
                            }
                        }
                    }

                } else if (
                        path.startsWith("/shorts/")
                        || path.startsWith("/embed/")
                        || path.startsWith("/live/")
                ) {

                    String[] parts = path.split("/");

                    if (parts.length >= 3) {
                        id = parts[2];
                    }
                }
            }

            if (id == null || !VIDEO_ID.matcher(id).matches()) {
                throw new IllegalArgumentException(
                        "Please enter a valid YouTube video URL."
                );
            }

            return id;

        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "Invalid YouTube URL."
            );
        }
    }
}