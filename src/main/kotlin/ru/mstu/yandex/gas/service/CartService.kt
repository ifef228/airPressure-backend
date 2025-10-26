package ru.mstu.yandex.gas.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.mstu.yandex.gas.entity.GasOrder
import ru.mstu.yandex.gas.entity.OrderStatus
import ru.mstu.yandex.gas.repository.GasOrderRepository
import ru.mstu.yandex.gas.repository.CalcOrderRepository
import java.time.LocalDateTime

@Service
class CartService(
    private val gasOrderRepository: GasOrderRepository,
    private val calcOrderRepository: CalcOrderRepository
) {

    companion object {
        private const val DEFAULT_USER_ID = 4L
    }

    @Transactional
    fun addToCart(gasId: Long) {
        // Получаем активную корзину (всегда с ID из базы)
        val activeCart = getActiveCart()

        // Проверяем, не добавлен ли уже этот газ в активную корзину
        val existingGasOrder = gasOrderRepository.findByGasIdAndCalcOrderId(gasId, activeCart.id!!)
        if (existingGasOrder == null) {
            val gasOrder = GasOrder(
                gasId = gasId,
                calcOrderId = activeCart.id,
                concentration = getDefaultConcentration(gasId).toDouble(),
                temperature = 15.0
            )
            gasOrderRepository.save(gasOrder)
        }
    }

    @Transactional
    fun removeFromCart(gasId: Long) {
        println("CartService: removeFromCart($gasId) - starting for user ID: $DEFAULT_USER_ID")
        val activeCart = getActiveCart()
        println("CartService: removeFromCart($gasId) - active cart ID: ${activeCart.id}, user ID: ${activeCart.userId}")

        // Проверяем все записи в корзине
        val allGasOrders = gasOrderRepository.findByCalcOrderId(activeCart.id!!)
        println("CartService: removeFromCart($gasId) - all gas orders in cart count: ${allGasOrders.size}")

        // Проверяем все записи с этим gasId
        val allGasOrdersWithThisId = gasOrderRepository.findByGasId(gasId)
        println("CartService: removeFromCart($gasId) - all gas orders with gasId $gasId count: ${allGasOrdersWithThisId.size}")

        // Проверяем, существует ли запись перед удалением
        val recordCount = gasOrderRepository.countByGasIdAndCalcOrderId(gasId, activeCart.id!!)
        println("CartService: removeFromCart($gasId) - record count before delete: $recordCount")

        // Используем новый метод удаления напрямую
        println("CartService: removeFromCart($gasId) - attempting direct delete with gasId=$gasId, calcOrderId=${activeCart.id}")
        val deletedCount = gasOrderRepository.deleteByGasIdAndCalcOrderId(gasId, activeCart.id!!)
        println("CartService: removeFromCart($gasId) - deleteByGasIdAndCalcOrderId returned: $deletedCount")

        if (deletedCount > 0) {
            println("CartService: removeFromCart($gasId) - successfully deleted $deletedCount record(s)")

            // Проверяем, что запись действительно удалена
            val remainingGasOrders = gasOrderRepository.findByCalcOrderId(activeCart.id!!)
            println("CartService: removeFromCart($gasId) - remaining gas orders in cart count: ${remainingGasOrders.size}")
        } else {
            println("CartService: removeFromCart($gasId) - no records were deleted")
            println("CartService: removeFromCart($gasId) - searched for gasId=$gasId, calcOrderId=${activeCart.id}")
        }
    }

    fun getCartItems(): List<Long> {
        val activeCart = getActiveCart()
        return gasOrderRepository.findByCalcOrderId(activeCart.id!!).map { it.gasId }
    }

    fun getCartItemsCount(): Int {
        val count = getCartItems().size
        println("CartService: getCartItemsCount() = $count")
        return count
    }

    fun isInCart(gasId: Long): Boolean {
        val items = getCartItems()
        val isInCart = items.contains(gasId)
        println("CartService: isInCart($gasId) = $isInCart, items = $items")
        return isInCart
    }

    fun clearCart() {
        val activeCart = getActiveCart()
        gasOrderRepository.deleteAll(gasOrderRepository.findByCalcOrderId(activeCart.id!!))
    }

    fun getCartGases(gasService: GasService): List<ru.mstu.yandex.gas.model.SimpleGasModel> {
        val cartItemIds = getCartItems()
        val allGases = gasService.getAllGases()
        val cartGases = allGases.filter { gas -> cartItemIds.contains(gas.id) }

        // Получаем реальные данные из базы для каждого газа в корзине
        return cartGases.map { gas ->
            val gasOrder = gasOrderRepository.findByGasIdAndCalcOrderId(gas.id, getActiveCart().id!!)
            val concentration = gasOrder?.concentration ?: 0.0
            val concentrationPercent = concentration / 100.0 // Конвертируем в проценты

            ru.mstu.yandex.gas.model.SimpleGasModel(
                id = gas.id,
                name = gas.name,
                concentration = "${String.format("%.2f", concentrationPercent)}%",
                temperature = "${gasOrder?.temperature ?: 15}°C",
                image = gas.image
            )
        }
    }

    fun getActiveCartPublic(): ru.mstu.yandex.gas.entity.CalcOrder {
        return getActiveCart()
    }

    fun getGasOrdersForCart(calcOrderId: Long): List<ru.mstu.yandex.gas.entity.GasOrder> {
        return gasOrderRepository.findByCalcOrderId(calcOrderId)
    }

    @Transactional
    fun deleteOrder(orderId: Long): Boolean {
        return try {
            val deletedCount = calcOrderRepository.deleteOrderByIdAndUserId(orderId, DEFAULT_USER_ID)
            deletedCount > 0
        } catch (e: Exception) {
            println("CartService: deleteOrder($orderId) - error: ${e.message}")
            false
        }
    }

    fun getOrderById(orderId: Long): ru.mstu.yandex.gas.entity.CalcOrder? {
        return calcOrderRepository.findById(orderId).orElse(null)
    }

    fun getUserOrders(): List<ru.mstu.yandex.gas.entity.CalcOrder> {
        return calcOrderRepository.findByUserIdAndStatusOrderByTimestampDesc(DEFAULT_USER_ID, OrderStatus.COMPLETED)
    }

    fun getActiveCart(): ru.mstu.yandex.gas.entity.CalcOrder {
        // Ищем активную корзину (заказ со статусом DRAFT) для пользователя
        // Сначала пробуем безопасный метод: берём самый поздний черновик
        val activeCart = calcOrderRepository.findTopByUserIdAndStatusAndTempResultIsNullOrderByTimestampDesc(
            DEFAULT_USER_ID,
            OrderStatus.DRAFT
        ) ?: calcOrderRepository.findByUserIdAndStatusAndTempResultIsNull(
            DEFAULT_USER_ID,
            OrderStatus.DRAFT
        )
        println("CartService: getActiveCart() - found active cart: ${activeCart?.id}")

        return activeCart ?: run {
            // Создаем новую корзину если нет активной
            val newCart = ru.mstu.yandex.gas.entity.CalcOrder(
                userId = DEFAULT_USER_ID,
                tempResult = null,
                timestamp = LocalDateTime.now(),
                status = OrderStatus.DRAFT,
                description = "Корзина для расчета атмосферного давления"
            )
            // Сохраняем в базу и возвращаем с реальным ID
            val savedCart = calcOrderRepository.save(newCart)
            println("CartService: getActiveCart() - created new cart: ${savedCart.id}")
            savedCart
        }
    }

    private fun getDefaultConcentration(gasId: Long): Int {
        return when (gasId) {
            1L -> 4   // CO₂: 0.04% (хранится как 4)
            2L -> 2095 // O₂: 20.95% (хранится как 2095)
            3L -> 93   // Ar: 0.93% (хранится как 93)
            4L -> 7808 // N₂: 78.08% (хранится как 7808)
            5L -> 250  // H₂O: 2.5% (хранится как 250)
            else -> 0
        }
    }

    // Методы для API
    fun updateOrder(orderId: Long, updateOrderDto: ru.mstu.yandex.gas.dto.UpdateOrderDto): ru.mstu.yandex.gas.entity.CalcOrder? {
        return try {
            val order = calcOrderRepository.findById(orderId).orElse(null)
            if (order != null && order.status == OrderStatus.DRAFT) {
                val updatedOrder = order.copy(description = updateOrderDto.description ?: order.description)
                calcOrderRepository.save(updatedOrder)
            } else {
                null
            }
        } catch (e: Exception) {
            println("CartService: updateOrder($orderId) - error: ${e.message}")
            null
        }
    }

    fun formOrder(orderId: Long): ru.mstu.yandex.gas.entity.CalcOrder? {
        return try {
            val order = calcOrderRepository.findById(orderId).orElse(null)
            if (order != null && order.status == OrderStatus.DRAFT) {
                val formedOrder = order.copy(status = OrderStatus.COMPLETED)
                calcOrderRepository.save(formedOrder)
            } else {
                null
            }
        } catch (e: Exception) {
            println("CartService: formOrder($orderId) - error: ${e.message}")
            null
        }
    }

    fun completeOrder(orderId: Long): ru.mstu.yandex.gas.entity.CalcOrder? {
        return try {
            val order = calcOrderRepository.findById(orderId).orElse(null)
            if (order != null && order.status == OrderStatus.COMPLETED) {
                // Здесь можно добавить расчет стоимости/доставки
                val completedOrder = order.copy(
                    tempResult = calculateTemperatureForOrder(orderId)
                )
                calcOrderRepository.save(completedOrder)
            } else {
                null
            }
        } catch (e: Exception) {
            println("CartService: completeOrder($orderId) - error: ${e.message}")
            null
        }
    }

    fun addGasToOrder(orderId: Long, gasId: Long, concentration: Double, temperature: Double): Boolean {
        return try {
            val order = calcOrderRepository.findById(orderId).orElse(null)
            if (order != null && order.status == OrderStatus.DRAFT) {
                val gasOrder = ru.mstu.yandex.gas.entity.GasOrder(
                    gasId = gasId,
                    calcOrderId = orderId,
                    concentration = concentration,
                    temperature = temperature
                )
                gasOrderRepository.save(gasOrder)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            println("CartService: addGasToOrder($orderId, $gasId) - error: ${e.message}")
            false
        }
    }

    fun updateGasInOrder(orderId: Long, gasId: Long, concentration: Double?, temperature: Double?): Boolean {
        return try {
            val gasOrder = gasOrderRepository.findByCalcOrderIdAndGasId(orderId, gasId)
            if (gasOrder != null) {
                val updatedGasOrder = gasOrder.copy(
                    concentration = concentration ?: gasOrder.concentration,
                    temperature = temperature ?: gasOrder.temperature
                )
                gasOrderRepository.save(updatedGasOrder)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            println("CartService: updateGasInOrder($orderId, $gasId) - error: ${e.message}")
            false
        }
    }

    fun removeGasFromOrder(orderId: Long, gasId: Long): Boolean {
        return try {
            val gasOrder = gasOrderRepository.findByCalcOrderIdAndGasId(orderId, gasId)
            if (gasOrder != null) {
                gasOrderRepository.delete(gasOrder)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            println("CartService: removeGasFromOrder($orderId, $gasId) - error: ${e.message}")
            false
        }
    }

    fun getOrdersWithFilter(filter: ru.mstu.yandex.gas.dto.OrderFilterDto, pageable: org.springframework.data.domain.Pageable): List<ru.mstu.yandex.gas.entity.CalcOrder> {
        return try {
            // Исключаем удаленные и черновики
            val statusFilter = when (filter.status) {
                "COMPLETED" -> OrderStatus.COMPLETED
                else -> null
            }

            if (statusFilter != null) {
                calcOrderRepository.findByStatusOrderByTimestampDesc(statusFilter, pageable).content
            } else {
                calcOrderRepository.findByStatusNotOrderByTimestampDesc(OrderStatus.DELETED, pageable).content
            }
        } catch (e: Exception) {
            println("CartService: getOrdersWithFilter - error: ${e.message}")
            emptyList()
        }
    }

    fun getOrdersCount(filter: ru.mstu.yandex.gas.dto.OrderFilterDto): Long {
        return try {
            val statusFilter = when (filter.status) {
                "COMPLETED" -> OrderStatus.COMPLETED
                else -> null
            }

            if (statusFilter != null) {
                calcOrderRepository.countByStatus(statusFilter)
            } else {
                calcOrderRepository.countByStatusNot(OrderStatus.DELETED)
            }
        } catch (e: Exception) {
            println("CartService: getOrdersCount - error: ${e.message}")
            0L
        }
    }

    private fun calculateTemperatureForOrder(orderId: Long): Double {
        // Простая формула расчета температуры на основе газов в заявке
        val gasOrders = getGasOrdersForCart(orderId)
        return if (gasOrders.isNotEmpty()) {
            val weightedSum = gasOrders.sumOf { it.temperature * it.concentration }
            val totalConcentration = gasOrders.sumOf { it.concentration }
            weightedSum / totalConcentration
        } else {
            15.0 // Базовая температура
        }
    }
}
