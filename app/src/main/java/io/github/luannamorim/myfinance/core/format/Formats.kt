package io.github.luannamorim.myfinance.core.format

import io.github.luannamorim.myfinance.domain.model.AppSettings
import io.github.luannamorim.myfinance.domain.model.RegionFormat
import java.util.Locale

/** Formatters in the user's regional format (it follows the display currency), provided to the UI through LocalFormats. */
data class Formats(val money: MoneyFormatter, val dates: DateFormats) {
    companion object {
        fun from(settings: AppSettings, locale: Locale = Locale.getDefault()) = of(settings.region, locale)

        fun of(region: RegionFormat, locale: Locale = Locale.getDefault()) =
            Formats(MoneyFormatter(region.numberFormat), DateFormats(region.dateFormat, locale))
    }
}
