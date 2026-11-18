package com.rin.sagasia.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {

    private final Cors cors = new Cors();
    private final Api api = new Api();
    private final Security security = new Security();
    private final Upload upload = new Upload();
    private final Storage storage = new Storage();

    @Getter
    @Setter
    public static class Cors {
        private String allowedOrigin = "http://localhost:3000,http://127.0.0.1:3000,http://localhost:5173,http://127.0.0.1:5173";
    }

    @Getter
    @Setter
    public static class Api {
        private String basePath = "/api";
    }

    @Getter
    @Setter
    public static class Security {
        private final Token token = new Token();
        private final Seed seed = new Seed();
        private final Login login = new Login();
        /**
         * Request header that carries the real client IP when the app runs behind a proxy, such as
         * DigitalOcean App Platform's "do-connecting-ip". Empty: use the connection's address.
         * Only name a header the proxy sets itself, or clients can pick their own IP.
         */
        private String clientIpHeader;
    }

    /** Failed-login throttling: after this many failures in the window, further attempts get 429. */
    @Getter
    @Setter
    public static class Login {
        private int maxFailuresPerAccount = 5;
        private int maxFailuresPerIp = 50;
        private long windowMinutes = 15;
    }

    @Getter
    @Setter
    public static class Token {
        private String secret;
        private long expirationMinutes = 120;
        private long refreshExpirationDays = 7;
    }

    @Getter
    @Setter
    public static class Seed {
        private final Credential admin = new Credential();
    }

    @Getter
    @Setter
    public static class Credential {
        private String email;
        private String password;
    }

    @Getter
    @Setter
    public static class Upload {
        private String dir = "uploads";
    }

    @Getter
    @Setter
    public static class Storage {
        private String provider = "local";
    }
}

