package com.example.data

import kotlinx.coroutines.flow.Flow

class PantryRepository(private val pantryDao: PantryDao) {
    val allItems: Flow<List<PantryItem>> = pantryDao.getAllItems()

    suspend fun insertItem(item: PantryItem): Long {
        return pantryDao.insertItem(item)
    }

    suspend fun updateItem(item: PantryItem) {
        pantryDao.updateItem(item)
    }

    suspend fun deleteItem(item: PantryItem) {
        pantryDao.deleteItem(item)
    }

    suspend fun deleteItemById(id: Int) {
        pantryDao.deleteItemById(id)
    }

    suspend fun clearAll() {
        pantryDao.clearAll()
    }
}
