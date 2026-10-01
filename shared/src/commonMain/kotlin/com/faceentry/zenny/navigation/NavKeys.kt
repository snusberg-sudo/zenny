package com.faceentry.zenny.navigation
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@Serializable sealed interface ZennyRoute : NavKey

@Serializable data object SignIn : ZennyRoute
@Serializable data object MainShell : ZennyRoute
@Serializable data object Home : ZennyRoute
@Serializable data object Expenses : ZennyRoute
@Serializable data object Stats : ZennyRoute
@Serializable data object  Settings : ZennyRoute
@Serializable data object AddExpense : ZennyRoute
@Serializable data object Categories : ZennyRoute
@Serializable data object PaymentMethods : ZennyRoute
@Serializable data class ExpenseDetail(val id: String) : ZennyRoute
@Serializable data class EditExpense(val id: String) : ZennyRoute
//@Serializable data object ScanReceipt : ZennyRoute

val ZennyNavConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(SignIn::class, SignIn.serializer())
            subclass(MainShell::class, MainShell.serializer())
            subclass(Home::class, Home.serializer())
            subclass(Expenses::class, Expenses.serializer())
            subclass(Stats::class, Stats.serializer())
            subclass(Settings::class, Settings.serializer())
            subclass(AddExpense::class, AddExpense.serializer())
            subclass(Categories::class, Categories.serializer())
            subclass(PaymentMethods::class, PaymentMethods.serializer())
            subclass(ExpenseDetail::class, ExpenseDetail.serializer())
            subclass(EditExpense::class, EditExpense.serializer())
        }
    }
}