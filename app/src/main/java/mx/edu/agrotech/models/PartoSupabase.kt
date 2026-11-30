
package mx.edu.agrotech

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PartoSupabase(
    @SerialName("parto_id")
    val partoId: String,

    @SerialName("rancho_id")
    val ranchoId: String,

    @SerialName("madre_id")
    val madreId: String,

    @SerialName("semental_id")
    val sementalId: String? = null,

    @SerialName("fecha_parto")
    val fechaParto: String,

    @SerialName("crias_nacidas")
    val criasNacidas: Int,

    @SerialName("crias_muertas_nacer")
    val criasMuertasNacer: Int = 0,

    val observaciones: String? = null,

    @SerialName("evidencia_url")
    val evidenciaUrl: String? = null,

    @SerialName("registrado_por")
    val registradoPor: String? = null,

    @SerialName("autorizado_por")
    val autorizadoPor: String? = null,

    @SerialName("creado_en")
    val creadoEn: String? = null
)
