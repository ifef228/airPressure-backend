package ru.mstu.yandex.gas.service

import io.jsonwebtoken.Claims
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Service
import ru.mstu.yandex.gas.util.JwtUtils
import java.util.concurrent.TimeUnit

/**
 * Сервис для управления blacklist JWT токенов в Redis
 */
@Service
class TokenBlacklistService(
    private val redisTemplate: RedisTemplate<String, String>,
    private val jwtUtils: JwtUtils
) {

    private val logger = LoggerFactory.getLogger(TokenBlacklistService::class.java)

    companion object {
        private const val BLACKLIST_PREFIX = "jwt:blacklist:"
    }

    /**
     * Добавляет токен в blacklist
     * @param token JWT токен для добавления в blacklist
     */
    fun addTokenToBlacklist(token: String) {
        try {
            val key = getBlacklistKey(token)

            // Получаем время жизни токена из его claims
            val claims = jwtUtils.getClaimsFromToken(token)
            if (claims != null) {
                val expirationTime = calculateTTL(claims)

                // Сохраняем токен в Redis с TTL
                redisTemplate.opsForValue().set(key, "blacklisted", expirationTime, TimeUnit.MILLISECONDS)

                logger.info("Токен успешно добавлен в blacklist. TTL: $expirationTime ms")
            } else {
                // Если не удалось извлечь claims, сохраняем на 24 часа
                redisTemplate.opsForValue().set(key, "blacklisted", 24, TimeUnit.HOURS)
                logger.warn("Не удалось извлечь claims из токена. Токен добавлен в blacklist с TTL 24 часа")
            }
        } catch (e: Exception) {
            logger.error("Ошибка при добавлении токена в blacklist: ${e.message}", e)
            throw RuntimeException("Не удалось добавить токен в blacklist", e)
        }
    }

    /**
     * Проверяет, находится ли токен в blacklist
     * @param token JWT токен для проверки
     * @return true, если токен в blacklist
     */
    fun isTokenBlacklisted(token: String): Boolean {
        return try {
            val key = getBlacklistKey(token)
            val result = redisTemplate.hasKey(key) ?: false

            if (result) {
                logger.debug("Токен найден в blacklist")
            }

            result
        } catch (e: Exception) {
            logger.error("Ошибка при проверке токена в blacklist: ${e.message}", e)
            // В случае ошибки считаем, что токен не в blacklist
            false
        }
    }

    /**
     * Удаляет токен из blacklist (на случай ошибочного добавления)
     * @param token JWT токен для удаления
     */
    fun removeTokenFromBlacklist(token: String) {
        try {
            val key = getBlacklistKey(token)
            redisTemplate.delete(key)
            logger.info("Токен удален из blacklist")
        } catch (e: Exception) {
            logger.error("Ошибка при удалении токена из blacklist: ${e.message}", e)
        }
    }

    /**
     * Возвращает количество токенов в blacklist
     */
    fun getBlacklistSize(): Long {
        return try {
            val keys = redisTemplate.keys("$BLACKLIST_PREFIX*")
            keys?.size?.toLong() ?: 0L
        } catch (e: Exception) {
            logger.error("Ошибка при получении размера blacklist: ${e.message}", e)
            0L
        }
    }

    /**
     * Очищает весь blacklist (использовать осторожно!)
     */
    fun clearBlacklist() {
        try {
            val keys = redisTemplate.keys("$BLACKLIST_PREFIX*")
            if (keys != null && keys.isNotEmpty()) {
                redisTemplate.delete(keys)
                logger.info("Blacklist очищен. Удалено токенов: ${keys.size}")
            }
        } catch (e: Exception) {
            logger.error("Ошибка при очистке blacklist: ${e.message}", e)
        }
    }

    /**
     * Генерирует ключ для Redis на основе токена
     */
    private fun getBlacklistKey(token: String): String {
        // Используем хеш токена для ключа, чтобы не хранить полный токен
        val tokenHash = token.hashCode().toString()
        return "$BLACKLIST_PREFIX$tokenHash"
    }

    /**
     * Вычисляет TTL для токена в миллисекундах
     */
    private fun calculateTTL(claims: Claims): Long {
        val expiration = claims.expiration
        val now = System.currentTimeMillis()
        val expirationTime = expiration.time

        // TTL = время истечения - текущее время
        val ttl = expirationTime - now

        // Возвращаем TTL, но не меньше 1 минуты (на случай если токен уже почти истек)
        return maxOf(ttl, TimeUnit.MINUTES.toMillis(1))
    }
}
