package com.mobile.skwirl.core.domain.weather

/**
 * Temperature in degrees Celsius. Missing values must be represented as `null`, never `Celsius(0.0)`.
 */
@JvmInline
value class Celsius(
    val value: Double,
) : Comparable<Celsius> {
    init {
        require(value.isFinite()) { "Celsius value must be finite, was $value" }
    }

    override fun compareTo(other: Celsius): Int = value.compareTo(other.value)

    companion object {
        fun orNull(value: Double?): Celsius? = value?.takeIf { it.isFinite() }?.let(::Celsius)
    }
}

/**
 * Wind speed or gust speed in kilometres per hour (`>= 0.0`).
 */
@JvmInline
value class KmPerHour(
    val value: Double,
) : Comparable<KmPerHour> {
    init {
        require(value.isFinite() && value >= 0.0) { "KmPerHour value must be finite and >= 0, was $value" }
    }

    override fun compareTo(other: KmPerHour): Int = value.compareTo(other.value)

    companion object {
        fun orNull(value: Double?): KmPerHour? = value?.takeIf { it.isFinite() && it >= 0.0 }?.let(::KmPerHour)
    }
}

/**
 * Liquid precipitation depth (total precipitation or rain) in millimetres (`>= 0.0`).
 */
@JvmInline
value class Millimetres(
    val value: Double,
) : Comparable<Millimetres> {
    init {
        require(value.isFinite() && value >= 0.0) { "Millimetres value must be finite and >= 0, was $value" }
    }

    override fun compareTo(other: Millimetres): Int = value.compareTo(other.value)

    companion object {
        fun orNull(value: Double?): Millimetres? = value?.takeIf { it.isFinite() && it >= 0.0 }?.let(::Millimetres)
    }
}

/**
 * Snowfall depth in centimetres (`>= 0.0`), matching Open-Meteo snowfall units (SPEC §5.1).
 */
@JvmInline
value class Centimetres(
    val value: Double,
) : Comparable<Centimetres> {
    init {
        require(value.isFinite() && value >= 0.0) { "Centimetres value must be finite and >= 0, was $value" }
    }

    override fun compareTo(other: Centimetres): Int = value.compareTo(other.value)

    companion object {
        fun orNull(value: Double?): Centimetres? = value?.takeIf { it.isFinite() && it >= 0.0 }?.let(::Centimetres)
    }
}

/**
 * Horizontal visibility distance in metres (`>= 0.0`).
 */
@JvmInline
value class Metres(
    val value: Double,
) : Comparable<Metres> {
    init {
        require(value.isFinite() && value >= 0.0) { "Metres value must be finite and >= 0, was $value" }
    }

    override fun compareTo(other: Metres): Int = value.compareTo(other.value)

    companion object {
        fun orNull(value: Double?): Metres? = value?.takeIf { it.isFinite() && it >= 0.0 }?.let(::Metres)
    }
}

/**
 * Whole-number percentage in `0..100` (e.g. relative humidity or precipitation probability).
 */
@JvmInline
value class Percent(
    val value: Int,
) : Comparable<Percent> {
    init {
        require(value in MIN_PERCENT..MAX_PERCENT) {
            "Percent value must be in $MIN_PERCENT..$MAX_PERCENT, was $value"
        }
    }

    override fun compareTo(other: Percent): Int = value.compareTo(other.value)

    companion object {
        const val MIN_PERCENT: Int = 0
        const val MAX_PERCENT: Int = 100

        fun orNull(value: Int?): Percent? = value?.takeIf { it in MIN_PERCENT..MAX_PERCENT }?.let(::Percent)
    }
}
