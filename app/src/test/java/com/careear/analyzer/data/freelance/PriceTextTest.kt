package com.careear.analyzer.data.freelance

import com.careear.analyzer.ui.freelance.price
import org.junit.Assert.assertEquals
import org.junit.Test

class PriceTextTest {
    @Test fun zeroIsNegotiable() = assertEquals("توافقی", price(0))
    @Test fun amountInTomans() = assertEquals("۵٬۰۰۰٬۰۰۰ تومان", price(5_000_000))
}
