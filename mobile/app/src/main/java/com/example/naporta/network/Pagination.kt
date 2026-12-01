package com.example.naporta.network

import retrofit2.HttpException
import retrofit2.Response

// Busca todas as páginas de uma rota paginada e devolve uma lista única.
// Lança HttpException quando alguma página falha (ex.: 401, 403).
suspend fun <T> fetchAllPages(
    fetchPage: suspend (page: Int) -> Response<PaginatedResponse<T>>
): List<T> {
    val all = mutableListOf<T>()
    var page = 1
    var totalPages = 1

    do {
        val response = fetchPage(page)
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw HttpException(response)
        }
        all += body.data
        totalPages = body.totalPages
        page++
    } while (page <= totalPages)

    return all
}