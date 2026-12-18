package com.itmo.lab2.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Гарантирует, что одновременно обрабатывается только первый запрос импорта.
 * <p>
 * Для {@code POST /import} фильтр открывает отдельную транзакцию соединения с БД
 * и пытается захватить транзакционный advisory-lock
 * ({@code pg_try_advisory_xact_lock}). Lock удерживается до конца обработки всего
 * HTTP-запроса (включая разбор multipart-файла, работу сервиса и ответ клиенту),
 * поэтому любой одновременный запрос импорта не ждёт в очереди, а сразу получает
 * {@code 409 Conflict} ещё до сервиса — как и в остальных конфликтных тестах
 * (параллельные создание/обновление/удаление: первый запрос коммитится, остальные
 * получают конфликт). Последовательные запросы lock не пересекается и проходят штатно.
 * <p>
 * Lock находится на уровне БД, поэтому работает и между экземплярами приложения.
 * Сам импорт при этом выполняется в {@code SERIALIZABLE}-транзакции сервиса
 * (см. {@code ImportService}): фильтр сериализует именно одновременные запросы,
 * а изоляция защищает от дублирующихся существ при любых других гонках.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class ImportLockFilter extends OncePerRequestFilter {

    @Autowired
    private DataSource dataSource;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !"/import".equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            boolean locked;
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT pg_try_advisory_xact_lock(hashtext('lab2_import_http'))");
                 ResultSet result = statement.executeQuery()) {
                locked = result.next() && result.getBoolean(1);
            }
            if (!locked) {
                connection.rollback();
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.setContentType("text/html;charset=UTF-8");
                response.getWriter().write("<h1>409 Conflict</h1>"
                        + "<p>Импорт отклонён: другой импорт уже выполняется. "
                        + "Первый запрос обрабатывается, остальные получают конфликт параллельной операции.</p>");
                return;
            }
            try {
                filterChain.doFilter(request, response);
                connection.commit();
            } catch (ServletException | IOException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (ServletException | IOException | RuntimeException e) {
            throw e;
        } catch (java.sql.SQLException e) {
            throw new ServletException("Failed to acquire import lock", e);
        }
    }
}
