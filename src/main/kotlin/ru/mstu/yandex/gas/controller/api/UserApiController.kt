package ru.mstu.yandex.gas.controller.api

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import ru.mstu.yandex.gas.dto.*
import ru.mstu.yandex.gas.entity.User
import ru.mstu.yandex.gas.service.UserService

@RestController
@RequestMapping("/api/users")
class UserApiController(
    private val userService: UserService
) {

    /**
     * POST /api/users/register - Регистрация пользователя
     */
    @PostMapping("/register")
    fun registerUser(@Valid @RequestBody registerUserDto: RegisterUserDto): ResponseEntity<ApiResponse<UserResponseDto>> {
        try {
            // Проверяем, не существует ли уже пользователь с таким логином
            val existingUser = userService.findByLogin(registerUserDto.login)
            if (existingUser != null) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("Пользователь с логином '${registerUserDto.login}' уже существует"))
            }

            val user = User(
                login = registerUserDto.login,
                password = registerUserDto.password, // В реальном приложении нужно хешировать пароль
                email = registerUserDto.email,
                firstName = registerUserDto.firstName,
                lastName = registerUserDto.lastName
            )

            val savedUser = userService.saveUser(user)

            val userDto = UserResponseDto(
                id = savedUser.id ?: 0L,
                login = savedUser.login,
                email = savedUser.email,
                firstName = savedUser.firstName,
                lastName = savedUser.lastName,
                createdAt = null // TODO: добавить поле даты создания
            )

            return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(userDto, "Пользователь успешно зарегистрирован"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при регистрации пользователя: ${e.message}"))
        }
    }

    /**
     * POST /api/users/login - Аутентификация пользователя
     */
    @PostMapping("/login")
    fun loginUser(@Valid @RequestBody loginDto: LoginDto): ResponseEntity<ApiResponse<AuthResponseDto>> {
        try {
            val user = userService.findByLogin(loginDto.login)
            if (user == null || user.password != loginDto.password) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Неверный логин или пароль"))
            }

            val userDto = UserResponseDto(
                id = user.id ?: 0L,
                login = user.login,
                email = user.email,
                firstName = user.firstName,
                lastName = user.lastName,
                createdAt = null
            )

            // В реальном приложении здесь должен быть JWT токен
            val authResponse = AuthResponseDto(
                token = "mock_token_${user.id}", // Заглушка для токена
                user = userDto
            )

            return ResponseEntity.ok(ApiResponse.success(authResponse, "Успешная аутентификация"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при аутентификации: ${e.message}"))
        }
    }

    /**
     * POST /api/users/logout - Деавторизация пользователя
     */
    @PostMapping("/logout")
    fun logoutUser(@RequestHeader("Authorization") token: String?): ResponseEntity<ApiResponse<String>> {
        try {
            // В реальном приложении здесь должна быть логика инвалидации токена
            return ResponseEntity.ok(ApiResponse.success("Успешная деавторизация"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при деавторизации: ${e.message}"))
        }
    }

    /**
     * GET /api/users/profile - Получить данные пользователя после аутентификации
     */
    @GetMapping("/profile")
    fun getUserProfile(@RequestHeader("Authorization") token: String?): ResponseEntity<ApiResponse<UserResponseDto>> {
        try {
            // В реальном приложении здесь должна быть валидация токена и извлечение ID пользователя
            val userId = extractUserIdFromToken(token) ?: 1L // Заглушка для демонстрации

            val user = userService.findById(userId)
            if (user == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Пользователь не найден"))
            }

            val userDto = UserResponseDto(
                id = user.id ?: 0L,
                login = user.login,
                email = user.email,
                firstName = user.firstName,
                lastName = user.lastName,
                createdAt = null
            )

            return ResponseEntity.ok(ApiResponse.success(userDto))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при получении профиля пользователя: ${e.message}"))
        }
    }

    /**
     * PUT /api/users/profile - Обновить данные пользователя
     */
    @PutMapping("/profile")
    fun updateUserProfile(@RequestHeader("Authorization") token: String?,
                          @Valid @RequestBody updateUserDto: UpdateUserDto): ResponseEntity<ApiResponse<UserResponseDto>> {
        try {
            val userId = extractUserIdFromToken(token) ?: 1L // Заглушка для демонстрации

            val user = userService.findById(userId)
            if (user == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Пользователь не найден"))
            }

            val updatedUser = user.copy(
                email = updateUserDto.email ?: user.email,
                firstName = updateUserDto.firstName ?: user.firstName,
                lastName = updateUserDto.lastName ?: user.lastName
            )

            val savedUser = userService.saveUser(updatedUser)

            val userDto = UserResponseDto(
                id = savedUser.id ?: 0L,
                login = savedUser.login,
                email = savedUser.email,
                firstName = savedUser.firstName,
                lastName = savedUser.lastName,
                createdAt = null
            )

            return ResponseEntity.ok(ApiResponse.success(userDto, "Профиль пользователя успешно обновлен"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при обновлении профиля пользователя: ${e.message}"))
        }
    }

    /**
     * Заглушка для извлечения ID пользователя из токена
     * В реальном приложении здесь должна быть логика парсинга JWT токена
     */
    private fun extractUserIdFromToken(token: String?): Long? {
        return try {
            // Простая заглушка - извлекаем ID из mock токена
            token?.substringAfter("mock_token_")?.toLongOrNull()
        } catch (e: Exception) {
            null
        }
    }
}
