package com.sdd.marketplace.core.util

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Currency utilities — auto-detect user currency from device locale,
 * convert USD prices, and format amounts with local symbols.
 *
 * Exchange rates are approximate and updated periodically.
 * For production, consider fetching from a live API (e.g. exchangerate-api.com).
 */
object CurrencyUtils {

    data class CurrencyInfo(
        val code: String,
        val symbol: String,
        val name: String,
        val usdRate: Double,     // 1 USD = X units of this currency
        val decimalPlaces: Int = 2,
        val flag: String = ""
    )

    val supported = listOf(
        CurrencyInfo("USD", "$",   "US Dollar",           1.0,    2, "🇺🇸"),
        CurrencyInfo("NGN", "₦",   "Nigerian Naira",      1_550.0, 0, "🇳🇬"),
        CurrencyInfo("GHS", "GH₵", "Ghanaian Cedi",       15.8,   2, "🇬🇭"),
        CurrencyInfo("KES", "KSh", "Kenyan Shilling",     129.0,  0, "🇰🇪"),
        CurrencyInfo("ZAR", "R",   "South African Rand",  18.7,   2, "🇿🇦"),
        CurrencyInfo("GBP", "£",   "British Pound",       0.79,   2, "🇬🇧"),
        CurrencyInfo("EUR", "€",   "Euro",                0.92,   2, "🇪🇺"),
        CurrencyInfo("INR", "₹",   "Indian Rupee",        83.5,   0, "🇮🇳"),
        CurrencyInfo("EGP", "E£",  "Egyptian Pound",      48.0,   0, "🇪🇬"),
        CurrencyInfo("UGX", "USh", "Ugandan Shilling",    3_740.0, 0, "🇺🇬"),
        CurrencyInfo("TZS", "TSh", "Tanzanian Shilling",  2_640.0, 0, "🇹🇿"),
        CurrencyInfo("XOF", "CFA", "West African CFA",    603.0,  0, "🌍"),
        CurrencyInfo("CAD", "CA$", "Canadian Dollar",     1.36,   2, "🇨🇦"),
        CurrencyInfo("AUD", "A$",  "Australian Dollar",   1.53,   2, "🇦🇺"),
        CurrencyInfo("ZMW", "ZK",  "Zambian Kwacha",      27.0,   2, "🇿🇲"),
        CurrencyInfo("RWF", "RF",  "Rwandan Franc",       1_310.0, 0, "🇷🇼"),
    )

    private val byCode: Map<String, CurrencyInfo> = supported.associateBy { it.code }

    /** Map device country code → currency code */
    private val countryToCurrency = mapOf(
        "US" to "USD", "GB" to "GBP", "NG" to "NGN", "GH" to "GHS",
        "KE" to "KES", "ZA" to "ZAR", "IN" to "INR", "EG" to "EGP",
        "UG" to "UGX", "TZ" to "TZS", "SN" to "XOF", "CI" to "XOF",
        "ML" to "XOF", "BF" to "XOF", "NE" to "XOF", "TG" to "XOF",
        "BJ" to "XOF", "CA" to "CAD", "AU" to "AUD", "ZM" to "ZMW",
        "RW" to "RWF", "DE" to "EUR", "FR" to "EUR", "IT" to "EUR",
        "ES" to "EUR", "PT" to "EUR", "NL" to "EUR", "BE" to "EUR",
    )

    /** Detect best currency from the device locale. */
    fun detectCurrency(): CurrencyInfo {
        val countryCode = Locale.getDefault().country.uppercase()
        val currencyCode = countryToCurrency[countryCode] ?: "USD"
        return byCode[currencyCode] ?: byCode["USD"]!!
    }

    fun getInfo(code: String): CurrencyInfo = byCode[code] ?: byCode["USD"]!!

    /** Convert a USD amount to the target currency and return formatted string. */
    fun convertFromUsd(usdAmount: Double, targetCode: String): String {
        val info = getInfo(targetCode)
        val local = usdAmount * info.usdRate
        return if (info.decimalPlaces == 0) {
            "${info.symbol}${local.roundToInt().formatWithCommas()}"
        } else {
            "${info.symbol}${"%.${info.decimalPlaces}f".format(local)}"
        }
    }

    /** Convert a USD price to a numeric local amount (for display alongside symbol). */
    fun usdToLocal(usdAmount: Double, targetCode: String): Double {
        val info = getInfo(targetCode)
        return usdAmount * info.usdRate
    }

    /** Format a local amount with currency symbol. */
    fun format(amount: Double, currencyCode: String): String {
        val info = getInfo(currencyCode)
        return if (info.decimalPlaces == 0) {
            "${info.symbol}${amount.roundToInt().formatWithCommas()}"
        } else {
            "${info.symbol}${"%.${info.decimalPlaces}f".format(amount)}"
        }
    }

    private fun Int.formatWithCommas(): String =
        "%,d".format(this)
}
