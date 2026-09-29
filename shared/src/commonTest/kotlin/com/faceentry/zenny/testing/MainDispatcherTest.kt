package com.faceentry.zenny.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/** ViewModels launch on `Dispatchers.Main`; tests replace it with an unconfined test dispatcher. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class MainDispatcherTest {
    @BeforeTest
    fun installTestMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun removeTestMain() = Dispatchers.resetMain()
}
