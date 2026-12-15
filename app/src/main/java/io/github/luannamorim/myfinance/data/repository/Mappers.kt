package io.github.luannamorim.myfinance.data.repository

import io.github.luannamorim.myfinance.data.db.entity.AssetCategoryEntity
import io.github.luannamorim.myfinance.data.db.entity.AssetEntity
import io.github.luannamorim.myfinance.data.db.entity.AssetFlowEntity
import io.github.luannamorim.myfinance.data.db.entity.AssetPriceEntity
import io.github.luannamorim.myfinance.data.db.entity.AssetSplitEntity
import io.github.luannamorim.myfinance.data.db.entity.AssetValuationEntity
import io.github.luannamorim.myfinance.data.db.entity.CashAdjustmentEntity
import io.github.luannamorim.myfinance.data.db.entity.CategoryEntity
import io.github.luannamorim.myfinance.data.db.entity.ExchangeRateEntity
import io.github.luannamorim.myfinance.data.db.entity.OccurrenceEntity
import io.github.luannamorim.myfinance.data.db.entity.OwnerEntity
import io.github.luannamorim.myfinance.data.db.entity.TransactionTemplateEntity
import io.github.luannamorim.myfinance.domain.cash.RecurrenceRule
import io.github.luannamorim.myfinance.domain.market.MarketData
import io.github.luannamorim.myfinance.domain.market.PricePoint
import io.github.luannamorim.myfinance.domain.market.Split
import io.github.luannamorim.myfinance.domain.market.SymbolHistory
import io.github.luannamorim.myfinance.domain.model.Asset
import io.github.luannamorim.myfinance.domain.model.AssetCategory
import io.github.luannamorim.myfinance.domain.model.AssetFlow
import io.github.luannamorim.myfinance.domain.model.CashAdjustment
import io.github.luannamorim.myfinance.domain.model.Category
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.ExchangeRate
import io.github.luannamorim.myfinance.domain.model.Money
import io.github.luannamorim.myfinance.domain.model.Occurrence
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.domain.model.TransactionTemplate
import io.github.luannamorim.myfinance.domain.model.Valuation
import io.github.luannamorim.myfinance.domain.portfolio.PortfolioData
import java.math.BigDecimal
import java.time.LocalDate

internal fun Long.toDate(): LocalDate = LocalDate.ofEpochDay(this)

internal fun CategoryEntity.toDomain() = Category(id, name, kind, icon, seedKey, archived, position)

internal fun OwnerEntity.toDomain() = Owner(id, name, archived, position)

internal fun AssetCategoryEntity.toDomain() = AssetCategory(id, name, assetGroup, icon, seedKey, archived, position)

internal fun TransactionTemplateEntity.toDomain() = TransactionTemplate(
    id = id,
    name = name,
    categoryId = categoryId,
    kind = kind,
    expected = Money(expectedAmount, currency),
    rule = RecurrenceRule(recurrenceUnit, recurrenceInterval),
    startDate = startDate.toDate(),
    anchorDate = anchorDate.toDate(),
    endDate = endDate?.toDate(),
    description = description,
    active = active,
    generatedThrough = generatedThrough?.toDate(),
    assetId = assetId,
    ownerId = ownerId,
)

internal fun OccurrenceEntity.toDomain() = Occurrence(
    id = id,
    templateId = templateId,
    scheduledDate = scheduledDate?.toDate(),
    dueDate = dueDate.toDate(),
    name = name,
    categoryId = categoryId,
    kind = kind,
    expected = Money(expectedAmount, currency),
    description = description,
    state = state,
    actual = actualAmount?.let { Money(it, actualCurrency ?: currency) },
    actualDate = actualDate?.toDate(),
    note = note,
    customized = customized,
    assetId = assetId,
    ownerId = ownerId,
)

internal fun CashAdjustmentEntity.toDomain() = CashAdjustment(id, kind, date.toDate(), Money(amount, currency), note)

internal fun AssetEntity.toDomain() = Asset(
    id = id,
    name = name,
    categoryId = categoryId,
    currency = currency,
    description = description,
    institution = institution,
    acquisitionDate = acquisitionDate.toDate(),
    quantity = quantity?.let(::BigDecimal),
    notes = notes,
    imagePath = imagePath,
    ticker = ticker,
)

internal fun AssetFlowEntity.toDomain(currency: Currency) =
    AssetFlow(id, assetId, kind, date.toDate(), Money(amount, currency), quantityDelta?.let(::BigDecimal), note, occurrenceId)

internal fun AssetValuationEntity.toDomain(currency: Currency) = Valuation(id, assetId, date.toDate(), Money(value, currency), note)

internal fun AssetPriceEntity.toDomain() = PricePoint(date.toDate(), BigDecimal(price), fetchedAtMs)

internal fun AssetSplitEntity.toDomain() = Split(date.toDate(), BigDecimal(numerator), BigDecimal(denominator))

internal fun ExchangeRateEntity.toDomain() = ExchangeRate(date.toDate(), BigDecimal.valueOf(rateMicros, 6), source)

/**
 * Builds [PortfolioData] from rows. Flows and valuations whose asset isn't among [assets] are left out
 * rather than failing: they can only belong to an asset being deleted or created.
 */
internal fun portfolioData(
    assets: List<AssetEntity>,
    flows: List<AssetFlowEntity>,
    valuations: List<AssetValuationEntity>,
    categories: List<AssetCategoryEntity>,
    prices: List<AssetPriceEntity>,
    splits: List<AssetSplitEntity>,
): PortfolioData {
    val domainAssets = assets.map { it.toDomain() }
    val currency = domainAssets.associate { it.id to it.currency }
    return PortfolioData(
        assets = domainAssets,
        flows = flows.filter { it.assetId in currency }.groupBy { it.assetId }.mapValues { (id, list) -> list.map { it.toDomain(currency.getValue(id)) } },
        valuations = valuations.filter { it.assetId in currency }.groupBy { it.assetId }.mapValues { (id, list) -> list.map { it.toDomain(currency.getValue(id)) } },
        categories = categories.map { it.toDomain() },
        market = marketData(prices, splits),
    )
}

private fun marketData(prices: List<AssetPriceEntity>, splits: List<AssetSplitEntity>): MarketData {
    val pricesBySymbol = prices.groupBy { it.symbol }
    val splitsBySymbol = splits.groupBy { it.symbol }
    return MarketData(
        (pricesBySymbol.keys + splitsBySymbol.keys).associateWith { symbol ->
            SymbolHistory(pricesBySymbol[symbol].orEmpty().map { it.toDomain() }, splitsBySymbol[symbol].orEmpty().map { it.toDomain() })
        },
    )
}
