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
@Serializable data object Transactions : ZennyRoute
@Serializable data object Stats : ZennyRoute
@Serializable data object  Settings : ZennyRoute
@Serializable data object AddTransaction : ZennyRoute
@Serializable data object Categories : ZennyRoute
@Serializable data object PaymentMethods : ZennyRoute
@Serializable data class TransactionDetail(val id: String) : ZennyRoute
@Serializable data class EditTransaction(val id: String) : ZennyRoute
@Serializable data object Recurring : ZennyRoute
@Serializable data object AddRecurring : ZennyRoute
@Serializable data class EditRecurring(val id: String) : ZennyRoute
//@Serializable data object ScanReceipt : ZennyRoute

val ZennyNavConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(SignIn::class, SignIn.serializer())
            subclass(MainShell::class, MainShell.serializer())
            subclass(Home::class, Home.serializer())
            subclass(Transactions::class, Transactions.serializer())
            subclass(Stats::class, Stats.serializer())
            subclass(Settings::class, Settings.serializer())
            subclass(AddTransaction::class, AddTransaction.serializer())
            subclass(Categories::class, Categories.serializer())
            subclass(PaymentMethods::class, PaymentMethods.serializer())
            subclass(TransactionDetail::class, TransactionDetail.serializer())
            subclass(EditTransaction::class, EditTransaction.serializer())
            subclass(Recurring::class, Recurring.serializer())
            subclass(AddRecurring::class, AddRecurring.serializer())
            subclass(EditRecurring::class, EditRecurring.serializer())
        }
    }
}