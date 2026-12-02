package com.example.naporta.network

// --- Paginação: todas as listas da API vêm nesse formato ---
data class PaginatedResponse<T>(
    val data: List<T>,
    val page: Int,
    val perPage: Int,
    val total: Int,
    val totalPages: Int
)

// --- Auth ---
data class LoginRequest(val email: String, val password: String)
data class LoginUser(val id: String, val name: String, val email: String, val role: String)
data class LoginResponse(val token: String, val user: LoginUser)

// --- Guest ---
data class GuestResponse(
    val id: String,
    val name: String,
    val token: String,
    val active: Boolean,
    val checked_in: String? = null,
    val checked_out: String? = null,
    val room: RoomResponse
)

data class CreateGuestRequest(
    val name: String,
    val room_id: String
)

data class CreateGuestResponse(
    val id: String,
    val name: String,
    val token: String,
    val room_id: String,
    val active: Boolean,
    val checked_in: String
)

// --- Room ---
data class RoomResponse(
    val id: String,
    val number: String
)

data class CreateRoomRequest(val number: String)

// --- User ---
data class UserResponse(
    val id: String,
    val name: String,
    val email: String,
    val role: String,
    val active: Boolean,
    val created_at: String
)

data class UpdateRoleRequest(val role: String)

data class UpdateActiveRequest(val active: Boolean)

data class UpdatePasswordRequest(val password: String)

data class CreateUserRequest(
    val name: String,
    val email: String,
    val password: String,
    val role: String = "employee"
)

// --- MenuItem ---
data class MenuItemResponse(
    val id: String,
    val name: String,
    val description: String?,
    val price: String,          // Decimal vem como string
    val image_url: String?,
    val category: String,
    val category_id: String? = null,
    val available: Boolean
)

data class TopMenuItemResponse(
    val id: String,
    val name: String,
    val description: String?,
    val price: String,
    val image_url: String?,
    val category: String,
    val available: Boolean,
    val total_sold: Int
)

data class CreateMenuItemRequest(
    val name: String,
    val description: String,
    val price: Double,
    val image_url: String,
    val category: String
)

data class MenuItemRequest(
    val name: String,
    val description: String,
    val price: Double,
    val image_url: String,
    val category_id: String,
    val available: Boolean = true
)

// --- Category ---
data class CategoryResponse(
    val id: String,
    val name: String,
    val active: Boolean,
    val created_at: String,
    val item_count: Int = 0
)

data class CreateCategoryRequest(
    val name: String
)

data class UpdateCategoryRequest(
    val name: String? = null,
    val active: Boolean? = null
)

// --- Order ---
data class CreateOrderRequest(
    val guest_id: String,
    val items: List<OrderItemRequest>
)

data class OrderItemRequest(
    val menu_item_id: String,
    val quantity: Int
)

data class OrderResponse(
    val id: String,
    val status: String,
    val created_at: String
)

data class GuestOrderItemResponse(
    val id: String,
    val quantity: Int,
    val price: String,
    val menu_item: MenuItemResponse
)

data class GuestOrderResponse(
    val id: String,
    val status: String,
    val created_at: String,
    val items: List<GuestOrderItemResponse>
)

data class AdminOrderGuestResponse(
    val id: String,
    val name: String,
    val room: RoomResponse
)

data class AdminOrderResponse(
    val id: String,
    val status: String,
    val created_at: String,
    val guest: AdminOrderGuestResponse,
    val items: List<GuestOrderItemResponse>
)

data class UpdateOrderStatusRequest(
    val status: String
)

// --- Dashboard ---
data class DashboardPeriodResponse(val orders: Int, val meals: Int, val revenue: Double)

data class WeeklyVolumeResponse(val label: String, val date: String, val orders: Int)

data class DashboardResponse(
    val today: DashboardPeriodResponse,
    val month: DashboardPeriodResponse,
    val monthMealsByCategory: Map<String, Int>,
    val pendingOrders: Int,
    val preparingOrders: Int,
    val deliveredToday: Int,
    val availableMenuItems: Int,
    val weeklyVolume: List<WeeklyVolumeResponse>
)