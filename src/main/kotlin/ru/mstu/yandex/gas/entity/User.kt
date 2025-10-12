package ru.mstu.yandex.gas.entity

import jakarta.persistence.*

@Entity
@Table(name = "users")
data class User(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "password", nullable = false, length = 256)
    val password: String,

    @Column(name = "login", nullable = false, length = 256)
    val login: String,

    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], fetch = FetchType.LAZY)
    val calcOrders: List<CalcOrder> = emptyList()
)
