package com.yinclient.spotify;

/**
 * O Spotify do Windows põe "Artista - Música" no título da janela enquanto toca e o nome do
 * próprio programa quando está parado.
 */
public final class SpotifyTitle {

    public static final class Track {
        public final String artist;
        public final String name;

        public Track(String artist, String name) {
            this.artist = artist;
            this.name = name;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Track && ((Track) other).artist.equals(artist)
                    && ((Track) other).name.equals(name);
        }

        @Override
        public int hashCode() {
            return 31 * artist.hashCode() + name.hashCode();
        }
    }

    private SpotifyTitle() {
    }

    /** @return a música tocando, ou {@code null} quando o título não é de uma. */
    public static Track parse(String title) {
        if (title == null || isIdle(title)) {
            return null;
        }
        int split = title.indexOf(" - ");
        if (split <= 0 || split + 3 >= title.length()) {
            return null;
        }
        return new Track(title.substring(0, split).trim(), title.substring(split + 3).trim());
    }

    /** Títulos da janela principal parada. */
    public static boolean isIdle(String title) {
        return title.equals("Spotify") || title.equals("Spotify Free") || title.equals("Spotify Premium");
    }
}
