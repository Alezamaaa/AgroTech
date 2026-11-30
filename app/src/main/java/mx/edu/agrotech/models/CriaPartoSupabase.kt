
package mx.edu.agrotech

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CriaPartoSupabase(
    @SerialName("cria_parto_id")
    val criaPartoId: String,

    @SerialName("parto_id")
    val partoId: String,

    @SerialName("animal_id")
    val animalId: String? = null,

    val sexo: String? = null,

    @SerialName("peso_nacimiento_kg")
    val pesoNacimientoKg: Double? = null,

    @SerialName("nacio_viva")
    val nacioViva: Boolean = true,

    val observaciones: String? = null,

    @SerialName("foto_url")
    val fotoUrl: String? = null
)
