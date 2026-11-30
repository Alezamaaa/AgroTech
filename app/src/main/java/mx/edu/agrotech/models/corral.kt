
package mx.edu.agrotech.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Corral(
    @SerialName("corral_id")
    val corralId: String,

    @SerialName("rancho_id")
    val ranchoId: String,

    val nombre: String,

    @SerialName("es_cuarentena")
    val esCuarentena: Boolean = false,

    val capacidad: Int? = null
)
