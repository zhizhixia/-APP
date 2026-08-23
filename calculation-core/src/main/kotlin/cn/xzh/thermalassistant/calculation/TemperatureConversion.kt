package cn.xzh.thermalassistant.calculation

sealed interface ConversionResult<out T> {
    data class Success<T>(val value: T) : ConversionResult<T>

    data class OutOfRange(
        val minimum: Double,
        val maximum: Double,
    ) : ConversionResult<Nothing>

    data class Ambiguous(
        val candidates: List<Double>,
        val explanation: String,
    ) : ConversionResult<Nothing>

    data class InvalidInput(val explanation: String) : ConversionResult<Nothing>
}
