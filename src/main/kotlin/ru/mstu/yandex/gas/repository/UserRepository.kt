package ru.mstu.yandex.gas.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import ru.mstu.yandex.gas.entity.User

@Repository
interface UserRepository : JpaRepository<User, Long> {

    // Методы для получения массивов записей
    override fun findAll(): List<User>
    fun findByLogin(login: String): List<User>
    fun findByLoginContainingIgnoreCase(login: String): List<User>

    @Query("SELECT u FROM User u ORDER BY u.login ASC")
    fun findAllOrderByLogin(): List<User>

    @Query("SELECT u FROM User u WHERE u.login LIKE %:pattern%")
    fun findByLoginPattern(pattern: String): List<User>

    // Методы для проверки существования
    fun existsByLogin(login: String): Boolean

    // Методы для создания записей (наследуются от JpaRepository)
    // save(entity: User): User
    // saveAll(entities: Iterable<User>): List<User>
}
