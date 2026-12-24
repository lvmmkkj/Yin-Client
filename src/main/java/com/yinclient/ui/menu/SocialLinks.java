package com.yinclient.ui.menu;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/** Redes do desenvolvedor, lidas de um arquivo do client. */
public final class SocialLinks {

    public static final class Link {
        public final String name;
        public final int color;
        public final URI address;

        /** O desenho da rede, já na cor dela. */
        public String icon() {
            return "textures/module/social_" + name.toLowerCase(Locale.ROOT).split(" ")[0] + ".png";
        }

        private Link(String name, int color, URI address) {
            this.name = name;
            this.color = color;
            this.address = address;
        }
    }

    private static final String[][] NETWORKS = {
            {"apoie", "Apoie via Pix", "2ED47A", "livepix.gg"},
            {"github", "GitHub", "E6E8F0", "github.com"},
            {"discord", "Discord", "5865F2", "discord.gg", "discord.com"},
            {"youtube", "YouTube", "FF4343", "youtube.com", "youtu.be"},
            {"instagram", "Instagram", "E1558C", "instagram.com"},
            {"tiktok", "TikTok", "45E0DC", "tiktok.com"},
            {"x", "X", "AEB4C2", "x.com", "twitter.com"},
            {"twitch", "Twitch", "9B6BFF", "twitch.tv"}};

    private final String author;
    private final List<Link> links;

    private SocialLinks(String author, List<Link> links) {
        this.author = author;
        this.links = links;
    }

    public String author() {
        return author;
    }

    public List<Link> links() {
        return links;
    }

    public static SocialLinks load() {
        Properties properties = new Properties();
        try (InputStream in = SocialLinks.class.getResourceAsStream("/yinclient-redes.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            // Sem o arquivo, a tela fica apenas sem os atalhos.
            properties.clear();
        }
        return read(properties);
    }

    public static SocialLinks read(Properties properties) {
        List<Link> links = new ArrayList<Link>();
        for (String[] network : NETWORKS) {
            URI address = address(properties.getProperty(network[0], "").trim(), network);
            if (address != null) {
                links.add(new Link(network[1], 0xFF000000 | Integer.parseInt(network[2], 16), address));
            }
        }
        return new SocialLinks(properties.getProperty("autor", "").trim(), Collections.unmodifiableList(links));
    }

    private static URI address(String text, String[] network) {
        if (text.isEmpty()) {
            return null;
        }
        try {
            URI address = new URI(text);
            if (!"https".equalsIgnoreCase(address.getScheme()) || address.getHost() == null
                    || address.getUserInfo() != null) {
                return null;
            }
            String host = address.getHost().toLowerCase(Locale.ROOT);
            for (int i = 3; i < network.length; i++) {
                if (host.equals(network[i]) || host.equals("www." + network[i])) {
                    return address;
                }
            }
            return null;
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
