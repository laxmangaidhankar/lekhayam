package com.dhandrishti.app.data

import com.dhandrishti.app.data.db.CustomerDao
import com.dhandrishti.app.data.db.CustomerEntity
import com.dhandrishti.core.util.Text
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Customer names stay on the device. Signed payloads only carry the local alias id. */
@Singleton
class CustomerRepository @Inject constructor(private val dao: CustomerDao) {
    val customers = dao.observeAll()

    suspend fun find(name: String): CustomerEntity? = Text.fuzzyFind(name, dao.all()) { it.displayName }

    suspend fun findOrCreate(name: String): CustomerEntity {
        find(name)?.let { return it }
        val c = CustomerEntity("c-" + UUID.randomUUID().toString().take(8), name.trim(), System.currentTimeMillis())
        dao.insert(c)
        return c
    }

    suspend fun get(id: String) = dao.get(id)
    suspend fun all() = dao.all()
}
