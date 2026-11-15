package com.rin.sagasia;

import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.service.StorageService;
import com.rin.sagasia.service.impl.S3StorageServiceImpl;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Starts the app with app.storage.provider=s3 against a small in-process S3 stand-in, so the
 * real AWS SDK client is exercised over HTTP the way it talks to DigitalOcean Spaces.
 */
@SpringBootTest
@ActiveProfiles("test")
class S3StorageIntegrationTests {

    private static final String BUCKET = "crm-files";
    private static final FakeS3 S3 = FakeS3.start();

    @DynamicPropertySource
    static void s3(DynamicPropertyRegistry registry) {
        registry.add("app.storage.provider", () -> "s3");
        registry.add("s3.storage.endpoint", S3::endpoint);
        registry.add("s3.storage.bucket", () -> BUCKET);
        registry.add("s3.storage.access-key", () -> "example-access-key");
        registry.add("s3.storage.secret-key", () -> "example-secret-key");
        registry.add("s3.storage.path-style-access", () -> "true");
        registry.add("s3.storage.key-prefix", () -> "uploads");
    }

    @AfterAll
    static void stopServer() {
        S3.stop();
    }

    @Autowired
    private StorageService storageService;

    @BeforeEach
    void clearRequests() {
        S3.requests.clear();
    }

    @Test
    void s3ProviderIsActive() {
        assertThat(storageService).isInstanceOf(S3StorageServiceImpl.class);
        assertThat(storageService.getProviderType()).isEqualTo("s3");
        assertThat(storageService.getDirectUrl("anything")).isNull();
    }

    @Test
    void storesLoadsAndDeletesAFile() throws IOException {
        byte[] content = "Quarterly proposal for Example Co.".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile upload = new MockMultipartFile("file", "proposal.pdf", "application/pdf", content);

        String key = storageService.storeFile(upload, "7d0c2f1e.pdf");

        assertThat(key).isEqualTo("uploads/7d0c2f1e.pdf");
        FakeS3.StoredObject stored = S3.objects.get(BUCKET + "/" + key);
        assertThat(stored).isNotNull();
        assertThat(stored.body()).isEqualTo(content);
        assertThat(stored.contentType()).isEqualTo("application/pdf");

        Resource resource = storageService.loadAsResource(key);
        assertThat(resource.contentLength()).isEqualTo(content.length);
        try (InputStream in = resource.getInputStream()) {
            assertThat(in.readAllBytes()).isEqualTo(content);
        }

        storageService.deleteFile(key);
        assertThat(S3.objects).doesNotContainKey(BUCKET + "/" + key);
    }

    @Test
    void doesNotSendOptionalChecksumHeaders() {
        storageService.storeFile(new MockMultipartFile("file", "a.txt", "text/plain", new byte[]{1, 2, 3}), "a.txt");

        FakeS3.Request put = S3.requests.stream().filter(r -> r.method().equals("PUT")).findFirst().orElseThrow();
        assertThat(put.headers().keySet()).noneMatch(h -> h.startsWith("x-amz-checksum-") || h.equals("x-amz-trailer"));
    }

    @Test
    void missingFileIsNotFound() {
        assertThatThrownBy(() -> storageService.loadAsResource("uploads/missing.pdf"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deletingAMissingFileDoesNotThrow() {
        storageService.deleteFile("uploads/already-gone.pdf");
    }

    /** Just enough of the S3 REST API (path-style) for StorageService: HEAD bucket, PUT, GET, DELETE object. */
    static final class FakeS3 {
        record StoredObject(byte[] body, String contentType) {}

        record Request(String method, String path, Map<String, String> headers) {}

        final Map<String, StoredObject> objects = new ConcurrentHashMap<>();
        final List<Request> requests = new CopyOnWriteArrayList<>();
        private final HttpServer server;

        private FakeS3(HttpServer server) {
            this.server = server;
        }

        static FakeS3 start() {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                FakeS3 fake = new FakeS3(server);
                server.createContext("/", fake::handle);
                server.start();
                return fake;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        String endpoint() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        void stop() {
            server.stop(0);
        }

        private void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath().substring(1);
            Map<String, String> headers = new ConcurrentHashMap<>();
            exchange.getRequestHeaders().forEach((k, v) -> headers.put(k.toLowerCase(), String.join(",", v)));
            requests.add(new Request(method, path, headers));
            byte[] raw = exchange.getRequestBody().readAllBytes();

            boolean isBucket = path.equals(BUCKET);
            if (method.equals("HEAD") && isBucket) {
                exchange.sendResponseHeaders(200, -1);
            } else if (method.equals("PUT") && !isBucket) {
                byte[] body = isAwsChunked(headers) ? decodeAwsChunked(raw) : raw;
                objects.put(path, new StoredObject(body, headers.get("content-type")));
                exchange.getResponseHeaders().add("ETag", etag(body));
                exchange.sendResponseHeaders(200, -1);
            } else if (method.equals("GET") && objects.containsKey(path)) {
                StoredObject object = objects.get(path);
                exchange.getResponseHeaders().add("Content-Type", object.contentType());
                exchange.getResponseHeaders().add("ETag", etag(object.body()));
                exchange.sendResponseHeaders(200, object.body().length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(object.body());
                }
            } else if (method.equals("GET")) {
                byte[] error = ("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Error><Code>NoSuchKey</Code>"
                        + "<Message>The specified key does not exist.</Message></Error>").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/xml");
                exchange.sendResponseHeaders(404, error.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(error);
                }
            } else if (method.equals("DELETE")) {
                objects.remove(path);
                exchange.sendResponseHeaders(204, -1);
            } else {
                exchange.sendResponseHeaders(400, -1);
            }
            exchange.close();
        }

        private static boolean isAwsChunked(Map<String, String> headers) {
            return headers.getOrDefault("content-encoding", "").contains("aws-chunked")
                    || headers.getOrDefault("x-amz-content-sha256", "").startsWith("STREAMING-");
        }

        /** Over plain HTTP the SDK signs each chunk: "<hex size>;chunk-signature=...\r\n<data>\r\n", ending with size 0. */
        private static byte[] decodeAwsChunked(byte[] raw) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            int pos = 0;
            while (pos < raw.length) {
                int lineEnd = indexOfCrlf(raw, pos);
                String header = new String(raw, pos, lineEnd - pos, StandardCharsets.US_ASCII);
                int size = Integer.parseInt(header.split(";", 2)[0].trim(), 16);
                pos = lineEnd + 2;
                if (size == 0) {
                    break;
                }
                out.write(raw, pos, size);
                pos += size + 2;
            }
            return out.toByteArray();
        }

        private static int indexOfCrlf(byte[] data, int from) {
            for (int i = from; i < data.length - 1; i++) {
                if (data[i] == '\r' && data[i + 1] == '\n') {
                    return i;
                }
            }
            throw new IllegalArgumentException("Malformed aws-chunked body");
        }

        private static String etag(byte[] body) {
            try {
                return "\"" + HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(body)) + "\"";
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
