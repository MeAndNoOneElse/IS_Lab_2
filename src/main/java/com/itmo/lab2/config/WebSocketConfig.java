package com.itmo.lab2.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Конфигурация WebSocket (STOMP) для синхронизации интерфейса между клиентами в реальном времени.
 * <p>
 * Когда какое-либо существо, город или кольцо создаётся/редактируется/удаляется,
 * сервер рассылает уведомление в топик {@code /topic/creatures}. Все подключённые
 * клиенты получают его и обновляют свои страницы без перезагрузки.
 * <p>
 * Используется нативный WebSocket без SockJS: клиент подключается через
 * {@code new WebSocket()} + STOMP поверх него.
 */
@Configuration
@EnableWebSocketMessageBroker // включает поддержку STOMP-брокера сообщений
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /** Порт, на котором запущено приложение (из {@code server.port}), чтобы источник WebSocket
     *  всегда совпадал с фактическим адресом, по которому открыто приложение в браузере. */
    @Value("${server.port:8080}")
    private String serverPort;

    /**
     * Регистрирует STOMP-ендпоинт {@code /ws}, по которому клиенты устанавливают WebSocket-соединение.
     * SockJS-обёртка не используется — клиент соединяется напрямую через нативный WebSocket.
     * <p>
     * Разрешён только источник самого приложения ({@code http://localhost:<port>}).
     * Ранее был жёстко зафиксирован {@code http://localhost:8080}, что приводило к отказу в
     * соединении (403) при запуске на другом порту (например, 45629) — браузер получал
     * {@code "Whoops! Lost connection to ws://..."}.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins("http://localhost:" + serverPort);
    }
    /**
     * Настраивает сообщенийого брокера:
     * <ul>
     *   <li>{@code enableSimpleBroker("/topic")} — встроенный простой брокер.
     *       Сервер рассылает сообщения в топики вида {@code /topic/creatures}, клиенты на них подписываются;</li>
     *   <li>{@code setApplicationDestinationPrefixes("/app")} — префикс для сообщений,
     *       которые клиенты отправляют серверу (контроллеры с {@code @MessageMapping}).</li>
     * </ul>
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }
}
