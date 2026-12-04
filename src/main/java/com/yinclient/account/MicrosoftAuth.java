package com.yinclient.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * Login por código de dispositivo: Microsoft, Xbox Live, XSTS e serviços do Minecraft.
 * A senha é digitada apenas no site da Microsoft. As mensagens de erro nunca incluem
 * o conteúdo das respostas, que pode conter tokens.
 */
final class MicrosoftAuth {

    /** Identificador público do aplicativo registrado para o Yin Client; não é um segredo. */
    private static final String CLIENT_ID = "eeb3097a-6c5e-4437-9e3f-bb8499c51ac8";
    private static final String OAUTH = "https://login.microsoftonline.com/consumers/oauth2/v2.0/";
    private static final String XBL = "https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS = "https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MINECRAFT = "https://api.minecraftservices.com/";
    private static final String FORM = "application/x-www-form-urlencoded";
    private static final String JSON = "application/json";

    static final class DeviceCode {
        final String deviceCode;
        final String userCode;
        final String verificationUrl;
        final int expiresSeconds;
        final int intervalSeconds;

        private DeviceCode(JsonObject json) throws IOException {
            deviceCode = text(json, "device_code");
            userCode = text(json, "user_code");
            verificationUrl = text(json, "verification_uri");
            expiresSeconds = number(json, "expires_in", 900);
            intervalSeconds = Math.max(1, number(json, "interval", 5));
        }
    }

    /** Resultado de uma consulta: o token, ou nada enquanto o jogador não confirma. */
    static final class Poll {
        final String token;
        final boolean slowDown;

        private Poll(String token, boolean slowDown) {
            this.token = token;
            this.slowDown = slowDown;
        }
    }

    private final Http http;

    MicrosoftAuth(Http http) {
        this.http = http;
    }

    DeviceCode requestCode() throws IOException {
        Http.Response response = http.send(OAUTH + "devicecode", FORM,
                "client_id=" + CLIENT_ID + "&scope=" + encode("XboxLive.signin"), null);
        if (response.status != 200) {
            throw new IOException("A Microsoft recusou o pedido de código (" + response.status
                    + "). Confira se o aplicativo permite fluxos de cliente público.");
        }
        return new DeviceCode(parse(response));
    }

    Poll poll(DeviceCode code) throws IOException {
        Http.Response response = http.send(OAUTH + "token", FORM,
                "grant_type=" + encode("urn:ietf:params:oauth:grant-type:device_code")
                        + "&client_id=" + CLIENT_ID + "&device_code=" + encode(code.deviceCode), null);
        JsonObject json = parse(response);
        if (response.status == 200) {
            return new Poll(text(json, "access_token"), false);
        }
        String error = json.has("error") ? json.get("error").getAsString() : "";
        if ("authorization_pending".equals(error)) {
            return new Poll(null, false);
        }
        if ("slow_down".equals(error)) {
            return new Poll(null, true);
        }
        if ("authorization_declined".equals(error)) {
            throw new IOException("Login recusado no site da Microsoft.");
        }
        if ("expired_token".equals(error)) {
            throw new IOException("O código expirou. Comece de novo.");
        }
        throw new IOException("Falha no login da Microsoft (" + response.status + " " + error + ").");
    }

    /** Troca o token da Microsoft por uma conta do Minecraft. */
    MinecraftAccount signIn(String microsoftToken) throws IOException {
        JsonObject properties = new JsonObject();
        properties.addProperty("AuthMethod", "RPS");
        properties.addProperty("SiteName", "user.auth.xboxlive.com");
        properties.addProperty("RpsTicket", "d=" + microsoftToken);
        Http.Response response = http.send(XBL, JSON,
                xboxRequest(properties, "http://auth.xboxlive.com"), null);
        require(response, "Xbox Live");
        JsonObject xbox = parse(response);
        String userHash = userHash(xbox);

        properties = new JsonObject();
        properties.addProperty("SandboxId", "RETAIL");
        JsonArray tokens = new JsonArray();
        tokens.add(new JsonPrimitive(text(xbox, "Token")));
        properties.add("UserTokens", tokens);
        response = http.send(XSTS, JSON, xboxRequest(properties, "rp://api.minecraftservices.com/"), null);
        if (response.status == 401) {
            throw new IOException(xstsMessage(response));
        }
        require(response, "XSTS");

        JsonObject login = new JsonObject();
        login.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + text(parse(response), "Token"));
        response = http.send(MINECRAFT + "authentication/login_with_xbox", JSON, login.toString(), null);
        if (response.status == 403) {
            throw new IOException("O aplicativo ainda não foi liberado para o Minecraft (aka.ms/mce-reviewappid).");
        }
        require(response, "Minecraft");
        String token = text(parse(response), "access_token");

        response = http.send(MINECRAFT + "minecraft/profile", null, null, token);
        if (response.status == 404) {
            throw new IOException("Esta conta não tem o Minecraft Java.");
        }
        require(response, "perfil do Minecraft");
        JsonObject profile = parse(response);
        return new MinecraftAccount(text(profile, "name"), text(profile, "id"), token);
    }

    private static String xboxRequest(JsonObject properties, String relyingParty) {
        JsonObject request = new JsonObject();
        request.add("Properties", properties);
        request.addProperty("RelyingParty", relyingParty);
        request.addProperty("TokenType", "JWT");
        return request.toString();
    }

    private static String userHash(JsonObject xbox) throws IOException {
        try {
            return xbox.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0)
                    .getAsJsonObject().get("uhs").getAsString();
        } catch (RuntimeException e) {
            throw new IOException("Resposta inesperada do Xbox Live.");
        }
    }

    private static String xstsMessage(Http.Response response) throws IOException {
        JsonObject json = parse(response);
        long error = json.has("XErr") ? json.get("XErr").getAsLong() : 0;
        if (error == 2148916233L) {
            return "Esta conta Microsoft ainda não tem um perfil Xbox.";
        }
        if (error == 2148916238L) {
            return "Contas de menores precisam estar em um grupo familiar.";
        }
        return "O Xbox Live recusou a conta (" + error + ").";
    }

    private static void require(Http.Response response, String step) throws IOException {
        if (response.status != 200) {
            throw new IOException("Falha em " + step + " (" + response.status + ").");
        }
    }

    private static JsonObject parse(Http.Response response) throws IOException {
        try {
            JsonElement json = new JsonParser().parse(response.body);
            if (json.isJsonObject()) {
                return json.getAsJsonObject();
            }
        } catch (JsonParseException ignored) {
            // A causa traria trechos da resposta; a mensagem abaixo basta.
        }
        throw new IOException("Resposta inesperada do servidor (" + response.status + ").");
    }

    private static String text(JsonObject json, String key) throws IOException {
        JsonElement value = json.get(key);
        if (value == null || !value.isJsonPrimitive()) {
            throw new IOException("Resposta sem o campo " + key + ".");
        }
        return value.getAsString();
    }

    private static int number(JsonObject json, String key, int fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsInt() : fallback;
    }

    private static String encode(String value) throws UnsupportedEncodingException {
        return URLEncoder.encode(value, "UTF-8");
    }
}
