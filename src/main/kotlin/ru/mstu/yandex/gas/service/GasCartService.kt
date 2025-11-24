package ru.mstu.yandex.gas.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.mstu.yandex.gas.entity.GasOrder
import ru.mstu.yandex.gas.entity.OrderStatus
import ru.mstu.yandex.gas.repository.GasOrderRepository
import ru.mstu.yandex.gas.repository.CalcOrderRepository
import java.time.LocalDateTime

@Service
class GasCartService(
    private val gasOrderRepository: GasOrderRepository,
    private val calcOrderRepository: CalcOrderRepository
) {

    companion object {
        private const val DEFAULT_USER_ID = 4L // Для обратной совместимости со старыми HTML контроллерами
    }

    // Перегрузки для обратной совместимости со старыми HTML контроллерами
    @Transactional
    @Deprecated("Используйте addToCart(gasId, userId) с реальным userId из токена", ReplaceWith("addToCart(gasId, DEFAULT_USER_ID)"))
    fun addToCart(gasId: Long) {
        addToCart(gasId, DEFAULT_USER_ID)
    }

    @Transactional
    fun addToCart(gasId: Long, userId: Long) {
        // Получаем активную корзину (всегда с ID из базы)
        val activeCart = getActiveCart(userId)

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

    // Перегрузки для обратной совместимости со старыми HTML контроллерами
    @Transactional
    @Deprecated("Используйте removeFromCart(gasId, userId) с реальным userId из токена", ReplaceWith("removeFromCart(gasId, DEFAULT_USER_ID)"))
    fun removeFromCart(gasId: Long) {
        removeFromCart(gasId, DEFAULT_USER_ID)
    }

    @Transactional
    fun removeFromCart(gasId: Long, userId: Long) {
        println("CartService: removeFromCart($gasId) - starting for user ID: $userId")
        val activeCart = getActiveCart(userId)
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

    // Перегрузки для обратной совместимости со старыми HTML контроллерами
    @Deprecated("Используйте getCartItems(userId) с реальным userId из токена", ReplaceWith("getCartItems(DEFAULT_USER_ID)"))
    fun getCartItems(): List<Long> {
        return getCartItems(DEFAULT_USER_ID)
    }

    fun getCartItems(userId: Long): List<Long> {
        val activeCart = getActiveCart(userId)
        return gasOrderRepository.findByCalcOrderId(activeCart.id!!).map { it.gasId }
    }

    @Deprecated("Используйте getCartItemsCount(userId) с реальным userId из токена", ReplaceWith("getCartItemsCount(DEFAULT_USER_ID)"))
    fun getCartItemsCount(): Int {
        return getCartItemsCount(DEFAULT_USER_ID)
    }

    fun getCartItemsCount(userId: Long): Int {
        val count = getCartItems(userId).size
        println("CartService: getCartItemsCount() = $count for user $userId")
        return count
    }

    @Deprecated("Используйте isInCart(gasId, userId) с реальным userId из токена", ReplaceWith("isInCart(gasId, DEFAULT_USER_ID)"))
    fun isInCart(gasId: Long): Boolean {
        return isInCart(gasId, DEFAULT_USER_ID)
    }

    fun isInCart(gasId: Long, userId: Long): Boolean {
        val items = getCartItems(userId)
        val isInCart = items.contains(gasId)
        println("CartService: isInCart($gasId) = $isInCart, items = $items")
        return isInCart
    }

    @Deprecated("Используйте clearCart(userId) с реальным userId из токена", ReplaceWith("clearCart(DEFAULT_USER_ID)"))
    fun clearCart() {
        clearCart(DEFAULT_USER_ID)
    }

    fun clearCart(userId: Long) {
        val activeCart = getActiveCart(userId)
        gasOrderRepository.deleteAll(gasOrderRepository.findByCalcOrderId(activeCart.id!!))
    }

    @Deprecated("Используйте getCartGases(gasService, userId) с реальным userId из токена", ReplaceWith("getCartGases(gasService, DEFAULT_USER_ID)"))
    fun getCartGases(gasService: GasService): List<ru.mstu.yandex.gas.model.SimpleGasModel> {
        return getCartGases(gasService, DEFAULT_USER_ID)
    }

    fun getCartGases(gasService: GasService, userId: Long): List<ru.mstu.yandex.gas.model.SimpleGasModel> {
        val cartItemIds = getCartItems(userId)
        val allGases = gasService.getAllGases()
        val cartGases = allGases.filter { gas -> cartItemIds.contains(gas.id) }

        // Получаем реальные данные из базы для каждого газа в корзине
        val activeCart = getActiveCart(userId)
        return cartGases.map { gas ->
            val gasOrder = gasOrderRepository.findByGasIdAndCalcOrderId(gas.id, activeCart.id!!)
            val concentration = gasOrder?.concentration ?: 0.0
            val concentrationPercent = concentration // Уже в процентах (0-100)

            ru.mstu.yandex.gas.model.SimpleGasModel(
                id = gas.id,
                name = gas.name,
                concentration = "${String.format("%.2f", concentrationPercent)}%",
                temperature = "${gasOrder?.temperature ?: 15}°C",
                image = gas.image
            )
        }
    }

    @Deprecated("Используйте getActiveCartPublic(userId) с реальным userId из токена", ReplaceWith("getActiveCartPublic(DEFAULT_USER_ID)"))
    fun getActiveCartPublic(): ru.mstu.yandex.gas.entity.CalcOrder {
        return getActiveCartPublic(DEFAULT_USER_ID)
    }

    fun getActiveCartPublic(userId: Long): ru.mstu.yandex.gas.entity.CalcOrder {
        return getActiveCart(userId)
    }

    fun getGasOrdersForCart(calcOrderId: Long): List<ru.mstu.yandex.gas.entity.GasOrder> {
        return gasOrderRepository.findByCalcOrderId(calcOrderId)
    }

    fun getGasOrderInOrder(orderId: Long, gasId: Long): ru.mstu.yandex.gas.entity.GasOrder? {
        return gasOrderRepository.findByCalcOrderIdAndGasId(orderId, gasId)
    }

    /**
     * Рассчитать температуру для заявки на основе текущих параметров газов
     */
    fun calculateTemperatureForOrderPublic(orderId: Long): Double {
        return calculateTemperatureForOrder(orderId)
    }

    @Deprecated("Используйте deleteOrder(orderId, userId) с реальным userId из токена", ReplaceWith("deleteOrder(orderId, DEFAULT_USER_ID)"))
    @Transactional
    fun deleteOrder(orderId: Long): Boolean {
        return deleteOrder(orderId, DEFAULT_USER_ID)
    }

    @Transactional
    fun deleteOrder(orderId: Long, userId: Long): Boolean {
        return try {
            val deletedCount = calcOrderRepository.deleteOrderByIdAndUserId(orderId, userId)
            deletedCount > 0
        } catch (e: Exception) {
            println("CartService: deleteOrder($orderId) - error: ${e.message}")
            false
        }
    }

    fun getOrderById(orderId: Long): ru.mstu.yandex.gas.entity.CalcOrder? {
        return calcOrderRepository.findById(orderId).orElse(null)
    }

    @Deprecated("Используйте getUserOrders(userId) с реальным userId из токена", ReplaceWith("getUserOrders(DEFAULT_USER_ID)"))
    fun getUserOrders(): List<ru.mstu.yandex.gas.entity.CalcOrder> {
        return getUserOrders(DEFAULT_USER_ID)
    }

    fun getUserOrders(userId: Long): List<ru.mstu.yandex.gas.entity.CalcOrder> {
        return calcOrderRepository.findByUserIdAndStatusOrderByTimestampDesc(userId, OrderStatus.COMPLETED)
    }

    fun getActiveCart(userId: Long): ru.mstu.yandex.gas.entity.CalcOrder {
        // Ищем активную корзину (заказ со статусом DRAFT) для пользователя
        // Ищем самый поздний черновик, независимо от tempResult (так как после обновления концентрации tempResult может быть установлен)
        val activeCart = calcOrderRepository.findTopByUserIdAndStatusOrderByTimestampDesc(
            userId,
            OrderStatus.DRAFT
        )
        println("CartService: getActiveCart() - found active cart: ${activeCart?.id} for user $userId")

        return activeCart ?: run {
            // Создаем новую корзину если нет активной
            val newCart = ru.mstu.yandex.gas.entity.CalcOrder(
                userId = userId,
                tempResult = null,
                timestamp = LocalDateTime.now(),
                status = OrderStatus.DRAFT,
                description = "Корзина для расчета атмосферного давления"
            )
            // Сохраняем в базу и возвращаем с реальным ID
            val savedCart = calcOrderRepository.save(newCart)
            println("CartService: getActiveCart() - created new cart: ${savedCart.id} for user $userId")
            savedCart
        }
    }

    private fun getDefaultConcentration(gasId: Long): Int {
        // По умолчанию концентрация 1% для всех газов
        return 1  // 1% (хранится как 1.0 в базе)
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
                val formedOrder = order.copy(status = OrderStatus.FORMED)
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
                    concentration = concentration, // Хранится как есть (0-100)
                    temperature = temperature
                )
                gasOrderRepository.save(gasOrder)

                // Пересчитываем температуру заявки после добавления газа
                val newTemperature = calculateTemperatureForOrder(orderId)
                val updatedOrder = order.copy(tempResult = newTemperature)
                calcOrderRepository.save(updatedOrder)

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
                    concentration = concentration ?: gasOrder.concentration, // Хранится как есть (0-100)
                    temperature = temperature ?: gasOrder.temperature
                )
                gasOrderRepository.save(updatedGasOrder)

                // Пересчитываем температуру заявки после изменения параметров газа
                val order = calcOrderRepository.findById(orderId).orElse(null)
                if (order != null && order.status == OrderStatus.DRAFT) {
                    val newTemperature = calculateTemperatureForOrder(orderId)
                    val updatedOrder = order.copy(tempResult = newTemperature)
                    calcOrderRepository.save(updatedOrder)
                }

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

                // Пересчитываем температуру заявки после удаления газа
                val order = calcOrderRepository.findById(orderId).orElse(null)
                if (order != null && order.status == OrderStatus.DRAFT) {
                    val newTemperature = calculateTemperatureForOrder(orderId)
                    val updatedOrder = order.copy(tempResult = newTemperature)
                    calcOrderRepository.save(updatedOrder)
                }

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

    /**
     * Получить заявки по userId с фильтрацией
     */
    fun getOrdersByUserId(userId: Long, filter: ru.mstu.yandex.gas.dto.OrderFilterDto, pageable: org.springframework.data.domain.Pageable): List<ru.mstu.yandex.gas.entity.CalcOrder> {
        return try {
            val statusFilter = when (filter.status) {
                "COMPLETED" -> OrderStatus.COMPLETED
                "FORMED" -> OrderStatus.FORMED
                "CANCELLED" -> OrderStatus.CANCELLED
                else -> null
            }

            if (statusFilter != null) {
                calcOrderRepository.findByUserIdAndStatusOrderByTimestampDesc(userId, statusFilter, pageable).content
            } else {
                // Исключаем удаленные и черновики
                calcOrderRepository.findByUserIdAndStatusNotOrderByTimestampDesc(userId, OrderStatus.DELETED, pageable).content
            }
        } catch (e: Exception) {
            println("CartService: getOrdersByUserId - error: ${e.message}")
            emptyList()
        }
    }

    /**
     * Получить количество заявок по userId с фильтрацией
     */
    fun getOrdersCountByUserId(userId: Long, filter: ru.mstu.yandex.gas.dto.OrderFilterDto): Long {
        return try {
            val statusFilter = when (filter.status) {
                "COMPLETED" -> OrderStatus.COMPLETED
                "FORMED" -> OrderStatus.FORMED
                "CANCELLED" -> OrderStatus.CANCELLED
                else -> null
            }

            if (statusFilter != null) {
                calcOrderRepository.countByUserIdAndStatus(userId, statusFilter)
            } else {
                // Исключаем удаленные и черновики
                calcOrderRepository.countByUserIdAndStatusNot(userId, OrderStatus.DELETED)
            }
        } catch (e: Exception) {
            println("CartService: getOrdersCountByUserId - error: ${e.message}")
            0L
        }
    }

    @Transactional
    fun approveOrder(orderId: Long, comment: String?, moderatorLogin: String?): ru.mstu.yandex.gas.entity.CalcOrder? {
        return try {
            val order = calcOrderRepository.findById(orderId).orElse(null)
            if (order != null && order.status == OrderStatus.FORMED) {
                val descriptionWithModerator = if (moderatorLogin != null) {
                    "${order.description ?: ""}\nМодератор: $moderatorLogin"
                } else {
                    order.description
                }
                val approvedOrder = order.copy(
                    status = OrderStatus.COMPLETED,
                    description = comment?.let { "$descriptionWithModerator\nКомментарий модератора: $it" } ?: descriptionWithModerator
                )
                calcOrderRepository.save(approvedOrder)
            } else {
                null
            }
        } catch (e: Exception) {
            println("CartService: approveOrder($orderId) - error: ${e.message}")
            null
        }
    }

    @Transactional
    fun rejectOrder(orderId: Long, comment: String?, moderatorLogin: String?): ru.mstu.yandex.gas.entity.CalcOrder? {
        return try {
            val order = calcOrderRepository.findById(orderId).orElse(null)
            if (order != null && order.status == OrderStatus.FORMED) {
                val descriptionWithModerator = if (moderatorLogin != null) {
                    "${order.description ?: ""}\nМодератор: $moderatorLogin"
                } else {
                    order.description
                }
                val rejectedOrder = order.copy(
                    status = OrderStatus.CANCELLED,
                    description = comment?.let { "$descriptionWithModerator\nПричина отклонения: $it" } ?: descriptionWithModerator
                )
                calcOrderRepository.save(rejectedOrder)
            } else {
                null
            }
        } catch (e: Exception) {
            println("CartService: rejectOrder($orderId) - error: ${e.message}")
            null
        }
    }

    private fun calculateTemperatureForOrder(orderId: Long): Double {
        // Улучшенная формула расчета температуры на основе газов в заявке
        val gasOrders = getGasOrdersForCart(orderId)
        return if (gasOrders.isNotEmpty()) {
            // Получаем коэффициенты теплоемкости для каждого газа
            val gasHeatCapacities = gasOrders.map { gasOrder ->
                val heatCapacity = getGasHeatCapacity(gasOrder.gasId)
                val concentration = gasOrder.concentration / 100.0 // Конвертируем в доли
                val temperature = gasOrder.temperature

                // Учитываем теплоемкость и концентрацию
                Triple(heatCapacity, concentration, temperature)
            }

            // Рассчитываем средневзвешенную температуру с учетом теплоемкости
            val weightedSum = gasHeatCapacities.sumOf { (heatCapacity, concentration, temperature) ->
                heatCapacity * concentration * temperature
            }
            val totalWeight = gasHeatCapacities.sumOf { (heatCapacity, concentration, _) ->
                heatCapacity * concentration
            }

            if (totalWeight > 0) {
                weightedSum / totalWeight
            } else {
                // Если общий вес равен нулю, используем простое среднее
                gasOrders.map { it.temperature }.average()
            }
        } else {
            15.0 // Базовая температура
        }
    }

    /**
     * Получить коэффициент теплоемкости для газа (Дж/(моль·К))
     * Эти значения приблизительные для стандартных условий
     */
    private fun getGasHeatCapacity(gasId: Long): Double {
        return when (gasId) {
            1L -> 37.11  // CO₂: 37.11 Дж/(моль·К)
            2L -> 29.37  // O₂: 29.37 Дж/(моль·К)
            3L -> 20.79  // Ar: 20.79 Дж/(моль·К)
            4L -> 29.12  // N₂: 29.12 Дж/(моль·К)
            5L -> 33.58  // H₂O: 33.58 Дж/(моль·К)
            else -> 25.0 // Среднее значение для неизвестных газов
        }
    }
}
