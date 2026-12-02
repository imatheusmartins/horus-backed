package br.com.horus.horus_backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Registra uma linha de auditoria por requisicao (quem/de onde, o que, quando, resultado) e
 * propaga um identificador de correlacao (X-Request-Id) para todos os logs da requisicao.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class RequestAuditFilter extends OncePerRequestFilter {

    static final String REQUEST_ID_HEADER = "X-Request-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString();
        String clientIp = resolveClientIp(request);
        long start = System.currentTimeMillis();

        MDC.put("requestId", requestId);
        MDC.put("clientIp", clientIp);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        try {
            chain.doFilter(request, response);
        } finally {
            if (!"/health".equals(request.getRequestURI())) {
                log.info(
                        "AUDIT event=HTTP_REQUEST method={} uri={} status={} durationMs={} userAgent=\"{}\"",
                        request.getMethod(),
                        request.getRequestURI(),
                        response.getStatus(),
                        System.currentTimeMillis() - start,
                        sanitize(request.getHeader("User-Agent")));
            }
            MDC.clear();
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        // Atras do proxy do provedor (ex.: Render), o IP real chega no X-Forwarded-For.
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return sanitize(forwardedFor.split(",")[0].trim());
        }
        return request.getRemoteAddr();
    }

    private String sanitize(String value) {
        if (value == null) {
            return "-";
        }
        // Evita injecao de linhas falsas no log (CRLF) e limita o tamanho.
        String clean = value.replaceAll("[\\r\\n\"]", "_");
        return clean.length() <= 200 ? clean : clean.substring(0, 200);
    }
}
