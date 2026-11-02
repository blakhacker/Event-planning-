package com.example.model

import androidx.annotation.StringRes
import com.example.R
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class BillingUnit(@StringRes val labelRes: Int, val pdfLabel: String) {
    PIECE(R.string.bunit_piece, "pc"),
    FEET(R.string.bunit_ft, "ft"),
    SQFT(R.string.bunit_sqft, "sq.ft"),
    SET(R.string.bunit_set, "set"),
    DAY(R.string.bunit_day, "day"),
    LUMPSUM(R.string.bunit_lumpsum, "lump sum");

    companion object {
        fun fromKey(key: String): BillingUnit =
            entries.firstOrNull { it.name == key } ?: PIECE
    }
}

enum class LedgerEntryType {
    PAYMENT_IN,
    EXPENSE_OUT;

    companion object {
        fun fromKey(key: String): LedgerEntryType =
            entries.firstOrNull { it.name == key } ?: EXPENSE_OUT
    }
}

enum class PaymentMode(@StringRes val labelRes: Int, val pdfLabel: String) {
    CASH(R.string.pmode_cash, "Cash"),
    UPI(R.string.pmode_upi, "UPI"),
    BANK(R.string.pmode_bank, "Bank/NEFT"),
    CHEQUE(R.string.pmode_cheque, "Cheque");

    companion object {
        fun fromKey(key: String): PaymentMode =
            entries.firstOrNull { it.name == key } ?: CASH
    }
}

enum class LedgerCategory(
    @StringRes val labelRes: Int,
    val pdfLabel: String,
    val defaultType: LedgerEntryType
) {
    CLIENT_ADVANCE(R.string.lcat_client_advance, "Order Payment", LedgerEntryType.PAYMENT_IN),
    FINAL_SETTLEMENT(R.string.lcat_final_settlement, "Final Settlement", LedgerEntryType.PAYMENT_IN),
    TRANSPORT(R.string.lcat_transport, "Transport & Loading", LedgerEntryType.EXPENSE_OUT),
    GENERATOR(R.string.lcat_generator, "Generator & Diesel", LedgerEntryType.EXPENSE_OUT),
    DECOR(R.string.lcat_decor, "Flowers & Decor", LedgerEntryType.EXPENSE_OUT),
    SUBRENTAL(R.string.lcat_subrental, "Sub-Rental", LedgerEntryType.EXPENSE_OUT),
    HARDWARE(R.string.lcat_hardware, "Rigging & Hardware", LedgerEntryType.EXPENSE_OUT),
    LABOUR(R.string.lcat_labour, "Labour Payout", LedgerEntryType.EXPENSE_OUT),
    FOOD_SITE(R.string.lcat_food_site, "Site & Misc", LedgerEntryType.EXPENSE_OUT);

    companion object {
        fun fromKey(key: String): LedgerCategory =
            entries.firstOrNull { it.name == key } ?: FOOD_SITE

        fun forEntryType(type: LedgerEntryType): List<LedgerCategory> =
            entries.filter { it.defaultType == type }
    }
}

enum class LedgerFilter {
    ALL,
    PAYMENTS_IN,
    EXPENSES_OUT,
    LABOUR_ONLY
}

data class OrderDraftLine(
    val localId: String,
    val catalogItemId: String? = null,
    val itemName: String,
    val unit: BillingUnit = BillingUnit.PIECE,
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0
) {
    val lineTotal: Double get() = (quantity.coerceAtLeast(0.0)) * (unitPrice.coerceAtLeast(0.0))
}

data class OrderBillCalculation(
    val subtotal: Double,
    val discountPercent: Double,
    val discountAmount: Double,
    val netTotal: Double,
    val paidAmount: Double,
    val balanceDue: Double
) {
    val isPaid: Boolean get() = netTotal > 0.0 && balanceDue <= 0.01
    val isPartial: Boolean get() = paidAmount > 0.01 && balanceDue > 0.01

    companion object {
        fun compute(
            subtotal: Double,
            discountPercent: Double,
            paidAmount: Double = 0.0
        ): OrderBillCalculation {
            val safeSubtotal = subtotal.coerceAtLeast(0.0)
            val safePct = discountPercent.coerceIn(0.0, 100.0)
            val discAmt = safeSubtotal * (safePct / 100.0)
            val net = (safeSubtotal - discAmt).coerceAtLeast(0.0)
            val safePaid = paidAmount.coerceAtLeast(0.0)
            val due = (net - safePaid).coerceAtLeast(0.0)
            return OrderBillCalculation(
                subtotal = safeSubtotal,
                discountPercent = safePct,
                discountAmount = discAmt,
                netTotal = net,
                paidAmount = safePaid,
                balanceDue = due
            )
        }
    }
}

data class OverallFinanceOverview(
    val totalBilled: Double = 0.0,
    val totalPaymentsIn: Double = 0.0,
    val totalExpensesOut: Double = 0.0,
    val netLedgerBalance: Double = 0.0,
    val totalReceivableDue: Double = 0.0,
    val totalLabourEarned: Double = 0.0,
    val totalLabourPaid: Double = 0.0,
    val totalLabourPayable: Double = 0.0
)

object CurrencyFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US)
    private val wholeFmt = DecimalFormat("#,##0", symbols)
    private val decFmt = DecimalFormat("#,##0.00", symbols)
    private val qtyFmt = DecimalFormat("0.##", symbols)

    fun formatInr(amount: Double): String {
        val sign = if (amount < -0.005) "-" else ""
        val absVal = abs(amount)
        val hasCents = abs(absVal - kotlin.math.round(absVal)) > 0.005
        val formatted = if (hasCents) decFmt.format(absVal) else wholeFmt.format(absVal)
        return "${sign}₹$formatted"
    }

    fun formatPdfAmount(amount: Double): String {
        val sign = if (amount < -0.005) "-" else ""
        val absVal = abs(amount)
        val hasCents = abs(absVal - kotlin.math.round(absVal)) > 0.005
        val formatted = if (hasCents) decFmt.format(absVal) else wholeFmt.format(absVal)
        return "${sign}Rs. $formatted"
    }

    fun formatQty(value: Double): String = qtyFmt.format(value)
}
