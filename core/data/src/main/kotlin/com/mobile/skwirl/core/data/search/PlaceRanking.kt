package com.mobile.skwirl.core.data.search

import com.mobile.skwirl.core.domain.place.Coordinates
import com.mobile.skwirl.core.domain.place.Place
import java.text.Normalizer
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

private const val EXACT_NAME = 5.0
private const val NAME_STARTS_WITH_WORD = 4.0
private const val NAME_STARTS_WITH_TEXT = 2.0
private const val PROXIMITY_WEIGHT = 2.0
private const val PROXIMITY_SCALE_KM = 200.0
private const val PREFERRED_COUNTRY = 1.0
private const val UNKNOWN_POPULATION = 100L
private const val EARTH_RADIUS_KM = 6_371.0

/** Populated places, except historical (`H`), abandoned (`Q`), destroyed (`W`) ones and former capitals (`CH`). */
private val NOT_POPULATED = setOf("PPLH", "PPLQ", "PPLW", "PPLCH")

/** Administrative divisions, except historical ones (`ADM1H`…). */
private val ADMINISTRATIVE = Regex("ADM[1-5]|ADMD")

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/**
 * Orders the provider's candidates the way map apps do, since Open-Meteo ranks fuzzy matches by population alone and
 * has no proximity parameter: for "Vrh" it lists mountains in Serbia before the village on Krk.
 *
 * 1. Only settlements are kept: populated places (`PPL*`), settlements (`STLMT`) and administrative divisions
 *    (`ADM1`…`ADM5`, `ADMD`). Mountains, peaks, passes, airports, islands and parks are dropped, and so are places that
 *    no longer exist. An entry without a feature code is kept.
 * 2. Each place gets a score, the sum of:
 *    - how well its name matches the [query], ignoring case and accents: exact [EXACT_NAME], the name starts with
 *      the query as a whole word [NAME_STARTS_WITH_WORD] ("Biograd na Moru"), starts with it
 *      [NAME_STARTS_WITH_TEXT] ("Biogradac"), otherwise 0 (the provider matched another name);
 *    - one point per order of magnitude of population, so a town outranks a hamlet of the same name. Unknown counts as
 *      [UNKNOWN_POPULATION]: GeoNames leaves it empty for most villages;
 *    - when [near] is known, up to [PROXIMITY_WEIGHT] points, halving about every 140 km: on the doorstep it is worth
 *      a hundredfold population, beyond ~1000 km nothing. A nearby village can beat a distant town, not a capital
 *      ("Rim" stays Rome, not the hamlet near Vrbovsko);
 *    - [PREFERRED_COUNTRY] when the place is in [preferredCountry] (the device region), a tie-break worth a tenfold
 *      population.
 *
 *    The weights were chosen against recorded responses (core/data test fixtures): from Zagreb, "Biograd" puts
 *    Biograd na Moru (5601 people) above the exact-name Bosnian hamlet, and "Vrh" puts the three Croatian villages
 *    first. Equal scores keep the provider order.
 * 3. Same-name places in the same region and country get their second administrative level ("Dane, Wisconsin"). Rows
 *    that would still read the same are one entry recorded twice or places nobody could tell apart (the two
 *    "Zagrebiny, Kirov Oblast"); only the best-ranked one is kept.
 * 4. At most [limit] places are returned.
 */
internal fun rankPlaces(
    candidates: List<GeocodedPlace>,
    query: String,
    near: Coordinates?,
    preferredCountry: String?,
    limit: Int,
): List<Place> {
    val folded = fold(query)
    return candidates
        .filter { it.isSettlement() }
        .map { it to score(it, folded, near, preferredCountry) }
        .sortedByDescending { (_, score) -> score }
        .map { (candidate, _) -> candidate }
        .labelled()
        .distinctBy { Triple(it.name, it.region, it.country) }
        .take(limit)
}

private fun GeocodedPlace.isSettlement(): Boolean {
    val code = featureCode ?: return true
    return (code.startsWith("PPL") && code !in NOT_POPULATED) || code == "STLMT" || ADMINISTRATIVE.matches(code)
}

private fun score(
    candidate: GeocodedPlace,
    foldedQuery: String,
    near: Coordinates?,
    preferredCountry: String?,
): Double {
    val name = fold(candidate.place.name)
    val match =
        when {
            name == foldedQuery -> EXACT_NAME
            name.startsWith(foldedQuery) && !name[foldedQuery.length].isLetterOrDigit() -> NAME_STARTS_WITH_WORD
            name.startsWith(foldedQuery) -> NAME_STARTS_WITH_TEXT
            else -> 0.0
        }
    val population = log10((candidate.population ?: UNKNOWN_POPULATION).coerceAtLeast(0L) + 1.0)
    val proximity = near?.let { PROXIMITY_WEIGHT * exp(-distanceKm(it, candidate.place.coordinates) / PROXIMITY_SCALE_KM) } ?: 0.0
    val country =
        if (preferredCountry != null &&
            preferredCountry.equals(candidate.countryCode, ignoreCase = true)
        ) {
            PREFERRED_COUNTRY
        } else {
            0.0
        }
    return match + population + proximity + country
}

/** Lower case without accents, so "sibenik" matches "Šibenik" and "dakovo" matches "Đakovo". */
private fun fold(text: String): String =
    Normalizer
        .normalize(text.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .replace('đ', 'd')

/** Great-circle (haversine) distance. */
private fun distanceKm(
    a: Coordinates,
    b: Coordinates,
): Double {
    val halfLatitude = Math.toRadians(b.latitude - a.latitude) / 2
    val halfLongitude = Math.toRadians(b.longitude - a.longitude) / 2
    val h =
        sin(halfLatitude) * sin(halfLatitude) +
            cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(halfLongitude) * sin(halfLongitude)
    return 2 * EARTH_RADIUS_KM * asin(sqrt(h.coerceAtMost(1.0)))
}

/** Places that would read the same (name, region, country) get the second administrative level in their region. */
private fun List<GeocodedPlace>.labelled(): List<Place> {
    val labels = groupingBy { Triple(it.place.name, it.place.region, it.place.country) }.eachCount()
    return map { candidate ->
        val place = candidate.place
        val admin2 = candidate.admin2
        if (admin2 == null || labels.getValue(Triple(place.name, place.region, place.country)) == 1) {
            place
        } else {
            place.copy(region = listOfNotNull(admin2, place.region).distinct().joinToString(", "))
        }
    }
}
