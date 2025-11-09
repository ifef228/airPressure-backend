package ru.mstu.yandex.gas.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.web.filter.CorsFilter

@Configuration
class CorsConfig {

    @Bean
    fun corsFilter(): CorsFilter {
        val source = UrlBasedCorsConfigurationSource()
        val config = CorsConfiguration()

        // Разрешаем запросы с React приложения
        config.allowCredentials = true
        config.addAllowedOrigin("http://localhost:5173") // Vite dev server
        config.addAllowedOrigin("http://localhost:3000") // Alternative port

        // Разрешаем все заголовки и методы
        config.addAllowedHeader("*")
        config.addAllowedMethod("*")

        // Разрешаем Authorization header для JWT
        config.addExposedHeader("Authorization")

        source.registerCorsConfiguration("/**", config)

        return CorsFilter(source)
    }
}
