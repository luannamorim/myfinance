package io.github.luannamorim.myfinance.domain.cash

/**
 * Narrows the cash figures to what belongs to one owner ("titular"): [Personal] (no owner, transfers included) or
 * one company or project ([Of]). No filter (null) is everything. Cash itself is one: balances and projections
 * never split by owner, only the month's income, expenses and lists do.
 */
sealed interface OwnerFilter {
    fun matches(ownerId: Long?): Boolean

    data object Personal : OwnerFilter {
        override fun matches(ownerId: Long?) = ownerId == null
    }

    data class Of(val ownerId: Long) : OwnerFilter {
        override fun matches(ownerId: Long?) = ownerId == this.ownerId
    }
}

/**
 * The templates and occurrences of [filter] (all of them when null). Adjustments stay: they are cash, not anyone's
 * income or expense, and the screens don't show balances while narrowed.
 */
fun CashLedger.ownedBy(filter: OwnerFilter?): CashLedger =
    if (filter == null) {
        this
    } else {
        copy(templates = templates.filter { filter.matches(it.ownerId) }, occurrences = occurrences.filter { filter.matches(it.ownerId) })
    }
