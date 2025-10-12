package ru.mstu.yandex.gas.controller

import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import ru.mstu.yandex.gas.service.GasService
import ru.mstu.yandex.gas.service.CartService

@Controller
@RequestMapping("/")
class HomeController(
    private val gasService: GasService,
    private val cartService: CartService
) {

    // GET - Поиск и получение газов для расчета атмосферного давления
    @GetMapping
    fun getAtmosphericGases(
        @RequestParam(required = false) search: String?,
        model: Model
    ): String {
        val gases = if (search.isNullOrBlank()) {
            gasService.getAllGases()
        } else {
            gasService.searchGases(search)
        }

        // Добавляем информацию о состоянии корзины для каждого газа
        val gasesWithCartStatus = gases.map { gas ->
            mapOf(
                "gas" to gas,
                "isInCart" to cartService.isInCart(gas.id)
            )
        }

        model.addAttribute("gasesWithCartStatus", gasesWithCartStatus)
        model.addAttribute("searchQuery", search ?: "")
        model.addAttribute("cartCount", cartService.getCartItemsCount())

        return "home"
    }
}
