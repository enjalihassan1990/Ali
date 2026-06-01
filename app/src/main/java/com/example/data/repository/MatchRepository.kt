package com.example.data.repository

import com.example.data.database.MatchDao
import com.example.data.database.MatchEntity
import kotlinx.coroutines.flow.Flow

class MatchRepository(private val matchDao: MatchDao) {
    val allMatches: Flow<List<MatchEntity>> = matchDao.getAllMatches()

    suspend fun insertMatch(match: MatchEntity) {
        matchDao.insertMatch(match)
    }

    suspend fun deleteAllMatches() {
        matchDao.deleteAllMatches()
    }
}
