package mx.edu.agrotech.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.auth.auth
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import mx.edu.agrotech.config.SupabaseClientProvider
import mx.edu.agrotech.models.AnimalSupabase
import mx.edu.agrotech.models.Raza
import mx.edu.agrotech.models.PesajeSupabase
import io.github.jan.supabase.postgrest.query.Order
import mx.edu.agrotech.models.Corral
import mx.edu.agrotech.PartoSupabase
import mx.edu.agrotech.CriaPartoSupabase
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class NuevoAnimal(
    @SerialName("rancho_id")
    val ranchoId: String,

    val arete: String,
    val siniiga: String? = null,

    @SerialName("registro_genealogico")
    val registroGenealogico: String? = null,

    val sexo: String,

    @SerialName("raza_id")
    val razaId: Long? = null,

    @SerialName("fecha_nacimiento")
    val fechaNacimiento: String? = null,

    @SerialName("madre_id")
    val madreId: String? = null,

    @SerialName("padre_id")
    val padreId: String? = null,

    @SerialName("madre_externa_descripcion")
    val madreExternaDescripcion: String? = null,

    @SerialName("padre_externo_descripcion")
    val padreExternoDescripcion: String? = null,

    @SerialName("padre_desconocido")
    val padreDesconocido: Boolean = false,

    @SerialName("corral_id")
    val corralId: String? = null,

    val estado: String = "vivo",

    @SerialName("motivo_ingreso")
    val motivoIngreso: String = "nacimiento",

    @SerialName("fecha_ingreso")
    val fechaIngreso: String,

    val observaciones: String? = null,

    @SerialName("creado_por")
    val creadoPor: String? = null
)


@Serializable
data class NuevoPesaje(
    @SerialName("animal_id")
    val animalId: String,

    @SerialName("rancho_id")
    val ranchoId: String,

    val fecha: String,

    @SerialName("peso_kg")
    val pesoKg: Double,

    val observaciones: String? = null,

    @SerialName("registrado_por")
    val registradoPor: String
)
@Serializable
data class NuevoParto(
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

    @SerialName("registrado_por")
    val registradoPor: String
)

@Serializable
data class NuevaCriaParto(
    val arete: String? = null,
    val sexo: String? = null,

    @SerialName("raza_id")
    val razaId: Long? = null,

    @SerialName("peso_nacimiento_kg")
    val pesoNacimientoKg: Double? = null,

    @SerialName("nacio_viva")
    val nacioViva: Boolean = true,

    val observaciones: String? = null,

    @SerialName("foto_url")
    val fotoUrl: String? = null
)

@Serializable
data class ActualizarAnimal(
    val arete: String,
    val siniiga: String? = null,

    @SerialName("registro_genealogico")
    val registroGenealogico: String? = null,

    val sexo: String,

    @SerialName("raza_id")
    val razaId: Long? = null,

    @SerialName("fecha_nacimiento")
    val fechaNacimiento: String? = null,

    @SerialName("madre_id")
    val madreId: String? = null,

    @SerialName("padre_id")
    val padreId: String? = null,

    @SerialName("madre_externa_descripcion")
    val madreExternaDescripcion: String? = null,

    @SerialName("padre_externo_descripcion")
    val padreExternoDescripcion: String? = null,

    @SerialName("padre_desconocido")
    val padreDesconocido: Boolean = false,

    @SerialName("corral_id")
    val corralId: String? = null,

    val estado: String,

    @SerialName("motivo_ingreso")
    val motivoIngreso: String,

    @SerialName("fecha_baja")
    val fechaBaja: String? = null,

    @SerialName("causa_baja")
    val causaBaja: String? = null,

    val observaciones: String? = null,

    @SerialName("foto_url")
    val fotoUrl: String? = null
)
class AnimalRepository {

    private val client = SupabaseClientProvider.client

    // Consultar animales de un rancho
    suspend fun obtenerAnimales(ranchoId: String): List<AnimalSupabase> {
        return client.from("animales")
            .select {
                filter {
                    eq("rancho_id", ranchoId)
                }
            }
            .decodeList<AnimalSupabase>()
    }

    // Consultar catálogo de razas
    suspend fun obtenerRazas(): List<Raza> {
        return client.from("razas")
            .select()
            .decodeList<Raza>()
    }

    // Registrar un animal

    suspend fun registrarAnimal(
        ranchoId: String,
        arete: String,
        sexo: String,
        siniiga: String? = null,
        razaId: Long? = null,
        fechaNacimiento: String? = null,
        observaciones: String? = null,

        // Identificación genealógica
        registroGenealogico: String? = null,

        // Progenitores
        madreId: String? = null,
        padreId: String? = null,
        madreExternaDescripcion: String? = null,
        padreExternoDescripcion: String? = null,
        padreDesconocido: Boolean = false,

        // Ubicación
        corralId: String? = null,

        // Información del ingreso
        estado: String = "vivo",
        motivoIngreso: String = "nacimiento",
        fechaIngreso: String = java.time.LocalDate.now().toString()
    ) {
        require(arete.isNotBlank()) {
            "El arete es obligatorio."
        }

        require(sexo == "H" || sexo == "M") {
            "El sexo debe ser H o M."
        }

        require(estado.isNotBlank()) {
            "El estado del animal es obligatorio."
        }

        require(motivoIngreso.isNotBlank()) {
            "El motivo de ingreso es obligatorio."
        }

        require(fechaIngreso.isNotBlank()) {
            "La fecha de ingreso es obligatoria."
        }

        val usuarioId = client.auth.currentUserOrNull()?.id
            ?: throw Exception("No hay una sesión activa.")

        val nuevoAnimal = NuevoAnimal(
            ranchoId = ranchoId,
            arete = arete.trim(),
            sexo = sexo,
            siniiga = siniiga?.trim()?.takeIf { it.isNotEmpty() },
            registroGenealogico = registroGenealogico
                ?.trim()
                ?.takeIf { it.isNotEmpty() },
            razaId = razaId,
            fechaNacimiento = fechaNacimiento,
            madreId = madreId,
            padreId = padreId,
            madreExternaDescripcion = madreExternaDescripcion
                ?.trim()
                ?.takeIf { it.isNotEmpty() },
            padreExternoDescripcion = padreExternoDescripcion
                ?.trim()
                ?.takeIf { it.isNotEmpty() },
            padreDesconocido = padreDesconocido,
            corralId = corralId,
            estado = estado,
            motivoIngreso = motivoIngreso,
            fechaIngreso = fechaIngreso,
            observaciones = observaciones
                ?.trim()
                ?.takeIf { it.isNotEmpty() },
            creadoPor = usuarioId
        )

        client.from("animales").insert(nuevoAnimal)
    }

    suspend fun actualizarAnimal(
        animal: AnimalSupabase,
        arete: String,
        siniiga: String?,
        registroGenealogico: String?,
        sexo: String,
        razaId: Long?,
        fechaNacimiento: String?,
        madreId: String?,
        padreId: String?,
        madreExternaDescripcion: String?,
        padreExternoDescripcion: String?,
        padreDesconocido: Boolean,
        corralId: String?,
        estado: String,
        motivoIngreso: String,
        fechaBaja: String?,
        causaBaja: String?,
        observaciones: String?,
        fotoUrl: String?
    ) {
        require(arete.isNotBlank()) {
            "El arete es obligatorio."
        }

        require(sexo == "H" || sexo == "M") {
            "El sexo debe ser H o M."
        }

        val estadosPermitidos = setOf(
            "vivo",
            "muerto",
            "vendido",
            "desechado",
            "prestado",
            "transferido",
            "extraviado",
            "cuarentena"
        )

        require(estado in estadosPermitidos) {
            "El estado seleccionado no es válido."
        }


// Estados que no permiten ninguna modificación.
        val estadosBloqueados = setOf(
            "muerto",
            "fallecido",
            "vendido",
            "desechado"
        )

        if (animal.estado.trim().lowercase() in estadosBloqueados) {

            require(estado.equals(animal.estado, ignoreCase = true)) {
                "No puedes modificar un animal dado de baja."
            }

            require(arete.trim() == animal.arete) {
                "No puedes modificar el arete."
            }

            require(siniiga == animal.siniiga) {
                "No puedes modificar el SINIIGA."
            }

            require(registroGenealogico == animal.registroGenealogico) {
                "No puedes modificar el registro genealógico."
            }

            require(sexo == animal.sexo && razaId == animal.razaId) {
                "No puedes modificar el sexo ni la raza."
            }

            require(fechaNacimiento == animal.fechaNacimiento) {
                "No puedes modificar la fecha de nacimiento."
            }

            require(
                madreId == animal.madreId &&
                        padreId == animal.padreId &&
                        madreExternaDescripcion == animal.madreExternaDescripcion &&
                        padreExternoDescripcion == animal.padreExternoDescripcion &&
                        padreDesconocido == animal.padreDesconocido
            ) {
                "No puedes modificar la genealogía."
            }

            require(corralId == animal.corralId) {
                "No puedes modificar el corral."
            }

            require(motivoIngreso == animal.motivoIngreso) {
                "No puedes modificar el motivo de ingreso."
            }

            require(fechaBaja == animal.fechaBaja) {
                "No puedes modificar la fecha de baja."
            }

            require(causaBaja == animal.causaBaja) {
                "No puedes modificar la causa de baja."
            }

            require(observaciones == animal.observaciones) {
                "No puedes modificar las observaciones."
            }

            require(fotoUrl == animal.fotoUrl) {
                "No puedes modificar la fotografía."
            }
        }

        val requiereBaja = estado in setOf(
            "muerto",
            "vendido",
            "desechado"
        )

        require(!requiereBaja || !fechaBaja.isNullOrBlank()) {
            "Debes indicar la fecha de baja."
        }

        require(!requiereBaja || !causaBaja.isNullOrBlank()) {
            "Debes indicar la causa de baja."
        }

        val datos = ActualizarAnimal(
            arete = arete.trim(),
            siniiga = siniiga?.trim()?.ifBlank { null },
            registroGenealogico = registroGenealogico
                ?.trim()?.ifBlank { null },
            sexo = sexo,
            razaId = razaId,
            fechaNacimiento = fechaNacimiento,
            madreId = madreId,
            padreId = padreId,
            madreExternaDescripcion = madreExternaDescripcion
                ?.trim()?.ifBlank { null },
            padreExternoDescripcion = padreExternoDescripcion
                ?.trim()?.ifBlank { null },
            padreDesconocido = padreDesconocido,
            corralId = corralId,
            estado = estado,
            motivoIngreso = motivoIngreso,
            fechaBaja = if (requiereBaja) fechaBaja else null,
            causaBaja = if (requiereBaja) causaBaja else null,
            observaciones = observaciones?.trim()?.ifBlank { null },
            fotoUrl = fotoUrl?.trim()?.ifBlank { null }
        )

        client.from("animales").update(datos) {
            filter {
                eq("animal_id", animal.animalId)
                eq("rancho_id", animal.ranchoId)
            }
        }
    }


    // Consultar historial de pesajes de un animal
    suspend fun obtenerPesajes(animalId: String): List<PesajeSupabase> {
        return client.from("pesajes")
            .select {
                filter {
                    eq("animal_id", animalId)
                }
                order("fecha", Order.DESCENDING)
            }
            .decodeList<PesajeSupabase>()
    }

    // Consultar todos los pesajes de un rancho
    suspend fun obtenerPesajesRancho(
        ranchoId: String
    ): List<PesajeSupabase> {
        return client.from("pesajes")
            .select {
                filter {
                    eq("rancho_id", ranchoId)
                }
                order("fecha", Order.ASCENDING)
            }
            .decodeList<PesajeSupabase>()
    }
    // Registrar un nuevo pesaje
    suspend fun registrarPesaje(
        animalId: String,
        ranchoId: String,
        fecha: String,
        pesoKg: Double,
        observaciones: String? = null
    ) {
        require(pesoKg > 0) {
            "El peso debe ser mayor que cero."
        }

        val usuarioId = client.auth.currentUserOrNull()?.id
            ?: throw Exception("No hay una sesión activa.")

        val nuevoPesaje = NuevoPesaje(
            animalId = animalId,
            ranchoId = ranchoId,
            fecha = fecha,
            pesoKg = pesoKg,
            observaciones = observaciones,
            registradoPor = usuarioId
        )

        client.from("pesajes").insert(nuevoPesaje)
    }

    suspend fun registrarParto(
        ranchoId: String,
        madreId: String,
        sementalId: String? = null,
        fechaParto: String,
        criasNacidas: Int,
        criasMuertasNacer: Int = 0,
        observaciones: String? = null
    ): PartoSupabase {

        require(criasNacidas >= 1) {
            "Debe existir al menos una cría nacida."
        }

        require(criasMuertasNacer in 0..criasNacidas) {
            "La cantidad de crías muertas no es válida."
        }

        val usuarioId = client.auth.currentUserOrNull()?.id
            ?: throw Exception("No hay una sesión activa.")

        val nuevoParto = NuevoParto(
            ranchoId = ranchoId,
            madreId = madreId,
            sementalId = sementalId,
            fechaParto = fechaParto,
            criasNacidas = criasNacidas,
            criasMuertasNacer = criasMuertasNacer,
            observaciones = observaciones,
            registradoPor = usuarioId
        )

        return client.from("partos")
            .insert(nuevoParto) {
                select()
            }
            .decodeSingle<PartoSupabase>()
    }

    suspend fun registrarCriaParto(
        partoId: String,
        animalId: String? = null,
        sexo: String? = null,
        pesoNacimientoKg: Double? = null,
        nacioViva: Boolean = true,
        observaciones: String? = null
    ): CriaPartoSupabase {

        require(sexo == null || sexo == "H" || sexo == "M") {
            "El sexo debe ser H o M."
        }

        require(pesoNacimientoKg == null || pesoNacimientoKg > 0) {
            "El peso debe ser mayor que cero."
        }

        val nuevaCria = NuevaCriaParto(
            arete = null,
            sexo = sexo,
            pesoNacimientoKg = pesoNacimientoKg,
            nacioViva = nacioViva,
            observaciones = observaciones
        )

        return client.from("crias_parto")
            .insert(nuevaCria) {
                select()
            }
            .decodeSingle<CriaPartoSupabase>()
    }

    suspend fun obtenerPartos(
        ranchoId: String
    ): List<PartoSupabase> {

        return client.from("partos")
            .select {
                filter {
                    eq("rancho_id", ranchoId)
                }

                order("fecha_parto", Order.DESCENDING)
            }
            .decodeList<PartoSupabase>()
    }

    suspend fun existeArete(
        ranchoId: String,
        arete: String
    ): Boolean {

        val animales = client.from("animales")
            .select {
                filter {
                    eq("rancho_id", ranchoId)
                    eq("arete", arete.trim())
                }
            }
            .decodeList<AnimalSupabase>()

        return animales.isNotEmpty()
    }

    suspend fun registrarCriaComoAnimal(
        ranchoId: String,
        arete: String,
        sexo: String,
        fechaNacimiento: String,
        madreId: String,
        padreId: String?,
        corralId: String? = null,
        pesoNacimientoKg: Double? = null,
        observaciones: String? = null
    ): String {

        require(arete.isNotBlank()) {
            "El arete de la cría es obligatorio."
        }

        require(sexo == "H" || sexo == "M") {
            "El sexo debe ser H o M."
        }

        require(!existeArete(ranchoId, arete)) {
            "Ya existe un animal con ese arete."
        }

        registrarAnimal(
            ranchoId = ranchoId,
            arete = arete,
            sexo = sexo,
            fechaNacimiento = fechaNacimiento,
            observaciones = observaciones,
            madreId = madreId,
            padreId = padreId,
            padreDesconocido = padreId == null,
            corralId = corralId,
            estado = "vivo",
            motivoIngreso = "nacimiento",
            fechaIngreso = fechaNacimiento
        )

        // Recuperar el animal recién registrado
        val animalRegistrado = client.from("animales")
            .select {
                filter {
                    eq("rancho_id", ranchoId)
                    eq("arete", arete.trim())
                }
            }
            .decodeList<AnimalSupabase>()
            .firstOrNull()
            ?: throw Exception("No se pudo recuperar la ficha de la cría.")

        return animalRegistrado.animalId
    }


    suspend fun registrarPartoCompleto(
        ranchoId: String,
        madreId: String,
        sementalId: String?,
        fechaParto: String,
        observaciones: String?,
        crias: List<NuevaCriaParto>
    ): String {

        require(crias.isNotEmpty()) {
            "Debe registrar al menos una cría."
        }

        crias.forEachIndexed { index, cria ->

            if (cria.nacioViva) {
                require(!cria.arete.isNullOrBlank()) {
                    "La cría ${index + 1} necesita un arete."
                }

                require(cria.sexo == "H" || cria.sexo == "M") {
                    "Selecciona el sexo de la cría ${index + 1}."
                }
            }

            require(
                cria.sexo == null ||
                        cria.sexo == "" ||
                        cria.sexo == "H" ||
                        cria.sexo == "M"
            ) {
                "El sexo de la cría ${index + 1} no es válido."
            }

            require(
                cria.pesoNacimientoKg == null ||
                        cria.pesoNacimientoKg > 0
            ) {
                "El peso de la cría ${index + 1} debe ser mayor que cero."
            }
        }

        val jsonCrias = buildJsonArray {
            crias.forEach { cria ->

                add(
                    buildJsonObject {
                        put("arete", cria.arete?.trim() ?: "")

                        put("sexo", cria.sexo ?: "")

                        put(
                            "raza_id",
                            cria.razaId?.let { JsonPrimitive(it) } ?: JsonNull
                        )

                        put(
                            "peso_nacimiento_kg",
                            cria.pesoNacimientoKg?.let {
                                JsonPrimitive(it)
                            } ?: JsonNull
                        )

                        put("nacio_viva", cria.nacioViva)

                        put("observaciones", cria.observaciones ?: "")
                    }
                )
            }
        }

        val parametros = buildJsonObject {
            put("p_rancho_id", ranchoId)
            put("p_madre_id", madreId)

            put(
                "p_semental_id",
                sementalId?.let { JsonPrimitive(it) } ?: JsonNull
            )

            put("p_fecha_parto", fechaParto)
            put("p_observaciones", observaciones ?: "")
            put("p_crias", jsonCrias)
        }

        return client.postgrest
            .rpc("registrar_parto_completo", parametros)
            .decodeAs<String>()
    }

    suspend fun obtenerCorrales(ranchoId: String): List<Corral> {
        return client.from("corrales")
            .select {
                filter {
                    eq("rancho_id", ranchoId)
                }
            }
            .decodeList<Corral>()
    }

}


