package ru.mstu.yandex.gas.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.*
import ru.mstu.yandex.gas.service.GasCartService

@Controller
@RequestMapping("/api/cart")
class GasCartController(
    private val cartService: GasCartService
) {

    // POST - Добавление газа в заявку на расчет атмосферного давления
    @PostMapping("/add/{gasId}")
    @ResponseBody
    fun addGasToPressureOrder(@PathVariable gasId: Long): ResponseEntity<Map<String, Any>> {
        cartService.addToCart(gasId)
        return ResponseEntity.ok(mapOf(
            "success" to true,
            "message" to "Газ добавлен в заявку на расчет атмосферного давления",
            "cartCount" to cartService.getCartItemsCount()
        ))
    }

    @PostMapping("/remove/{gasId}")
    @ResponseBody
    fun removeGasFromPressureOrder(@PathVariable gasId: Long): ResponseEntity<Map<String, Any>> {
        println("PressureCartController: removeFromCart($gasId) - request received")
        try {
            cartService.removeFromCart(gasId)
            val cartCount = cartService.getCartItemsCount()
            println("PressureCartController: removeFromCart($gasId) - cart count after removal: $cartCount")
            return ResponseEntity.ok(mapOf(
                "success" to true,
                "message" to "Газ удален из заявки на расчет атмосферного давления",
                "cartCount" to cartCount
            ))
        } catch (e: Exception) {
            println("PressureCartController: removeFromCart($gasId) - error: ${e.message}")
            e.printStackTrace()
            return ResponseEntity.ok(mapOf(
                "success" to false,
                "message" to "Ошибка при удалении: ${e.message}",
                "cartCount" to cartService.getCartItemsCount()
            ))
        }
    }

    @GetMapping("/count")
    @ResponseBody
    fun getPressureOrderCount(): ResponseEntity<Map<String, Int>> {
        return ResponseEntity.ok(mapOf("count" to cartService.getCartItemsCount()))
    }

    @GetMapping("/items")
    @ResponseBody
    fun getCartItems(): ResponseEntity<List<Long>> {
        return ResponseEntity.ok(cartService.getCartItems())
    }

    @PostMapping("/clear")
    @ResponseBody
    fun clearCart(): ResponseEntity<Map<String, Any>> {
        cartService.clearCart()
        return ResponseEntity.ok(mapOf(
            "success" to true,
            "message" to "Корзина очищена"
        ))
    }

    @GetMapping("/debug")
    @ResponseBody
    fun debugCart(): ResponseEntity<Map<String, Any>> {
        val activeCart = cartService.getActiveCartPublic()
        val cartItems = cartService.getCartItems()
        val cartCount = cartService.getCartItemsCount()

        return ResponseEntity.ok(mapOf(
            "activeCart" to mapOf(
                "id" to activeCart.id,
                "userId" to activeCart.userId,
                "tempResult" to activeCart.tempResult,
                "timestamp" to activeCart.timestamp.toString()
            ),
            "cartItems" to cartItems,
            "cartCount" to cartCount
        ))
    }

    @GetMapping("/test")
    @ResponseBody
    fun testEndpoint(): ResponseEntity<Map<String, Any>> {
        println("CartController: test endpoint called")
        return ResponseEntity.ok(mapOf(
            "success" to true,
            "message" to "Test endpoint working",
            "timestamp" to System.currentTimeMillis()
        ))
    }
}
