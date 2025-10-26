package ru.mstu.yandex.gas.dto

import jakarta.validation.constraints.Size
import ru.mstu.yandex.gas.entity.OrderStatus
import java.time.LocalDateTime

/**
 * DTO для обновления заявки
 */
data class UpdateOrderDto(
    @field:Size(max = 500, message = "Описание не должно превышать 500 символов")
    val description: String? = null
)

/**
 * DTO для ответа с информацией о заявке
 */
data class OrderResponseDto(
    val id: Long,
    val userId: Long,
    val tempResult: Double? = null,
    val timestamp: String,
    val status: String,
    val description: String? = null,
    val createdAt: String? = null,
    val formedAt: String? = null,
    val completedAt: String? = null,
    val creatorLogin: String? = null,
    val moderatorLogin: String? = null,
    val gases: List<GasOrderResponseDto> = emptyList()
)

/**
 * DTO для ответа с информацией о газе в заявке
 */
data class GasOrderResponseDto(
    val id: Long,
    val gasId: Long,
    val gasName: String,
    val gasFormula: String,
    val gasImageUrl: String? = null,
    val concentration: Double,
    val temperature: Double
)

/**
 * DTO для фильтрации заявок
 */
data class OrderFilterDto(
    val status: String? = null,
    val formedDateFrom: String? = null,
    val formedDateTo: String? = null,
    val page: Int = 0,
    val size: Int = 20
)

/**
 * DTO для иконки корзины
 */
data class CartIconDto(
    val orderId: Long? = null,
    val itemsCount: Int = 0
)

/**
 * DTO для добавления услуги в заявку
 */
data class AddGasToOrderDto(
    val gasId: Long,
    val concentration: Double,
    val temperature: Double
)

/**
 * DTO для обновления связи газ-заявка
 */
data class UpdateGasOrderDto(
    val concentration: Double? = null,
    val temperature: Double? = null
)
