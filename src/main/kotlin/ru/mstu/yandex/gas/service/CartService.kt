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
                concentration = getDefaultConcentration(gasId),
                temperature = 15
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
            val concentration = gasOrder?.concentration ?: 0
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

    private fun getActiveCart(): ru.mstu.yandex.gas.entity.CalcOrder {
        // Ищем активную корзину (заказ со статусом DRAFT) для пользователя
        val activeCart = calcOrderRepository.findByUserIdAndStatusAndTempResultIsNull(DEFAULT_USER_ID, OrderStatus.DRAFT)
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
}
