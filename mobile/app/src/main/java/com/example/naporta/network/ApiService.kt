package com.example.naporta.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // Auth
    @POST("sessions")
    suspend fun login(@Body body: LoginRequest): Response<LoginResponse>

    // Guest (público: usado ao ler o QR code)
    @GET("guests/{token}")
    suspend fun getGuestByToken(@Path("token") token: String): Response<GuestResponse>

    // Guests (equipe)
    @GET("guests")
    suspend fun getGuests(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int,
        @Query("status") status: String = "active"
    ): Response<PaginatedResponse<GuestResponse>>

    @POST("guests")
    suspend fun createGuest(
        @Header("Authorization") bearer: String,
        @Body body: CreateGuestRequest
    ): Response<CreateGuestResponse>

    @PATCH("guests/{id}/checkout")
    suspend fun checkoutGuest(
        @Header("Authorization") bearer: String,
        @Path("id") id: String
    ): Response<okhttp3.ResponseBody>

    @PATCH("guests/{id}/self-checkout")
    suspend fun guestSelfCheckout(
        @Header("X-Guest-Token") token: String,
        @Path("id") id: String
    ): Response<okhttp3.ResponseBody>

    // Rooms (equipe)
    @GET("rooms")
    suspend fun getRooms(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int
    ): Response<PaginatedResponse<RoomResponse>>

    @POST("rooms")
    suspend fun createRoom(
        @Header("Authorization") bearer: String,
        @Body body: CreateRoomRequest
    ): Response<RoomResponse>

    // Users (equipe)
    @GET("users")
    suspend fun getUsers(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int,
        @Query("query") query: String?,
        @Query("active") active: String? = null
    ): Response<PaginatedResponse<UserResponse>>

    @POST("users")
    suspend fun createUser(
        @Header("Authorization") bearer: String,
        @Body body: CreateUserRequest
    ): Response<UserResponse>

    @PATCH("users/{id}/role")
    suspend fun updateUserRole(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: UpdateRoleRequest
    ): Response<UserResponse>

    @PATCH("users/{id}/active")
    suspend fun updateUserActive(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: UpdateActiveRequest
    ): Response<UserResponse>

    @PATCH("users/{id}/password")
    suspend fun updateUserPassword(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: UpdatePasswordRequest
    ): Response<UserResponse>

    // Menu (público: só disponíveis)
    @GET("menu")
    suspend fun getMenuGuest(
        @Query("page") page: Int,
        @Query("category") category: String?
    ): Response<PaginatedResponse<MenuItemResponse>>

    // Menu (público: top mais pedidos nos últimos 30 dias)
    @GET("menu/top")
    suspend fun getTopMenu(
        @Query("limit") limit: Int = 2
    ): Response<List<TopMenuItemResponse>>

    // Menu (equipe: todos)
    @GET("menu/all")
    suspend fun getMenuItems(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int
    ): Response<PaginatedResponse<MenuItemResponse>>

    @POST("menu")
    suspend fun createMenuItem(
        @Header("Authorization") bearer: String,
        @Body body: MenuItemRequest
    ): Response<MenuItemResponse>

    @PATCH("menu/{id}")
    suspend fun updateMenuItem(
        @Path("id") id: String,
        @Header("Authorization") bearer: String,
        @Body body: MenuItemRequest
    ): Response<MenuItemResponse>

    @DELETE("menu/{id}")
    suspend fun deleteMenuItem(
        @Path("id") id: String,
        @Header("Authorization") bearer: String
    ): Response<Unit>

    // Categories (equipe)
    @GET("categories")
    suspend fun getCategories(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int
    ): Response<PaginatedResponse<CategoryResponse>>

    @POST("categories")
    suspend fun createCategory(
        @Header("Authorization") bearer: String,
        @Body body: CreateCategoryRequest
    ): Response<CategoryResponse>

    @PATCH("categories/{id}")
    suspend fun updateCategory(
        @Path("id") id: String,
        @Header("Authorization") bearer: String,
        @Body body: UpdateCategoryRequest
    ): Response<CategoryResponse>

    @DELETE("categories/{id}")
    suspend fun deleteCategory(
        @Path("id") id: String,
        @Header("Authorization") bearer: String
    ): Response<Unit>

    // Orders (hóspede: precisa do token do QR no header)
    @GET("orders/{guest_id}")
    suspend fun getGuestOrders(
        @Path("guest_id") guestId: String,
        @Header("X-Guest-Token") guestToken: String,
        @Query("page") page: Int
    ): Response<PaginatedResponse<GuestOrderResponse>>

    @POST("orders")
    suspend fun createOrder(
        @Header("X-Guest-Token") guestToken: String,
        @Body body: CreateOrderRequest
    ): Response<OrderResponse>

    @PATCH("orders/{id}/cancel")
    suspend fun cancelOrder(
        @Path("id") orderId: String,
        @Header("X-Guest-Token") guestToken: String
    ): Response<OrderResponse>

    // Dashboard (equipe)
    @GET("dashboard")
    suspend fun getDashboard(
        @Header("Authorization") bearer: String
    ): Response<DashboardResponse>

    // Orders (equipe)
    @GET("orders")
    suspend fun getAdminOrders(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int,
        @Query("status") status: String? = null
    ): Response<PaginatedResponse<AdminOrderResponse>>

    @GET("orders/{id}")
    suspend fun getAdminOrderDetail(
        @Path("id") orderId: String,
        @Header("Authorization") bearer: String
    ): Response<AdminOrderResponse>

    @PATCH("orders/{id}/status")
    suspend fun updateOrderStatus(
        @Path("id") orderId: String,
        @Header("Authorization") bearer: String,
        @Body body: UpdateOrderStatusRequest
    ): Response<OrderResponse>
}