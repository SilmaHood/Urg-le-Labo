package com.example.data

data class LabParameter(
    val name: String,
    val value: Double,
    val unit: String,
    val minRef: Double,
    val maxRef: Double,
    val criticalMin: Double? = null,
    val criticalMax: Double? = null
)

object ParameterJsonHelper {
    fun toJson(list: List<LabParameter>): String {
        val sb = StringBuilder()
        sb.append("[")
        for (i in list.indices) {
            val p = list[i]
            sb.append("{")
            sb.append("\"name\":\"${p.name}\",")
            sb.append("\"value\":${p.value},")
            sb.append("\"unit\":\"${p.unit}\",")
            sb.append("\"minRef\":${p.minRef},")
            sb.append("\"maxRef\":${p.maxRef}")
            p.criticalMin?.let { sb.append(",\"criticalMin\":$it") }
            p.criticalMax?.let { sb.append(",\"criticalMax\":$it") }
            sb.append("}")
            if (i < list.size - 1) sb.append(",")
        }
        sb.append("]")
        return sb.toString()
    }

    fun fromJson(json: String): List<LabParameter> {
        val list = mutableListOf<LabParameter>()
        try {
            val cleaned = json.trim().removePrefix("[").removeSuffix("]")
            if (cleaned.isEmpty()) return list
            
            // split by items
            val items = cleaned.split("},{", "}, {")
            for (item in items) {
                val cleanedItem = item.replace("{", "").replace("}", "")
                var name = ""
                var value = 0.0
                var unit = ""
                var minRef = 0.0
                var maxRef = 0.0
                var criticalMin: Double? = null
                var criticalMax: Double? = null
                
                val pairs = cleanedItem.split(",")
                for (pair in pairs) {
                    val parts = pair.split(":")
                    if (parts.size >= 2) {
                        val key = parts[0].trim().replace("\"", "")
                        val rawValue = parts.drop(1).joinToString(":").trim().replace("\"", "")
                        when (key) {
                            "name" -> name = rawValue
                            "value" -> value = rawValue.toDoubleOrNull() ?: 0.0
                            "unit" -> unit = rawValue
                            "minRef" -> minRef = rawValue.toDoubleOrNull() ?: 0.0
                            "maxRef" -> maxRef = rawValue.toDoubleOrNull() ?: 0.0
                            "criticalMin" -> criticalMin = rawValue.toDoubleOrNull()
                            "criticalMax" -> criticalMax = rawValue.toDoubleOrNull()
                        }
                    }
                }
                if (name.isNotEmpty()) {
                    list.add(LabParameter(name, value, unit, minRef, maxRef, criticalMin, criticalMax))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }
}
