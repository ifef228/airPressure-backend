package ru.mstu.yandex.gas.controller.api

import jakarta.validation.Valid
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import ru.mstu.yandex.gas.dto.*
import ru.mstu.yandex.gas.entity.OrderStatus
import ru.mstu.yandex.gas.service.CartService
import ru.mstu.yandex.gas.service.GasService
import java.time.LocalDateTime

@RestController
@RequestMapping("/api/gas-orders")
class OrderApiController(
    private val cartService: CartService,
    private val gasService: GasService
) {

    /**
     * GET /api/gas-orders/cart-icon - Получить иконку корзины
     */
    @GetMapping("/cart-icon")
    fun getCartIcon(): ResponseEntity<ApiResponse<CartIconDto>> {
        try {
            val cartCount = cartService.getCartItemsCount()
            val activeCart = cartService.getActiveCart()

            val cartIconDto = CartIconDto(
                orderId = activeCart.id,
                itemsCount = cartCount
            )

            return ResponseEntity.ok(ApiResponse.success(cartIconDto))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при получении иконки корзины: ${e.message}"))
        }
    }

    /**
     * GET /api/gas-orders - Получить список заявок с фильтрацией
     */
    @GetMapping
    fun getOrders(
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) formedDateFrom: LocalDateTime?,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) formedDateTo: LocalDateTime?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<ApiResponse<PagedResponse<OrderResponseDto>>> {
        try {
            val filter = OrderFilterDto(status, formedDateFrom?.toString(), formedDateTo?.toString(), page, size)
            val pageable: Pageable = PageRequest.of(page, size)

            val orders = cartService.getOrdersWithFilter(filter, pageable)
            val total = cartService.getOrdersCount(filter)

            val orderDtos = orders.map { order ->
                val gasOrders = cartService.getGasOrdersForCart(order.id ?: 0L)
                val gasOrderDtos = gasOrders.mapNotNull { gasOrder ->
                    gasService.getGasEntityById(gasOrder.gasId)?.let { gas ->
                        GasOrderResponseDto(
                            id = gasOrder.id ?: 0L,
                            gasId = gas.id ?: 0L,
                            gasName = gas.name,
                            gasFormula = gas.formula,
                            gasImageUrl = gas.imageUrl,
                            concentration = gasOrder.concentration,
                            temperature = gasOrder.temperature
                        )
                    }
                }

                OrderResponseDto(
                    id = order.id ?: 0L,
                    userId = order.userId ?: 0L,
                    tempResult = order.tempResult,
                    timestamp = order.timestamp.toString(),
                    status = order.status.name,
                    description = order.description,
                    createdAt = null, // TODO: добавить поля даты
                    formedAt = null,
                    completedAt = null,
                    creatorLogin = "user_${order.userId}", // TODO: получить из UserService
                    moderatorLogin = null,
                    gases = gasOrderDtos
                )
            }

            val pagedResponse = PagedResponse(
                items = orderDtos,
                total = total,
                page = page,
                size = size
            )

            return ResponseEntity.ok(ApiResponse.success(pagedResponse))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при получении списка заявок: ${e.message}"))
        }
    }

    /**
     * GET /api/gas-orders/{id} - Получить одну заявку
     */
    @GetMapping("/{id}")
    fun getOrder(@PathVariable id: Long): ResponseEntity<ApiResponse<OrderResponseDto>> {
        try {
            val order = cartService.getOrderById(id)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $id не найдена"))
            }

            val gasOrders = cartService.getGasOrdersForCart(id)
            val gasOrderDtos = gasOrders.mapNotNull { gasOrder ->
                gasService.getGasEntityById(gasOrder.gasId)?.let { gas ->
                    GasOrderResponseDto(
                        id = gasOrder.id ?: 0L,
                        gasId = gas.id ?: 0L,
                        gasName = gas.name,
                        gasFormula = gas.formula,
                        gasImageUrl = gas.imageUrl,
                        concentration = gasOrder.concentration,
                        temperature = gasOrder.temperature
                    )
                }
            }

            val orderDto = OrderResponseDto(
                id = order.id ?: 0L,
                userId = order.userId ?: 0L,
                tempResult = order.tempResult,
                timestamp = order.timestamp.toString(),
                status = order.status.name,
                description = order.description,
                createdAt = null,
                formedAt = null,
                completedAt = null,
                creatorLogin = "user_${order.userId}",
                moderatorLogin = null,
                gases = gasOrderDtos
            )

            return ResponseEntity.ok(ApiResponse.success(orderDto))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при получении заявки: ${e.message}"))
        }
    }

    /**
     * PUT /api/gas-orders/{id} - Изменить заявку
     */
    @PutMapping("/{id}")
    fun updateOrder(@PathVariable id: Long,
                    @Valid @RequestBody updateOrderDto: UpdateOrderDto): ResponseEntity<ApiResponse<OrderResponseDto>> {
        try {
            val order = cartService.getOrderById(id)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $id не найдена"))
            }

            if (order.status != OrderStatus.DRAFT) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Можно изменять только черновики заявок"))
            }

            val updatedOrder = cartService.updateOrder(id, updateOrderDto)
            if (updatedOrder == null) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Ошибка при обновлении заявки"))
            }

            // Возвращаем обновленную заявку
            return getOrder(id)
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при обновлении заявки: ${e.message}"))
        }
    }

    /**
     * PUT /api/gas-orders/{id}/form - Сформировать заявку
     */
    @PutMapping("/{id}/form")
    fun formOrder(@PathVariable id: Long): ResponseEntity<ApiResponse<OrderResponseDto>> {
        try {
            val order = cartService.getOrderById(id)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $id не найдена"))
            }

            if (order.status != OrderStatus.DRAFT) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Можно формировать только черновики заявок"))
            }

            val gasOrders = cartService.getGasOrdersForCart(id)
            if (gasOrders.isEmpty()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Нельзя сформировать пустую заявку"))
            }

            val formedOrder = cartService.formOrder(id)
            if (formedOrder == null) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Ошибка при формировании заявки"))
            }

            return getOrder(id)
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при формировании заявки: ${e.message}"))
        }
    }

    /**
     * PUT /api/gas-orders/{id}/complete - Завершить заявку
     */
    @PutMapping("/{id}/complete")
    fun completeOrder(@PathVariable id: Long): ResponseEntity<ApiResponse<OrderResponseDto>> {
        try {
            val order = cartService.getOrderById(id)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $id не найдена"))
            }

            if (order.status != OrderStatus.COMPLETED) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Можно завершать только сформированные заявки"))
            }

            val completedOrder = cartService.completeOrder(id)
            if (completedOrder == null) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Ошибка при завершении заявки"))
            }

            return getOrder(id)
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при завершении заявки: ${e.message}"))
        }
    }

    /**
     * DELETE /api/gas-orders/{id} - Удалить заявку
     */
    @DeleteMapping("/{id}")
    fun deleteOrder(@PathVariable id: Long): ResponseEntity<ApiResponse<String>> {
        try {
            val order = cartService.getOrderById(id)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $id не найдена"))
            }

            if (order.status == OrderStatus.COMPLETED) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Нельзя удалять сформированные заявки"))
            }

            val success = cartService.deleteOrder(id)
            if (!success) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Ошибка при удалении заявки"))
            }

            return ResponseEntity.ok(ApiResponse.success("Заявка успешно удалена"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при удалении заявки: ${e.message}"))
        }
    }

    /**
     * POST /api/gas-orders/{id}/gases - Добавить услугу в заявку
     */
    @PostMapping("/{id}/gases")
    fun addGasToOrder(@PathVariable id: Long,
                      @Valid @RequestBody addGasDto: AddGasToOrderDto): ResponseEntity<ApiResponse<String>> {
        try {
            val order = cartService.getOrderById(id)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $id не найдена"))
            }

            if (order.status != OrderStatus.DRAFT) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Можно добавлять услуги только в черновики заявок"))
            }

            val gas = gasService.getGasById(addGasDto.gasId)
            if (gas == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Услуга с ID ${addGasDto.gasId} не найдена"))
            }

            val success = cartService.addGasToOrder(id, addGasDto.gasId, addGasDto.concentration, addGasDto.temperature)
            if (!success) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Ошибка при добавлении услуги в заявку"))
            }

            return ResponseEntity.ok(ApiResponse.success("Услуга успешно добавлена в заявку"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при добавлении услуги в заявку: ${e.message}"))
        }
    }

    /**
     * PUT /api/gas-orders/{orderId}/gases/{gasId} - Изменить услугу в заявке
     */
    @PutMapping("/{orderId}/gases/{gasId}")
    fun updateGasInOrder(@PathVariable orderId: Long,
                         @PathVariable gasId: Long,
                         @Valid @RequestBody updateGasOrderDto: UpdateGasOrderDto): ResponseEntity<ApiResponse<String>> {
        try {
            val order = cartService.getOrderById(orderId)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $orderId не найдена"))
            }

            if (order.status != OrderStatus.DRAFT) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Можно изменять услуги только в черновиках заявок"))
            }

            val success = cartService.updateGasInOrder(orderId, gasId, updateGasOrderDto.concentration, updateGasOrderDto.temperature)
            if (!success) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Ошибка при обновлении услуги в заявке"))
            }

            return ResponseEntity.ok(ApiResponse.success("Услуга в заявке успешно обновлена"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при обновлении услуги в заявке: ${e.message}"))
        }
    }

    /**
     * DELETE /api/gas-orders/{orderId}/gases/{gasId} - Удалить услугу из заявки
     */
    @DeleteMapping("/{orderId}/gases/{gasId}")
    fun removeGasFromOrder(@PathVariable orderId: Long,
                           @PathVariable gasId: Long): ResponseEntity<ApiResponse<String>> {
        try {
            val order = cartService.getOrderById(orderId)
            if (order == null || order.status == OrderStatus.DELETED) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Заявка с ID $orderId не найдена"))
            }

            if (order.status != OrderStatus.DRAFT) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Можно удалять услуги только из черновиков заявок"))
            }

            val success = cartService.removeGasFromOrder(orderId, gasId)
            if (!success) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Ошибка при удалении услуги из заявки"))
            }

            return ResponseEntity.ok(ApiResponse.success("Услуга успешно удалена из заявки"))
        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Ошибка при удалении услуги из заявки: ${e.message}"))
        }
    }
}
