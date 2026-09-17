package com.faceentry.zenny.navigation
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@Serializable sealed interface ZennyRoute : NavKey

@Serializable data object SignIn : ZennyRoute
//@Serializable data object MainShell : ZennyRoute
@Serializable data object Home : ZennyRoute
//@Serializable data object Stats : ZennyRoute
//@Serializable data object AddExpense : ZennyRoute
//@Serializable data object ScanReceipt : ZennyRoute
//@Serializable data class ExpenseDetail(val id: String) : ZennyRoute

val ZennyNavConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(SignIn::class, SignIn.serializer())
            subclass(Home::class, Home.serializer())
        }
    }
}