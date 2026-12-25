package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CartItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom

private val Context.cartDataStore by preferencesDataStore(name = "joembe_cart_prefs")

class CartDataStore(private val context: Context) {
    private val cartKey = stringPreferencesKey("karsa_goods_cart_v1")
    private val visitorIdKey = stringPreferencesKey("joembe_visitor_id_v1")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getOrCreateVisitorId(): String {
        return try {
            val existing = context.cartDataStore.data.map { it[visitorIdKey] }.first()
            if (!existing.isNullOrBlank() && existing.matches(Regex("^[a-zA-Z0-9_\\-]{6,64}$"))) {
                existing
            } else {
                val bytes = ByteArray(8)
                SecureRandom().nextBytes(bytes)
                val hex = bytes.joinToString("") { "%02x".format(it) }
                val generated = "app_$hex"
                context.cartDataStore.edit { prefs ->
                    prefs[visitorIdKey] = generated
                }
                generated
            }
        } catch (_: Exception) {
            val bytes = ByteArray(8)
            SecureRandom().nextBytes(bytes)
            "app_" + bytes.joinToString("") { "%02x".format(it) }
        }
    }

    suspend fun loadCart(): List<CartItem> {
        return try {
            val raw = context.cartDataStore.data.map { it[cartKey] }.first() ?: return emptyList()
            json.decodeFromString<List<CartItem>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveCart(items: List<CartItem>) {
        try {
            val light = items.map { item ->
                if (item.imageUrl.startsWith("data:")) item.copy(imageUrl = "") else item
            }
            val encoded = json.encodeToString(light)
            context.cartDataStore.edit { prefs ->
                prefs[cartKey] = encoded
            }
        } catch (_: Exception) {
            // Ignore persistence quota errors
        }
    }
}
