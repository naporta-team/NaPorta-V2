package com.example.naporta

import android.content.Intent
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import retrofit2.HttpException
import java.io.IOException

fun AppCompatActivity.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

// Mensagem padrão para um código HTTP da API
fun apiErrorMessage(code: Int): String = when (code) {
    401 -> "Sessão expirada. Faça login novamente."
    403 -> "Você não tem permissão para esta ação."
    409 -> "Este registro já existe."
    else -> "Erro no servidor ($code). Tente novamente."
}

// Mensagem para exceções (sem conexão ou HttpException do fetchAllPages)
fun exceptionMessage(e: Throwable): String = when (e) {
    is IOException -> "Sem conexão com o servidor."
    is HttpException -> apiErrorMessage(e.code())
    else -> "Erro inesperado."
}

// Falha de resposta na área da equipe.
// Com 401, limpa a sessão da equipe e volta ao login.
fun AppCompatActivity.handleAdminFailure(code: Int, message: String? = null) {
    if (code == 401) {
        SessionManager.clearAdmin(this)
        toast(apiErrorMessage(401))
        startActivity(Intent(this, AdminLoginActivity::class.java))
        finish()
        return
    }
    toast(message ?: apiErrorMessage(code))
}

// Exceção na área da equipe (401 vindo do fetchAllPages também volta ao login)
fun AppCompatActivity.handleAdminException(e: Throwable) {
    if (e is HttpException) {
        handleAdminFailure(e.code())
    } else {
        toast(exceptionMessage(e))
    }
}