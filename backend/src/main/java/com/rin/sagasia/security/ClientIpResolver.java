package com.rin.sagasia.security;

import com.rin.sagasia.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The client's IP, for sign-in throttling. Behind a proxy every connection comes from the proxy, so
 * counting failures by connection address would let a few wrong passwords from anyone lock out
 * everyone. With app.security.client-ip-header set, the IP comes from that header instead.
 */
@Component
@RequiredArgsConstructor
public class ClientIpResolver {

    private final AppProperties appProperties;

    public String resolve(HttpServletRequest request) {
        String header = appProperties.getSecurity().getClientIpHeader();
        if (header != null && !header.isBlank()) {
            String value = request.getHeader(header.trim());
            if (value != null && !value.isBlank()) {
                // A list (X-Forwarded-For style) starts with the original client.
                int comma = value.indexOf(',');
                String first = (comma >= 0 ? value.substring(0, comma) : value).trim();
                if (!first.isEmpty()) {
                    return first;
                }
            }
        }
        return request.getRemoteAddr();
    }
}
