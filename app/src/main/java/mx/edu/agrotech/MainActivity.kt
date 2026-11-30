package mx.edu.agrotech

import android.app.Activity
import android.app.DatePickerDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.*
import mx.edu.agrotech.data.*
import mx.edu.agrotech.ui.LineIcon
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import android.app.AlertDialog
import android.content.Intent
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import mx.edu.agrotech.config.SupabaseClientProvider
import android.util.Log
import mx.edu.agrotech.data.SupabaseRepository
import mx.edu.agrotech.models.AnimalSupabase
import mx.edu.agrotech.models.Raza
import mx.edu.agrotech.models.PesajeSupabase
import mx.edu.agrotech.models.Rancho
import mx.edu.agrotech.models.Corral

/** Interfaz nativa Android en Kotlin. Los módulos de datos no dependen de esta Activity. */
class MainActivity : Activity() {
    private val repo get() = (application as DemoApplication).repository
    private val authScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main
    )
    private val forest = Color.rgb(22, 75, 50)
    private val paper = Color.rgb(245, 247, 241)
    private val ink = Color.rgb(25, 55, 41)
    private val muted = Color.rgb(89, 108, 94)
    private val line = Color.rgb(219, 228, 216)
    private val leaf = Color.rgb(223, 237, 204)
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var nav: LinearLayout
    private lateinit var headerRancho: TextView
    private val stack = mutableListOf<String>()
    private var route = "home"
    private var ranchoRegistrado = false
    private var cargandoDatos = true
    private var nombreRancho = ""
    private var ranchoIdActual = ""

    private var rolActual = ""
    private val animalRepository = AnimalRepository()
    private var animalesSupabase: List<AnimalSupabase> = emptyList()
    private var ranchosAsociacion: List<Rancho> = emptyList()
    private var razasSupabase: List<Raza> = emptyList()
    private var birth: LocalDate? = null
    private var weightDate = LocalDate.now()
    private var pesajesSupabase: List<PesajeSupabase> = emptyList()
    private var pesajesCargadosPara: String? = null
    private var pesajesRanchoSupabase: List<PesajeSupabase> = emptyList()
    // Filtros globales del dashboard
    private var filtroEstado = "Todos"
    private var filtroSexo = "Todos"
    private var filtroRaza: Long? = null
    private var filtroPeriodo = "Todo el tiempo"
    private var corralesSupabase = emptyList<Corral>()
    private val displayDate =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-MX"))
    private var draft = Bundle()

    private val supabaseScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        route = savedInstanceState?.getString("route") ?: "home"
        stack.addAll(savedInstanceState?.getStringArrayList("stack") ?: emptyList())
        draft = savedInstanceState?.getBundle("draft") ?: Bundle()
        birth = savedInstanceState?.getString("birth")?.let(LocalDate::parse)
        weightDate =
            savedInstanceState?.getString("weightDate")?.let(LocalDate::parse) ?: LocalDate.now()

        buildShell()
        render()

        probarConsultaSupabase()
    }

    private fun buildShell() {
        root = column().apply { setBackgroundColor(paper) }
        setContentView(root)
        // Aplica barras del sistema y teclado en Android moderno, incluido edge-to-edge.
        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val system =
                    insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val keyboard = insets.getInsets(WindowInsets.Type.ime())
                view.setPadding(
                    system.left,
                    system.top,
                    system.right,
                    maxOf(system.bottom, keyboard.bottom)
                )
                nav.visibility =
                    if (insets.isVisible(WindowInsets.Type.ime())) View.GONE else View.VISIBLE
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(
                    insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight, insets.systemWindowInsetBottom
                )
            }
            insets
        }
        val header = column().apply {
            setPadding(
                dp(24),
                dp(18),
                dp(24),
                dp(19)
            ); setBackgroundColor(forest)
        }
        val brand = row()
        brand.addView(
            LineIcon(this, "sprout", Color.WHITE),
            LinearLayout.LayoutParams(dp(22), dp(22))
        )
        brand.addView(text("OVINAPP", 12, Color.WHITE, true).apply {
            letterSpacing = .16f; setPadding(dp(10), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))

        val settingsButton = row().apply {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setPadding(dp(10), dp(6), dp(4), dp(6))

            addView(
                LineIcon(this@MainActivity, "settings", Color.WHITE),
                LinearLayout.LayoutParams(dp(24), dp(24))
            )

            contentDescription = "Configuración"

            setOnClickListener {
                navigate("settings", true)
            }
        }

        brand.addView(settingsButton)
        header.addView(brand)
        headerRancho = text(nombreRancho.ifBlank { "OvinApp" }, 25, Color.WHITE, true).apply {
            setPadding(0, dp(12), 0, 0)
        }
        header.addView(headerRancho)
        header.addView(text("Ganadería ovina", 14, leaf))
        header.addView(text("Gestión de ganadería ovina", 11, Color.WHITE).apply {
            setPadding(0, dp(12), 0, 0)
        })
        root.addView(header)
        scroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false }
        content = column().apply { setPadding(dp(22), dp(22), dp(22), dp(24)) }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        nav =
            row().apply { setPadding(dp(6), dp(8), dp(6), dp(8)); setBackgroundColor(Color.WHITE) }
        root.addView(
            View(this).apply { setBackgroundColor(line) },
            LinearLayout.LayoutParams(-1, dp(1))
        )
        root.addView(nav)
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage("¿Estás seguro de que deseas cerrar tu sesión?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cerrar sesión") { _, _ ->
                logout()
            }
            .show()
    }

    private fun logout() {
        authScope.launch {
            try {
                SupabaseClientProvider.client.auth.signOut()

                val intent = Intent(
                    this@MainActivity,
                    LoginActivity::class.java
                ).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
                }

                startActivity(intent)
                finish()

            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    e.localizedMessage ?: "No se pudo cerrar la sesión.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun render() {
        content.removeAllViews()
        if (cargandoDatos) {
            title("OvinApp", "Cargando información...")
            return
        }

        if (rolActual == "ganadero" && !ranchoRegistrado) {
            registrarRanchoScreen()
            nav.visibility = View.GONE
            return
        }


        if (rolActual == "asociacion") {
            nav.visibility = View.GONE

            when {
                route == "settings" -> settings()

                route == "account_settings" -> accountSettings()

                route.startsWith("association_ranch:") -> {
                    val ranchoId = route.substringAfter(":")

                    val rancho = ranchosAsociacion.find {
                        it.ranchoId == ranchoId
                    }

                    if (rancho != null) {
                        detalleRanchoAsociacion(rancho)
                    } else {
                        title(
                            "Rancho no encontrado",
                            "No se pudo recuperar la información del rancho."
                        )

                        secondary("Volver al panel") {
                            route = "home"
                            render()
                        }
                    }
                }

                else -> {
                    route = "home"
                    panelAsociacion()
                }
            }

            return
        }


        if (rolActual != "ganadero") {
            nav.visibility = View.GONE
            title("Acceso no disponible", "Tu cuenta no tiene un rol reconocido para esta pantalla.")
            action("Cerrar sesión", "Salir de OvinApp", "logout") {
                confirmLogout()
            }
            return
        }

        nav.visibility = View.VISIBLE
        when {
            route == "home" -> home()
            route == "settings" -> settings()
            route == "account_settings" -> accountSettings()
            route == "ranch_settings" -> ranchSettings()
            route == "add" -> addAnimal()
            route == "partos" -> registroPartos()
            route == "inventory" -> inventory()
            route == "metrics" -> metrics()
            route.startsWith("detail:") -> detail(route.substringAfter(':'))
            route.startsWith("animal:") -> detailSupabase(route.substringAfter(':'))
            route.startsWith("edit_animal:") -> editAnimalSupabase(route.substringAfter(':'))
            route.startsWith("weights:") -> weights(route.substringAfter(':'))
            else -> {
                route = "home"
                home()
            }
        }
        bottomNav()
        scroll.post { scroll.scrollTo(0, 0) }
    }

    private fun navigate(next: String, topLevel: Boolean = false) {
        hideKeyboard()
        captureDraft()
        if (topLevel) stack.clear() else if (next != route) stack += route
        route = next
        render()
    }

    private fun home() {
        title("Tu rancho, a la mano", "¿Qué quieres hacer hoy?")
        action("Agregar", "Animales y nuevos pesajes", "plus") { navigate("add", true) }
        action(
            "Reproducción",
            "Registrar partos y controlar las crías",
            "home"
        ) {
            navigate("partos", true)
        }
        action("Consultar", "Inventario y ficha de cada animal", "search") {
            navigate(
                "inventory",
                true
            )
        }
        action("Métricas", "Un vistazo al rebaño", "chart") { navigate("metrics", true) }
        note("Primera etapa: ficha individual e historial de pesos. Los cambios se conservan durante esta sesión de la app.")
    }


    private fun registroPartos() {
        title(
            "Registro de partos",
            "Registra el nacimiento de una o varias crías."
        )

        val hembras = animalesSupabase.filter {
            it.sexo == "H" && it.estado.equals("vivo", true)
        }

        val machos = animalesSupabase.filter {
            it.sexo == "M" && it.estado.equals("vivo", true)
        }

        if (hembras.isEmpty()) {
            note("No hay hembras vivas registradas en este rancho.")
            bottomBackButton()
            return
        }

        section("Datos del parto")

        label("Madre *")
        val madreSpinner = picker(
            hembras.map { "Arete ${it.arete}" },
            View.generateViewId(),
            0
        )

        label("Semental (opcional)")
        val sementalSpinner = picker(
            listOf("Sin especificar") +
                    machos.map { "Arete ${it.arete}" },
            View.generateViewId(),
            0
        )

        var fechaParto = LocalDate.now()

        label("Fecha del parto *")
        val fechaButton = secondary(
            fechaParto.format(displayDate)
        ) {}

        fechaButton.setOnClickListener {
            chooseDate(fechaParto, null) { seleccionada ->
                fechaParto = seleccionada
                fechaButton.text = seleccionada.format(displayDate)
            }
        }

        val observaciones = field(
            "Observaciones del parto",
            "Información adicional (opcional)",
            View.generateViewId(),
            "",
            300
        )

        section("Crías nacidas")

        val formularios = mutableListOf<
                Triple<EditText, Spinner, EditText>
                >()
        val razasDeCrias = mutableListOf<Spinner>()

        val opcionesRazaCria = listOf("Seleccionar raza") +
                razasSupabase.map { it.nombre }
        val estados = mutableListOf<CheckBox>()
        val contenedorCrias = column()

        content.addView(contenedorCrias)

        fun agregarCria() {
            val numero = formularios.size + 1

            val tarjeta = column().apply {
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setBackgroundColor(Color.WHITE)
            }

            tarjeta.addView(
                text("Cría $numero", 17, ink, true)
            )

            val arete = EditText(this).apply {
                hint = "Arete de la cría"
                inputType = InputType.TYPE_CLASS_TEXT
                setSingleLine(true)
            }

            tarjeta.addView(arete)

            tarjeta.addView(
                text("Raza de la cría", 14, ink, true)
            )

            val razaSpinner = Spinner(this).apply {
                adapter = ArrayAdapter(
                    this@MainActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    opcionesRazaCria
                )
            }

            tarjeta.addView(razaSpinner)

            val madreSeleccionada = hembras.getOrNull(
                madreSpinner.selectedItemPosition
            )

            val razaMadre = madreSeleccionada?.razaId

            val posicionRazaMadre = razasSupabase.indexOfFirst {
                it.razaId == razaMadre
            }

            razaSpinner.setSelection(
                if (posicionRazaMadre >= 0) posicionRazaMadre + 1 else 0
            )

            razasDeCrias.add(razaSpinner)

            val sexo = Spinner(this).apply {
                adapter = ArrayAdapter(
                    this@MainActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    listOf("Seleccionar sexo", "Hembra", "Macho")
                )
            }

            tarjeta.addView(
                text("Sexo", 14, ink, true)
            )
            tarjeta.addView(sexo)

            val peso = EditText(this).apply {
                hint = "Peso al nacimiento en kg (opcional)"
                inputType =
                    InputType.TYPE_CLASS_NUMBER or
                            InputType.TYPE_NUMBER_FLAG_DECIMAL
                setSingleLine(true)
            }

            tarjeta.addView(peso)

            val viva = CheckBox(this).apply {
                text = "Nació viva"
                isChecked = true
            }

            tarjeta.addView(viva)

            viva.setOnCheckedChangeListener { _, marcada ->
                arete.isEnabled = marcada
                sexo.isEnabled = marcada
                razaSpinner.isEnabled = marcada

                if (!marcada) {
                    arete.text.clear()
                    sexo.setSelection(0)
                    razaSpinner.setSelection(0)
                }
            }

            contenedorCrias.addView(
                tarjeta,
                LinearLayout.LayoutParams(
                    -1,
                    -2
                ).apply {
                    bottomMargin = dp(12)
                }
            )

            formularios.add(
                Triple(arete, sexo, peso)
            )
            estados.add(viva)
        }

        agregarCria()

        secondary("Agregar otra cría") {
            agregarCria()
        }

        val error = errorText()

        primary("Guardar parto") {
            if (ranchoIdActual.isBlank()) {
                showError(error, "No se encontró el rancho.")
                return@primary
            }

            val madre = hembras.getOrNull(
                madreSpinner.selectedItemPosition
            )

            if (madre == null) {
                showError(error, "Selecciona la madre.")
                return@primary
            }

            val crias = mutableListOf<NuevaCriaParto>()

            for (i in formularios.indices) {
                val (arete, sexo, peso) = formularios[i]
                val razaSeleccionada = razasSupabase.getOrNull(
                    razasDeCrias[i].selectedItemPosition - 1
                )
                val viva = estados[i].isChecked

                val sexoValor = when (sexo.selectedItemPosition) {
                    1 -> "H"
                    2 -> "M"
                    else -> null
                }

                val pesoValor = peso.text.toString()
                    .trim()
                    .replace(",", ".")
                    .takeIf { it.isNotEmpty() }
                    ?.toDoubleOrNull()

                if (viva && arete.text.toString().isBlank()) {
                    showError(error, "La cría ${i + 1} necesita un arete.")
                    return@primary
                }

                if (viva && sexoValor == null) {
                    showError(error, "Selecciona el sexo de la cría ${i + 1}.")
                    return@primary
                }

                if (peso.text.toString().isNotBlank() &&
                    (pesoValor == null || pesoValor <= 0)
                ) {
                    showError(error, "El peso de la cría ${i + 1} no es válido.")
                    return@primary
                }

                crias.add(
                    NuevaCriaParto(
                        arete = arete.text.toString()
                            .trim().takeIf { it.isNotBlank() },
                        sexo = sexoValor,
                        pesoNacimientoKg = pesoValor,
                        nacioViva = viva,
                        razaId = razaSeleccionada?.razaId
                    )
                )
            }

            val semental = machos.getOrNull(
                sementalSpinner.selectedItemPosition - 1
            )?.animalId

            primaryGuardarParto@ run {
                supabaseScope.launch {
                    try {
                        animalRepository.registrarPartoCompleto(
                            ranchoId = ranchoIdActual,
                            madreId = madre.animalId,
                            sementalId = semental,
                            fechaParto = fechaParto.toString(),
                            observaciones = observaciones.text.toString()
                                .trim().ifBlank { null },
                            crias = crias
                        )

                        animalesSupabase =
                            animalRepository.obtenerAnimales(ranchoIdActual)

                        Toast.makeText(
                            this@MainActivity,
                            "Parto registrado correctamente.",
                            Toast.LENGTH_LONG
                        ).show()

                        navigate("home", true)

                    } catch (e: Exception) {
                        showError(
                            error,
                            e.message ?: "No se pudo registrar el parto."
                        )
                    }
                }
            }
        }

        bottomBackButton()
    }


    private fun panelAsociacion() {
        title("Panel de asociación", "Resumen y supervisión de ranchos")

        // Indicadores generales
        section("Resumen general")

        val indicadores = column().apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.WHITE, 14, line)
        }
        content.addView(indicadores)

        fun agregarIndicador(etiqueta: String, cantidad: String) {
            val fila = row().apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(8), dp(4), dp(8))
            }
            fila.addView(
                text(etiqueta, 13, muted),
                LinearLayout.LayoutParams(0, -2, 1f)
            )
            fila.addView(text(cantidad, 17, forest, true))
            indicadores.addView(fila)
        }

        agregarIndicador("Ranchos registrados", ranchosAsociacion.size.toString())

        val estadisticas = column()
        content.addView(estadisticas)

        note("Cargando estadísticas generales...")

        supabaseScope.launch {
            try {
                val todosLosAnimales = ranchosAsociacion.flatMap { rancho ->
                    animalRepository.obtenerAnimales(rancho.ranchoId)
                }

                if (route != "home" || rolActual != "asociacion") {
                    return@launch
                }

                val vivos = todosLosAnimales.count {
                    it.estado.equals("vivo", true)
                }
                val muertos = todosLosAnimales.count {
                    it.estado.equals("muerto", true)
                }
                val hembras = todosLosAnimales.count {
                    it.sexo.equals("H", true) ||
                            it.sexo.equals("hembra", true)
                }
                val machos = todosLosAnimales.count {
                    it.sexo.equals("M", true) ||
                            it.sexo.equals("macho", true)
                }

                estadisticas.removeAllViews()

                val fila1 = row()
                val fila2 = row()

                fun tarjetaIndicador(
                    contenedor: LinearLayout,
                    etiqueta: String,
                    cantidad: Int
                ) {
                    val tarjeta = column().apply {
                        background = rounded(Color.WHITE, 12, line)
                        setPadding(dp(12), dp(12), dp(12), dp(12))
                    }
                    tarjeta.addView(text(cantidad.toString(), 23, forest, true))
                    tarjeta.addView(text(etiqueta, 11, muted))

                    contenedor.addView(
                        tarjeta,
                        LinearLayout.LayoutParams(0, -2, 1f).apply {
                            marginEnd = dp(6)
                            bottomMargin = dp(6)
                        }
                    )
                }

                tarjetaIndicador(fila1, "Animales", todosLosAnimales.size)
                tarjetaIndicador(fila1, "Vivos", vivos)
                tarjetaIndicador(fila2, "Muertos", muertos)
                tarjetaIndicador(fila2, "Hembras", hembras)
                tarjetaIndicador(fila2, "Machos", machos)

                estadisticas.addView(fila1)
                estadisticas.addView(fila2)

            } catch (e: Exception) {
                Log.e("OVINAPP_ASOCIACION", "Error al cargar resumen", e)
                if (route == "home" && rolActual == "asociacion") {
                    estadisticas.removeAllViews()
                    estadisticas.addView(
                        text("No fue posible cargar las estadísticas.", 12, muted)
                    )
                }
            }
        }

        // Buscador y filtros de ranchos
        section("Ranchos registrados")

        val buscador = EditText(this).apply {
            hint = "Buscar por nombre o ubicación..."
            textSize = 14f
            setSingleLine(true)
            setTextColor(ink)
            setHintTextColor(muted)
            background = rounded(Color.WHITE, 10, line)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        content.addView(
            buscador,
            LinearLayout.LayoutParams(-1, -2)
        )

        label("Estado del rancho")
        val filtroRancho = picker(
            listOf("Todos", "Activos", "Inactivos"),
            View.generateViewId(),
            0
        )

        val resultados = column()
        content.addView(resultados)

        val contador = text("", 12, muted)
        content.addView(contador)

        fun actualizarRanchos() {
            resultados.removeAllViews()

            val consulta = buscador.text.toString().trim()
                .lowercase(Locale.ROOT)

            val estadoSeleccionado = filtroRancho.selectedItem.toString()

            val filtrados = ranchosAsociacion.filter { rancho ->
                val ubicacion = listOfNotNull(
                    rancho.localidad,
                    rancho.municipio,
                    rancho.estado
                ).joinToString(" ").lowercase(Locale.ROOT)

                val coincideTexto =
                    consulta.isBlank() ||
                            rancho.nombre.lowercase(Locale.ROOT).contains(consulta) ||
                            ubicacion.contains(consulta)

                val coincideEstado = when (estadoSeleccionado) {
                    "Activos" -> rancho.activo
                    "Inactivos" -> !rancho.activo
                    else -> true
                }

                coincideTexto && coincideEstado
            }

            contador.text = "${filtrados.size} de ${ranchosAsociacion.size} ranchos"

            if (filtrados.isEmpty()) {
                resultados.addView(
                    text("No se encontraron ranchos con esos filtros.", 13, muted)
                        .apply { setPadding(0, dp(16), 0, dp(16)) }
                )
                return
            }

            filtrados.forEach { rancho ->
                val ubicacion = listOfNotNull(
                    rancho.localidad,
                    rancho.municipio,
                    rancho.estado
                ).filter { it.isNotBlank() }.joinToString(", ")

                val tarjeta = row().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    background = rounded(Color.WHITE, 14, line)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        route = "association_ranch:${rancho.ranchoId}"
                        render()
                    }
                }

                tarjeta.addView(
                    LineIcon(this, "home", forest).apply {
                        background = rounded(leaf, 12)
                        setPadding(dp(10), dp(10), dp(10), dp(10))
                    },
                    LinearLayout.LayoutParams(dp(44), dp(44))
                )

                val datos = column().apply {
                    setPadding(dp(12), 0, dp(6), 0)
                    addView(text(rancho.nombre, 15, ink, true))
                    addView(
                        text(
                            ubicacion.ifBlank { "Ubicación no disponible" },
                            11,
                            muted
                        )
                    )
                    addView(
                        text(
                            if (rancho.activo) "Activo" else "Inactivo",
                            11,
                            if (rancho.activo) forest else muted,
                            true
                        ).apply { setPadding(0, dp(4), 0, 0) }
                    )
                }

                tarjeta.addView(datos, LinearLayout.LayoutParams(0, -2, 1f))
                tarjeta.addView(LineIcon(this, "arrow", forest),
                    LinearLayout.LayoutParams(dp(18), dp(22))
                )

                resultados.addView(
                    tarjeta,
                    LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = dp(7)
                        bottomMargin = dp(5)
                    }
                )
            }
        }

        buscador.addTextChangedListener(
            object : android.text.TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?, start: Int, count: Int, after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?, start: Int, before: Int, count: Int
                ) {
                    actualizarRanchos()
                }

                override fun afterTextChanged(s: android.text.Editable?) {}
            }
        )

        filtroRancho.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    actualizarRanchos()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

        actualizarRanchos()
    }



    private fun rowInfo(etiqueta: String, valor: String) {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(10))
            gravity = Gravity.CENTER_VERTICAL
        }

        fila.addView(
            text(etiqueta, 14, muted),
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        fila.addView(text(valor, 14, forest, true))
        content.addView(fila)
    }


    private fun detalleRanchoAsociacion(rancho: Rancho) {
        title(rancho.nombre, "Panel de consulta del rancho")

        // Información general compacta
        section("Información del rancho")

        val infoRancho = column().apply {
            background = rounded(Color.WHITE, 12, line)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }

        fun datoRancho(etiqueta: String, dato: String) {
            val fila = row().apply {
                setPadding(0, dp(6), 0, dp(6))
            }
            fila.addView(
                text(etiqueta, 12, muted),
                LinearLayout.LayoutParams(0, -2, 1f)
            )
            fila.addView(text(dato, 12, ink, true))
            infoRancho.addView(fila)
        }

        datoRancho("Localidad", rancho.localidad ?: "No registrada")
        datoRancho("Municipio", rancho.municipio ?: "No registrado")
        datoRancho("Estado", rancho.estado ?: "No registrado")
        datoRancho("Situación", if (rancho.activo) "Activo" else "Inactivo")

        content.addView(infoRancho)

        // Contenedores que se llenan al consultar Supabase
        section("Resumen del ganado")

        val resumen = column()
        content.addView(resumen)

        section("Inventario de animales")

        val filtros = column()
        content.addView(filtros)

        val contador = text("Cargando animales...", 12, muted)
        content.addView(contador)

        val resultados = column()
        content.addView(resultados)

// El botón queda después del contenedor del inventario.
        secondary("Volver al panel") {
            route = "home"
            render()
        }

        supabaseScope.launch {
            try {
                val animales = animalRepository.obtenerAnimales(rancho.ranchoId)
                val razas = animalRepository.obtenerRazas()

                if (route != "association_ranch:${rancho.ranchoId}") {
                    return@launch
                }

                resumen.removeAllViews()

                val vivos = animales.count {
                    it.estado.equals("vivo", true)
                }
                val muertos = animales.count {
                    it.estado.equals("muerto", true)
                }
                val hembras = animales.count {
                    it.sexo.equals("H", true) ||
                            it.sexo.equals("hembra", true)
                }
                val machos = animales.count {
                    it.sexo.equals("M", true) ||
                            it.sexo.equals("macho", true)
                }

                val fila1 = row()
                val fila2 = row()

                fun agregarTarjeta(
                    contenedor: LinearLayout,
                    nombre: String,
                    cantidad: Int
                ) {
                    val tarjeta = column().apply {
                        background = rounded(Color.WHITE, 12, line)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                    }

                    tarjeta.addView(text(cantidad.toString(), 21, forest, true))
                    tarjeta.addView(text(nombre, 11, muted))

                    contenedor.addView(
                        tarjeta,
                        LinearLayout.LayoutParams(0, -2, 1f).apply {
                            marginEnd = dp(6)
                            bottomMargin = dp(6)
                        }
                    )
                }

                agregarTarjeta(fila1, "Total", animales.size)
                agregarTarjeta(fila1, "Vivos", vivos)
                agregarTarjeta(fila1, "Muertos", muertos)

                agregarTarjeta(fila2, "Hembras", hembras)
                agregarTarjeta(fila2, "Machos", machos)

                resumen.addView(fila1)
                resumen.addView(fila2)

                if (animales.isEmpty()) {
                    contador.text = "0 animales registrados"
                    resultados.addView(
                        text(
                            "Este rancho todavía no tiene animales registrados.",
                            13,
                            muted
                        ).apply {
                            setPadding(0, dp(16), 0, dp(16))
                        }
                    )
                    return@launch
                }

                // Buscador
                val buscador = EditText(this@MainActivity).apply {
                    hint = "Buscar por arete..."
                    textSize = 14f
                    setSingleLine(true)
                    setTextColor(ink)
                    setHintTextColor(muted)
                    background = rounded(Color.WHITE, 10, line)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }

                filtros.addView(buscador)


// Filtros
                val estados = listOf("Todos") +
                        animales.map { it.estado }
                            .distinctBy { it.lowercase() }

                val sexos = listOf("Todos", "Hembras", "Machos")

                val opcionesRaza = listOf("Todas") +
                        razas.map { it.nombre }.distinct()

                // Crea Spinners sin agregarlos automáticamente a content.
                fun crearSpinner(opciones: List<String>): Spinner {
                    return Spinner(this@MainActivity).apply {
                        adapter = ArrayAdapter(
                            this@MainActivity,
                            android.R.layout.simple_spinner_dropdown_item,
                            opciones
                        )
                        backgroundTintList = ColorStateList.valueOf(forest)
                        minimumHeight = dp(50)
                    }
                }

                filtros.addView(text("Estado", 12, muted))
                val estadoSpinner = crearSpinner(estados)
                filtros.addView(estadoSpinner)

                filtros.addView(text("Sexo", 12, muted))
                val sexoSpinner = crearSpinner(sexos)
                filtros.addView(sexoSpinner)

                filtros.addView(text("Raza", 12, muted))
                val razaSpinner = crearSpinner(opcionesRaza)
                filtros.addView(razaSpinner)


                fun actualizarResultados() {
                    resultados.removeAllViews()

                    val busqueda = buscador.text.toString()
                        .trim()
                        .lowercase(Locale.ROOT)

                    val estadoElegido = estadoSpinner.selectedItem.toString()
                    val sexoElegido = sexoSpinner.selectedItem.toString()
                    val razaElegida = razaSpinner.selectedItem.toString()

                    val filtrados = animales.filter { animal ->

                        val razaAnimal = razas.find {
                            it.razaId == animal.razaId
                        }?.nombre ?: "No especificada"

                        val coincideBusqueda =
                            busqueda.isBlank() ||
                                    animal.arete.lowercase(Locale.ROOT)
                                        .contains(busqueda)

                        val coincideEstado =
                            estadoElegido == "Todos" ||
                                    animal.estado.equals(estadoElegido, true)

                        val coincideSexo = when (sexoElegido) {
                            "Hembras" -> animal.sexo.equals("H", true) ||
                                    animal.sexo.equals("hembra", true)

                            "Machos" -> animal.sexo.equals("M", true) ||
                                    animal.sexo.equals("macho", true)

                            else -> true
                        }

                        val coincideRaza =
                            razaElegida == "Todas" ||
                                    razaAnimal.equals(razaElegida, true)

                        coincideBusqueda &&
                                coincideEstado &&
                                coincideSexo &&
                                coincideRaza
                    }

                    contador.text = "${filtrados.size} de ${animales.size} animales"

                    if (filtrados.isEmpty()) {
                        resultados.addView(
                            text(
                                "No hay animales que coincidan con los filtros.",
                                13,
                                muted
                            ).apply {
                                setPadding(0, dp(16), 0, dp(16))
                            }
                        )
                        return
                    }

                    filtrados.forEach { animal ->

                        val razaAnimal = razas.find {
                            it.razaId == animal.razaId
                        }?.nombre ?: "No especificada"

                        val sexoAnimal = when (animal.sexo.uppercase()) {
                            "H" -> "Hembra"
                            "M" -> "Macho"
                            else -> animal.sexo
                        }

                        val tarjeta = column().apply {
                            background = rounded(Color.WHITE, 12, line)
                            setPadding(dp(14), dp(12), dp(14), dp(12))
                            isClickable = true
                            isFocusable = true

                            setOnClickListener {
                                AlertDialog.Builder(this@MainActivity)
                                    .setTitle("Arete ${animal.arete}")
                                    .setMessage(
                                        "Sexo: $sexoAnimal\n" +
                                                "Raza: $razaAnimal\n" +
                                                "Estado: ${animal.estado}\n\n" +
                                                "Consultando historial de pesajes..."
                                    )
                                    .setPositiveButton("Cerrar", null)
                                    .show()

                                supabaseScope.launch {
                                    try {
                                        val pesajes =
                                            animalRepository.obtenerPesajes(animal.animalId)

                                        if (route != "association_ranch:${rancho.ranchoId}") {
                                            return@launch
                                        }

                                        val historial = if (pesajes.isEmpty()) {
                                            "Todavía no hay pesajes registrados."
                                        } else {
                                            pesajes.joinToString("\n\n") { pesaje ->
                                                "${pesaje.fecha}: ${pesaje.pesoKg} kg" +
                                                        (if (pesaje.observaciones.isNullOrBlank()) {
                                                            ""
                                                        } else {
                                                            "\n${pesaje.observaciones}"
                                                        })
                                            }
                                        }

                                        AlertDialog.Builder(this@MainActivity)
                                            .setTitle("Historial · Arete ${animal.arete}")
                                            .setMessage(historial)
                                            .setPositiveButton("Cerrar", null)
                                            .show()

                                    } catch (e: Exception) {
                                        Log.e(
                                            "OVINAPP_ASOCIACION",
                                            "Error al consultar pesajes",
                                            e
                                        )
                                        Toast.makeText(
                                            this@MainActivity,
                                            "No fue posible consultar los pesajes.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        }

                        tarjeta.addView(
                            text("Arete ${animal.arete}", 15, ink, true)
                        )

                        tarjeta.addView(
                            text(
                                "$razaAnimal · $sexoAnimal",
                                12,
                                muted
                            ).apply {
                                setPadding(0, dp(4), 0, dp(4))
                            }
                        )

                        tarjeta.addView(
                            text(
                                animal.estado.replaceFirstChar { it.uppercase() } +
                                        "  ·  Consultar ficha ›",
                                11,
                                forest,
                                true
                            )
                        )

                        resultados.addView(
                            tarjeta,
                            LinearLayout.LayoutParams(-1, -2).apply {
                                topMargin = dp(6)
                                bottomMargin = dp(5)
                            }
                        )
                    }
                }

                buscador.addTextChangedListener(
                    object : android.text.TextWatcher {
                        override fun beforeTextChanged(
                            s: CharSequence?,
                            start: Int,
                            count: Int,
                            after: Int
                        ) {}

                        override fun onTextChanged(
                            s: CharSequence?,
                            start: Int,
                            before: Int,
                            count: Int
                        ) {
                            actualizarResultados()
                        }

                        override fun afterTextChanged(
                            s: android.text.Editable?
                        ) {}
                    }
                )

                val listener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(
                        parent: AdapterView<*>?,
                        view: View?,
                        position: Int,
                        id: Long
                    ) {
                        actualizarResultados()
                    }

                    override fun onNothingSelected(parent: AdapterView<*>?) {}
                }

                estadoSpinner.onItemSelectedListener = listener
                sexoSpinner.onItemSelectedListener = listener
                razaSpinner.onItemSelectedListener = listener

                actualizarResultados()

            } catch (e: Exception) {
                Log.e(
                    "OVINAPP_ASOCIACION",
                    "Error al consultar información del rancho",
                    e
                )

                if (route == "association_ranch:${rancho.ranchoId}") {
                    contador.text = "No se pudo cargar la información."
                }
            }
        }
    }



    private fun inventory() {
        title("Inventario", "${animalesSupabase.size} animales registrados")

        if (animalesSupabase.isEmpty()) {
            note("Todavía no hay animales registrados en tu rancho.")
        } else {
            section("Buscar animales")

            val buscador = EditText(this).apply {
                hint = "Buscar por arete, SINIIGA o registro..."
                textSize = 14f
                setTextColor(ink)
                setHintTextColor(muted)
                setSingleLine(true)
                inputType = android.text.InputType.TYPE_CLASS_TEXT
                background = rounded(Color.WHITE, 10, line)
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }

            content.addView(
                buscador,
                LinearLayout.LayoutParams(-1, -2)
            )

            val estados = listOf(
                "Todos los estados",
                "Vivo",
                "Muerto",
                "Vendido",
                "Desechado",
                "Prestado",
                "Transferido",
                "Extraviado",
                "Cuarentena"
            )

            val sexos = listOf(
                "Ambos sexos",
                "Hembra",
                "Macho"
            )

            val razas = listOf("Todas las razas") +
                    razasSupabase.map { it.nombre }

            label("Filtrar por estado")
            val estadoSpinner = picker(
                estados,
                View.generateViewId(),
                0
            )

            label("Filtrar por sexo")
            val sexoSpinner = picker(
                sexos,
                View.generateViewId(),
                0
            )

            label("Filtrar por raza")
            val razaSpinner = picker(
                razas,
                View.generateViewId(),
                0
            )

            val contador = text("Cargando animales...", 12, muted)
            content.addView(contador)

            val resultados = column()
            content.addView(resultados)

// El botón queda después del contenedor del inventario.
            secondary("Volver al panel") {
                route = "home"
                render()
            }

            fun actualizarResultados() {
                resultados.removeAllViews()

                val busqueda = buscador.text.toString().trim()
                    .lowercase(Locale.ROOT)

                val estadoSeleccionado =
                    estadoSpinner.selectedItem.toString()

                val sexoSeleccionado =
                    sexoSpinner.selectedItem.toString()

                val razaSeleccionada =
                    razaSpinner.selectedItem.toString()

                val filtrados = animalesSupabase.filter { animal ->

                    val razaAnimal = razasSupabase.find {
                        it.razaId == animal.razaId
                    }?.nombre ?: "No especificada"

                    val coincideBusqueda =
                        busqueda.isBlank() ||
                                animal.arete.lowercase(Locale.ROOT).contains(busqueda) ||
                                animal.siniiga.orEmpty().lowercase(Locale.ROOT).contains(busqueda) ||
                                animal.registroGenealogico.orEmpty()
                                    .lowercase(Locale.ROOT).contains(busqueda)

                    val coincideEstado =
                        estadoSeleccionado == "Todos los estados" ||
                                animal.estado.equals(estadoSeleccionado, true)

                    val coincideSexo = when (sexoSeleccionado) {
                        "Hembra" -> animal.sexo.equals("H", true)
                        "Macho" -> animal.sexo.equals("M", true)
                        else -> true
                    }

                    val coincideRaza =
                        razaSeleccionada == "Todas las razas" ||
                                razaAnimal.equals(razaSeleccionada, true)

                    coincideBusqueda &&
                            coincideEstado &&
                            coincideSexo &&
                            coincideRaza
                }

                contador.text =
                    "${filtrados.size} de ${animalesSupabase.size} animales"

                if (filtrados.isEmpty()) {
                    resultados.addView(
                        text(
                            "No se encontraron animales con esos filtros.",
                            13,
                            muted
                        ).apply {
                            setPadding(0, dp(18), 0, dp(18))
                        }
                    )
                    return
                }

                filtrados.forEach { animal ->
                    val razaAnimal = razasSupabase.find {
                        it.razaId == animal.razaId
                    }?.nombre ?: "Raza no especificada"

                    val sexoAnimal = when (animal.sexo.uppercase()) {
                        "H" -> "Hembra"
                        "M" -> "Macho"
                        else -> "No especificado"
                    }

                    val estadoAnimal = animal.estado.lowercase()

                    val colorEstado = when (estadoAnimal) {
                        "vivo" -> Color.rgb(223, 237, 204)
                        "muerto" -> Color.rgb(255, 220, 220)
                        "vendido" -> Color.rgb(255, 237, 204)
                        "desechado" -> Color.rgb(235, 225, 225)
                        else -> Color.rgb(230, 235, 230)
                    }

                    val tarjeta = column().apply {
                        setPadding(dp(14), dp(13), dp(14), dp(13))
                        background = rounded(Color.WHITE, 14, line)
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            navigate("animal:${animal.animalId}")
                        }
                    }

                    tarjeta.addView(
                        text(
                            "Arete ${animal.arete}",
                            16,
                            ink,
                            true
                        )
                    )

                    tarjeta.addView(
                        text(
                            "$razaAnimal · $sexoAnimal",
                            12,
                            muted
                        ).apply {
                            setPadding(0, dp(4), 0, dp(8))
                        }
                    )

                    val etiquetaEstado = text(
                        estadoAnimal.replaceFirstChar { it.uppercase() },
                        11,
                        forest,
                        true
                    ).apply {
                        background = rounded(colorEstado, 8)
                        setPadding(dp(10), dp(5), dp(10), dp(5))
                    }

                    tarjeta.addView(
                        etiquetaEstado,
                        LinearLayout.LayoutParams(-2, -2)
                    )

                    tarjeta.addView(
                        text(
                            "Consultar ficha  ›",
                            11,
                            muted
                        ).apply {
                            setPadding(0, dp(8), 0, 0)
                        }
                    )

                    resultados.addView(
                        tarjeta,
                        LinearLayout.LayoutParams(-1, -2).apply {
                            topMargin = dp(7)
                            bottomMargin = dp(5)
                        }
                    )
                }
            }

            val actualizar = {
                actualizarResultados()
            }

            buscador.addTextChangedListener(
                object : android.text.TextWatcher {
                    override fun beforeTextChanged(
                        s: CharSequence?,
                        start: Int,
                        count: Int,
                        after: Int
                    ) {}

                    override fun onTextChanged(
                        s: CharSequence?,
                        start: Int,
                        before: Int,
                        count: Int
                    ) {
                        actualizar()
                    }

                    override fun afterTextChanged(
                        s: android.text.Editable?
                    ) {}
                }
            )

            val listener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    actualizar()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

            estadoSpinner.onItemSelectedListener = listener
            sexoSpinner.onItemSelectedListener = listener
            razaSpinner.onItemSelectedListener = listener

            actualizar()
        }

        primary("Agregar animal") {
            navigate("add")
        }

        bottomBackButton()
    }



    private fun detail(id: String) {
        val animal = repo.find(id) ?: return missingAnimal()
        title("Arete ${animal.id}", "${animal.breed} · ${animal.sex.label}")
        badge(animal.stage)
        value("Nacimiento", displayDate.format(animal.birth))
        value("Edad", "${ChronoUnit.DAYS.between(animal.birth, LocalDate.now())} días")
        value("Categoría", animal.category.label)
        value("Corral", animal.pen)
        value("SINIIGA / chip", animal.chip.ifEmpty { "Sin registrar" })
        value(
            "Último peso",
            animal.weights.lastOrNull()?.let { "${number(it.kg)} kg" } ?: "Sin registro")
        section("Familia")
        var familyFound = false
        listOf(
            "Madre" to animal.motherId,
            "Padre" to animal.fatherId
        ).forEach { (label, parentId) ->
            repo.find(parentId ?: "")?.let { parent ->
                familyFound = true
                link("$label · Arete ${parent.id}") { navigate("detail:${parent.id}") }
            }
        }
        repo.all().filter { it.motherId == id || it.fatherId == id }.forEach { child ->
            familyFound = true
            link("Cría · Arete ${child.id}") { navigate("detail:${child.id}") }
        }
        if (!familyFound) note("Sin parentescos registrados.")
        primary("Ver y registrar pesos") { navigate("weights:$id") }
        note("Sanidad, alimentación y reproducción se incorporarán en etapas posteriores.")
        bottomBackButton()
    }


    private fun detailSupabase(animalId: String) {
        val animal = animalesSupabase.find {
            it.animalId == animalId
        } ?: run {
            title("Animal no disponible", "No se encontró el registro en Supabase.")
            return
        }

        val raza = razasSupabase
            .find { it.razaId == animal.razaId }
            ?.nombre ?: "No especificada"

        val sexo = when (animal.sexo) {
            "H" -> "Hembra"
            "M" -> "Macho"
            else -> "No especificado"
        }

        title("Arete ${animal.arete}", "Ficha del animal")

        badge(animal.estado)

        val estadosBloqueados = setOf(
            "muerto",
            "fallecido",
            "vendido",
            "desechado"
        )

        val animalBloqueado = estadosBloqueados.contains(
            animal.estado.trim().lowercase()
        )

        if (rolActual == "ganadero" && !animalBloqueado) {
            primary("Editar ficha del animal") {
                navigate("edit_animal:${animal.animalId}")
            }
        } else if (animalBloqueado) {
            note(
                "Este animal está dado de baja. " +
                        "Su ficha se conserva únicamente para consulta histórica."
            )
        }

        val corral = corralesSupabase.find {
            it.corralId == animal.corralId
        }?.nombre ?: if (animal.corralId == null) {
            "Sin asignar"
        } else {
            "No disponible"
        }

        value("Identificador", animal.animalId)
        value("Arete", animal.arete)
        value("Sexo", sexo)
        value("Raza", raza)
        value("Corral", corral)
        value("SINIIGA", animal.siniiga ?: "Sin registrar")

        value(
            "Registro genealógico",
            animal.registroGenealogico ?: "Sin registrar"
        )
        section("Genealogía")

        val madre = animalesSupabase.find {
            it.animalId == animal.madreId
        }

        val padre = animalesSupabase.find {
            it.animalId == animal.padreId
        }

// Madre
        if (madre != null) {
            link("Madre\nArete ${madre.arete}") {
                navigate("animal:${madre.animalId}")
            }
        } else {
            value(
                "Madre",
                animal.madreExternaDescripcion ?: "Sin registrar"
            )
        }

// Padre
        if (padre != null) {
            link("Padre\nArete ${padre.arete}") {
                navigate("animal:${padre.animalId}")
            }
        } else {
            val descripcionPadre = when {
                animal.padreDesconocido -> "Desconocido"
                animal.padreExternoDescripcion != null ->
                    animal.padreExternoDescripcion
                else -> "Sin registrar"
            }

            value("Padre", descripcionPadre)
        }
        value(
            "Fecha de nacimiento",
            animal.fechaNacimiento ?: "Sin registrar"
        )
        value("Motivo de ingreso", animal.motivoIngreso)
        value(
            "Observaciones",
            animal.observaciones ?: "Sin observaciones"
        )
        section("Control de peso")
        note("PRUEBA: sección de pesajes visible")

        action(
            "Historial de pesajes",
            "Consultar y registrar pesos del animal",
            "chart"
        ) {
            weightDate = LocalDate.now()
            pesajesCargadosPara = null
            navigate("weights:${animal.animalId}", true)
        }
        section("Descendencia")

        val crias = animalesSupabase.filter {
            it.madreId == animal.animalId ||
                    it.padreId == animal.animalId
        }

        if (crias.isEmpty()) {
            note("Este animal todavía no tiene crías registradas.")
        } else {
            crias.forEach { cria ->
                val parentesco = when {
                    cria.madreId == animal.animalId -> "Madre"
                    else -> "Padre"
                }

                val razaCria = razasSupabase.find {
                    it.razaId == cria.razaId
                }?.nombre ?: "Raza no especificada"

                link(
                    "Arete ${cria.arete}\n$parentesco · $razaCria"
                ) {
                    navigate("animal:${cria.animalId}")
                }
            }
        }
        bottomBackButton()
    }


    private fun editAnimalSupabase(animalId: String) {
        val animal = animalesSupabase.find {
            it.animalId == animalId
        }

        if (animal == null) {
            title("Animal no disponible", "No se encontró el registro.")
            bottomBackButton()
            return
        }

        if (rolActual != "ganadero") {
            title("Acceso no disponible", "No tienes permisos para editar animales.")
            bottomBackButton()
            return
        }
        if (animal.estado.trim().lowercase() in setOf(
                "muerto",
                "fallecido",
                "vendido",
                "desechado"
            )
        ) {
            title(
                "Ficha de solo lectura",
                "Este animal está dado de baja y no se puede modificar."
            )
            bottomBackButton()
            return
        }

        val estadosBloqueados = setOf(
            "muerto",
            "fallecido",
            "vendido",
            "desechado"
        )

        val puedeEditar = animal.estado.trim().lowercase() !in estadosBloqueados

        title(
            "Editar animal",
            "Modifica la información de Arete ${animal.arete}."
        )
        if (!puedeEditar) {
            note("Animal dado de baja. Su ficha es únicamente de consulta.")
        }

        section("Identificación")

        val arete = field(
            "Arete interno *",
            "Número de arete",
            View.generateViewId(),
            animal.arete,
            30
        ).apply {
            isEnabled = puedeEditar
        }

        val siniiga = field(
            "SINIIGA",
            "Número SINIIGA",
            View.generateViewId(),
            animal.siniiga,
            50
        )

        val registro = field(
            "Registro genealógico",
            "Número de registro",
            View.generateViewId(),
            animal.registroGenealogico,
            50
        )

        label("Sexo")

        val sexoSpinner = picker(
            listOf("Hembra", "Macho"),
            View.generateViewId(),
            if (animal.sexo == "M") 1 else 0
        ).apply {
            isEnabled = puedeEditar
        }

        label("Raza")

        val opcionesRaza = listOf("Seleccionar raza") +
                razasSupabase.map { it.nombre }

        val razaSpinner = picker(
            opcionesRaza,
            View.generateViewId(),
            (razasSupabase.indexOfFirst {
                it.razaId == animal.razaId
            } + 1).coerceAtLeast(0)
        ).apply {
            isEnabled = puedeEditar
        }

        section("Nacimiento y ubicación")

        var fechaNacimiento = animal.fechaNacimiento
            ?.let {
                runCatching { LocalDate.parse(it) }.getOrNull()
            }

        label("Fecha de nacimiento")

        val fechaButton = secondary(
            fechaNacimiento?.format(displayDate) ?: "Seleccionar fecha"
        ) {}

        fechaButton.isEnabled = puedeEditar

        fechaButton.setOnClickListener {
            chooseDate(
                fechaNacimiento ?: LocalDate.now(),
                null
            ) { seleccionada ->
                fechaNacimiento = seleccionada
                fechaButton.text = seleccionada.format(displayDate)
            }
        }

        label("Corral")

        val opcionesCorral = listOf("Sin asignar") +
                corralesSupabase.map { it.nombre }

        val corralSpinner = picker(
            opcionesCorral,
            View.generateViewId(),
            (corralesSupabase.indexOfFirst {
                it.corralId == animal.corralId
            } + 1).coerceAtLeast(0)
        ).apply {
            isEnabled = puedeEditar
        }

        section("Genealogía")

        val madres = animalesSupabase.filter {
            it.animalId != animal.animalId &&
                    it.sexo.equals("H", true)
        }

        val padres = animalesSupabase.filter {
            it.animalId != animal.animalId &&
                    it.sexo.equals("M", true)
        }

        label("Madre")

        val madreSpinner = picker(
            listOf("Sin registrar") +
                    madres.map { "Arete ${it.arete}" },
            View.generateViewId(),
            (madres.indexOfFirst {
                it.animalId == animal.madreId
            } + 1).coerceAtLeast(0)
        ).apply {
            isEnabled = puedeEditar
        }

        val madreExterna = field(
            "Madre externa",
            "Descripción opcional",
            View.generateViewId(),
            animal.madreExternaDescripcion,
            100
        ).apply {
            isEnabled = puedeEditar
        }

        label("Padre")

        val padreSpinner = picker(
            listOf("Desconocido / sin registrar") +
                    padres.map { "Arete ${it.arete}" },
            View.generateViewId(),
            (padres.indexOfFirst {
                it.animalId == animal.padreId
            } + 1).coerceAtLeast(0)
        ).apply {
            isEnabled = puedeEditar
        }

        val padreExterno = field(
            "Padre externo",
            "Descripción opcional",
            View.generateViewId(),
            animal.padreExternoDescripcion,
            100
        ).apply {
            isEnabled = puedeEditar
        }

        section("Estado del animal")

        val estados = listOf(
            "vivo",
            "muerto",
            "vendido",
            "desechado",
            "prestado",
            "transferido",
            "extraviado",
            "cuarentena"
        )

        label("Estado actual")

        val estadoSpinner = picker(
            estados.map {
                it.replaceFirstChar { letra -> letra.uppercase() }
            },
            View.generateViewId(),
            estados.indexOf(animal.estado.lowercase()).coerceAtLeast(0)
        ).apply {
            isEnabled = puedeEditar
        }

        var fechaBaja = animal.fechaBaja
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        label("Fecha de baja")

        val fechaBajaButton = secondary(
            fechaBaja?.format(displayDate) ?: "Seleccionar fecha"
        ) {}

        fechaBajaButton.setOnClickListener {
            chooseDate(
                fechaBaja ?: LocalDate.now(),
                null
            ) { seleccionada ->
                fechaBaja = seleccionada
                fechaBajaButton.text = seleccionada.format(displayDate)
            }
        }

        val causaBaja = field(
            "Causa de baja",
            "Ej. Enfermedad, venta, accidente...",
            View.generateViewId(),
            animal.causaBaja,
            200
        )

        section("Observaciones")

        val observaciones = field(
            "Observaciones",
            "Información adicional",
            View.generateViewId(),
            animal.observaciones,
            300
        )

        val error = errorText()

        primary("Guardar cambios") {

            val nuevoArete = arete.text.toString().trim()
            val nuevoEstado = estados[estadoSpinner.selectedItemPosition]

            if (nuevoArete.isBlank()) {
                showError(error, "El arete es obligatorio.")
                return@primary
            }

            if (puedeEditar && razaSpinner.selectedItemPosition == 0) {
                showError(error, "Selecciona una raza.")
                return@primary
            }

            if (fechaNacimiento != null &&
                fechaNacimiento!!.isAfter(LocalDate.now())
            ) {
                showError(error, "La fecha de nacimiento no puede ser futura.")
                return@primary
            }

            if (!puedeEditar && !nuevoEstado.equals(animal.estado, ignoreCase = true)) {
                showError(
                    error,
                    "No puedes cambiar el estado de un animal dado de baja."
                )
                return@primary
            }

            val requiereBaja = nuevoEstado in listOf(
                "muerto",
                "vendido",
                "desechado"
            )

            if (requiereBaja && fechaBaja == null) {
                showError(error, "Selecciona la fecha de baja.")
                return@primary
            }

            if (requiereBaja && causaBaja.text.toString().isBlank()) {
                showError(error, "Escribe la causa de baja.")
                return@primary
            }

            val guardarCambios = {
                supabaseScope.launch {
                    try {
                        animalRepository.actualizarAnimal(
                            animal = animal,
                            arete = nuevoArete,
                            siniiga = siniiga.text.toString(),
                            registroGenealogico = registro.text.toString(),
                            sexo = if (sexoSpinner.selectedItemPosition == 0) "H" else "M",
                            razaId = if (puedeEditar) {
                                razasSupabase.getOrNull(
                                    razaSpinner.selectedItemPosition - 1
                                )?.razaId
                            } else {
                                animal.razaId
                            },
                            fechaNacimiento = fechaNacimiento?.toString(),
                            madreId = madres.getOrNull(
                                madreSpinner.selectedItemPosition - 1
                            )?.animalId,
                            padreId = padres.getOrNull(
                                padreSpinner.selectedItemPosition - 1
                            )?.animalId,
                            madreExternaDescripcion = madreExterna.text.toString(),
                            padreExternoDescripcion = padreExterno.text.toString(),
                            padreDesconocido = padreSpinner.selectedItemPosition == 0,
                            corralId = corralesSupabase.getOrNull(
                                corralSpinner.selectedItemPosition - 1
                            )?.corralId,
                            estado = nuevoEstado,
                            motivoIngreso = animal.motivoIngreso,
                            fechaBaja = fechaBaja?.toString(),
                            causaBaja = causaBaja.text.toString(),
                            observaciones = observaciones.text.toString(),
                            fotoUrl = animal.fotoUrl
                        )

                        animalesSupabase =
                            animalRepository.obtenerAnimales(ranchoIdActual)

                        Toast.makeText(
                            this@MainActivity,
                            "Ficha actualizada correctamente.",
                            Toast.LENGTH_LONG
                        ).show()

                        navigate("animal:${animal.animalId}", true)

                    } catch (e: Exception) {
                        Log.e("AGROTECH_EDITAR", "Error al actualizar animal", e)
                        showError(
                            error,
                            e.localizedMessage ?: "No se pudo actualizar el animal."
                        )
                    }
                }
            }

            if (puedeEditar && requiereBaja) {
                AlertDialog.Builder(this)
                    .setTitle("Confirmar baja del animal")
                    .setMessage(
                        "¿Estás seguro de cambiar el estado de este animal a ${nuevoEstado.uppercase()}? Esta acción quedará registrada."
                    )
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Confirmar") { _, _ ->
                        guardarCambios()
                    }
                    .show()
            } else {
                guardarCambios()
            }
        }

        bottomBackButton()
    }


    private fun addAnimal() {
        title("Agregar animal", "Registro de animales · Guardado en OvinApp")

        val arete = field(
            "Arete interno *",
            "Ej. 102",
            R.id.animal_arete,
            draft.getString("id", ""),
            30
        )

        label("Sexo")
        val sex = picker(
            listOf("Hembra", "Macho"),
            R.id.animal_sex,
            draft.getInt("sex")
        )

        label("Raza")
        val razas = razasSupabase
        val opcionesRaza = listOf("Seleccionar raza") + razas.map { it.nombre }

        val breed = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                opcionesRaza
            )
        }
        content.addView(breed)

        label("Corral")

        val opcionesCorral = listOf("Sin asignar") +
                corralesSupabase.map { corral ->
                    if (corral.esCuarentena) {
                        "${corral.nombre} (Cuarentena)"
                    } else {
                        corral.nombre
                    }
                }

        val corralSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                opcionesCorral
            )
        }

        content.addView(corralSpinner)

// REGISTRO GENEALÓGICO
        val registroGenealogico = field(
            "Registro genealógico (opcional)",
            "Número de registro",
            View.generateViewId(),
            "",
            50
        )

// MADRE: solamente hembras del mismo rancho
        section("Genealogía")

        val madresDisponibles = animalesSupabase.filter {
            it.sexo.equals("H", ignoreCase = true) ||
                    it.sexo.equals("hembra", ignoreCase = true)
        }

        label("Madre")

        val opcionesMadre = listOf("Sin registrar") +
                madresDisponibles.map { "Arete ${it.arete}" }

        val madreSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                opcionesMadre
            )
        }

        content.addView(madreSpinner)

// PADRE: solamente machos del mismo rancho
        val padresDisponibles = animalesSupabase.filter {
            it.sexo.equals("M", ignoreCase = true) ||
                    it.sexo.equals("macho", ignoreCase = true)
        }

        label("Padre")

        val opcionesPadre = listOf("Padre desconocido") +
                padresDisponibles.map { "Arete ${it.arete}" }

        val padreSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                opcionesPadre
            )
        }

        content.addView(padreSpinner)



        label("Fecha de nacimiento *")
        val dateButton = secondary(
            birth?.format(displayDate) ?: "Seleccionar fecha"
        ) {}

        dateButton.setOnClickListener {
            chooseDate(birth ?: LocalDate.now(), null) { selected ->
                birth = selected
                dateButton.text = displayDate.format(selected)
            }
        }

        val chip = field(
            "SINIIGA / microchip (opcional)",
            "Si ya cuenta con él",
            R.id.animal_chip,
            draft.getString("chip", ""),
            30
        )

        val observaciones = field(
            "Observaciones (opcional)",
            "Información adicional",
            View.generateViewId(),
            "",
            300
        )

        val error = errorText()

        primary("Guardar animal") {
            val fecha = birth
            val razaSeleccionada = breed.selectedItemPosition

            when {
                arete.text.toString().isBlank() -> {
                    showError(error, "Escribe el arete del animal.")
                    return@primary
                }

                razas.isEmpty() -> {
                    showError(error, "No se pudieron cargar las razas.")
                    return@primary
                }

                razaSeleccionada == 0 -> {
                    showError(error, "Selecciona una raza.")
                    return@primary
                }

                fecha == null -> {
                    showError(error, "Selecciona la fecha de nacimiento.")
                    return@primary
                }
            }

            val ranchoId = ranchoIdActual
            if (ranchoId.isBlank()) {
                showError(error, "No se encontró el rancho del usuario.")
                return@primary
            }

            val sexoSeleccionado =
                if (sex.selectedItemPosition == 0) "H" else "M"

            supabaseScope.launch {
                try {
                    animalRepository.registrarAnimal(
                        ranchoId = ranchoId,
                        arete = arete.text.toString(),
                        sexo = sexoSeleccionado,
                        siniiga = chip.text.toString(),
                        razaId = razas[razaSeleccionada - 1].razaId,
                        fechaNacimiento = fecha.toString(),
                        observaciones = observaciones.text.toString(),

                        // Identificación genealógica
                        registroGenealogico = registroGenealogico.text
                            .toString().trim().ifBlank { null },

                        // Progenitores
                        madreId = madresDisponibles
                            .getOrNull(madreSpinner.selectedItemPosition - 1)
                            ?.animalId,

                        padreId = padresDisponibles
                            .getOrNull(padreSpinner.selectedItemPosition - 1)
                            ?.animalId,

                        padreDesconocido = padreSpinner.selectedItemPosition == 0,

                        // Ubicación
                        corralId = corralesSupabase
                            .getOrNull(corralSpinner.selectedItemPosition - 1)
                            ?.corralId
                    )

                    animalesSupabase =
                        animalRepository.obtenerAnimales(ranchoIdActual)

                    draft = Bundle()
                    birth = null
                    route = "inventory"
                    stack.clear()
                    render()

                    Toast.makeText(
                        this@MainActivity,
                        "Animal registrado correctamente.",
                        Toast.LENGTH_LONG
                    ).show()

                } catch (e: Exception) {
                    Log.e("AGROTECH_ANIMALES", "Error al registrar animal", e)
                    showError(
                        error,
                        e.localizedMessage ?: "No se pudo registrar el animal."
                    )
                }
            }
        }
        bottomBackButton()
    }



    private fun weights(id: String) {
        val animal = animalesSupabase.find { it.animalId == id }

        if (animal == null) {
            title("Animal no disponible", "No se encontró el animal en Supabase.")
            return
        }

        title("Pesos · Arete ${animal.arete}", "Historial de pesajes en kilogramos")

        // Consultar historial desde Supabase
        if (pesajesCargadosPara != id) {
            note("Consultando historial de pesajes...")

            supabaseScope.launch {
                try {
                    pesajesSupabase = animalRepository.obtenerPesajes(id)
                    pesajesCargadosPara = id
                    render()
                } catch (e: Exception) {
                    Log.e("AGROTECH_PESAJES", "Error al consultar pesajes", e)
                    Toast.makeText(
                        this@MainActivity,
                        "Error al consultar pesajes: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            return
        }

        // Mostrar historial
        section("Historial")

        if (pesajesSupabase.isEmpty()) {
            note("Este animal todavía no tiene pesajes registrados.")
        } else {
            pesajesSupabase.forEach { pesaje ->
                value(
                    pesaje.fecha,
                    "${pesaje.pesoKg} kg"
                )

                if (!pesaje.observaciones.isNullOrBlank()) {
                    note(pesaje.observaciones)
                }
            }
        }

        // Formulario de nuevo pesaje
        section("Nuevo pesaje")

        label("Fecha *")

        val dateButton = secondary(displayDate.format(weightDate)) {}

        dateButton.setOnClickListener {
            chooseDate(weightDate, null) { selected ->
                weightDate = selected
                dateButton.text = displayDate.format(selected)
            }
        }

        val kg = field(
            "Peso (kg) *",
            "Ej. 12.5",
            R.id.weight_amount,
            draft.getString("weight:$id", ""),
            10
        ).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or
                    InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val observaciones = field(
            "Observaciones (opcional)",
            "Información adicional",
            View.generateViewId(),
            "",
            300
        )

        val error = errorText()

        primary("Guardar pesaje") {
            val amount = kg.text.toString()
                .trim()
                .replace(',', '.')
                .toDoubleOrNull()

            if (amount == null || amount <= 0) {
                showError(error, "Escribe un peso válido mayor que cero.")
                return@primary
            }

            val ranchoId = animal.ranchoId

            if (ranchoId.isBlank()) {
                showError(error, "No se encontró el rancho del usuario.")
                return@primary
            }

            supabaseScope.launch {
                try {
                    animalRepository.registrarPesaje(
                        animalId = id,
                        ranchoId = ranchoId,
                        fecha = weightDate.toString(),
                        pesoKg = amount,
                        observaciones = observaciones.text.toString().trim()
                            .ifBlank { null }
                    )

                    pesajesSupabase =
                        animalRepository.obtenerPesajes(id)

                    draft.remove("weight:$id")
                    hideKeyboard()
                    render()

                    Toast.makeText(
                        this@MainActivity,
                        "Pesaje guardado correctamente",
                        Toast.LENGTH_SHORT
                    ).show()

                } catch (e: Exception) {
                    Log.e("AGROTECH_PESAJES", "Error al guardar pesaje", e)

                    showError(
                        error,
                        "No se pudo guardar el pesaje: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    // Aplica los filtros globales al inventario del rancho
    private fun obtenerAnimalesFiltrados(): List<AnimalSupabase> {

        val hoy = LocalDate.now()

        val fechaLimite = when (filtroPeriodo) {
            "Últimos 30 días" -> hoy.minusDays(30)
            "Últimos 3 meses" -> hoy.minusMonths(3)
            "Último año" -> hoy.minusYears(1)
            else -> null
        }

        return animalesSupabase.filter { animal ->

            // Filtro por estado
            val coincideEstado =
                filtroEstado == "Todos" ||
                        animal.estado.equals(filtroEstado, ignoreCase = true)

            // Filtro por sexo
            val coincideSexo = when (filtroSexo) {
                "Hembras" -> animal.sexo.equals("H", ignoreCase = true)
                "Machos" -> animal.sexo.equals("M", ignoreCase = true)
                else -> true
            }

            // Filtro por raza
            val coincideRaza =
                filtroRaza == null || animal.razaId == filtroRaza

            // Filtro por periodo según la fecha de ingreso
            val coincidePeriodo = if (fechaLimite == null) {
                true
            } else {
                val fechaIngreso = runCatching {
                    animal.fechaIngreso
                        ?.take(10)
                        ?.let { LocalDate.parse(it) }
                }.getOrNull()

                fechaIngreso != null &&
                        !fechaIngreso.isBefore(fechaLimite) &&
                        !fechaIngreso.isAfter(hoy)
            }

            coincideEstado &&
                    coincideSexo &&
                    coincideRaza &&
                    coincidePeriodo
        }
    }
    private fun metrics() {

        val animalesFiltrados = obtenerAnimalesFiltrados()
        // Total histórico: incluye animales activos y dados de baja.
        val total = animalesFiltrados.size

        // Inventario por estado
        val vivos = animalesFiltrados.count {
            it.estado.equals("vivo", ignoreCase = true)
        }

        val muertos = animalesFiltrados.count {
            it.estado.equals("muerto", ignoreCase = true) ||
                    it.estado.equals("fallecido", ignoreCase = true)
        }

        val vendidos = animalesFiltrados.count {
            it.estado.equals("vendido", ignoreCase = true)
        }

        val desechados = animalesFiltrados.count {
            it.estado.equals("desechado", ignoreCase = true)
        }

        val prestados = animalesFiltrados.count {
            it.estado.equals("prestado", ignoreCase = true)
        }

        val transferidos = animalesFiltrados.count {
            it.estado.equals("transferido", ignoreCase = true)
        }

        val extraviados = animalesFiltrados.count {
            it.estado.equals("extraviado", ignoreCase = true)
        }

        val cuarentena = animalesFiltrados.count {
            it.estado.equals("cuarentena", ignoreCase = true)
        }

        val totalActivos = vivos + cuarentena

        val totalBajas = muertos + vendidos + desechados

        // Distribución por sexo
        val hembras = animalesFiltrados.count {
            it.sexo.equals("H", ignoreCase = true)
        }

        val machos = animalesFiltrados.count {
            it.sexo.equals("M", ignoreCase = true)
        }

        title("El rebaño en números", "Estadísticas de tu rancho")
        agregarFiltrosMetricas()

        // Tarjetas principales
        val stats = row().apply {
            setPadding(0, dp(16), 0, dp(8))
        }

        listOf(
            total to "Animales registrados",
            vivos to "Animales vivos"
        ).forEachIndexed { index, (count, caption) ->
            val box = column().apply {
                background = rounded(Color.WHITE, 16, line)
                setPadding(dp(16), dp(16), dp(16), dp(16))
                addView(text(count.toString(), 30, forest, true))
                addView(text(caption, 12, muted))
            }

            stats.addView(
                box,
                LinearLayout.LayoutParams(0, -1, 1f).apply {
                    if (index == 0) marginEnd = dp(12)
                }
            )
        }

        content.addView(stats)

        // Resumen del inventario
        section("Resumen del inventario")
        value("Animales activos", totalActivos.toString())
        value("Animales dados de baja", totalBajas.toString())
        value("Total histórico registrado", total.toString())

        // Estado del rebaño
        section("Estado del rebaño")
        value("Animales vivos", vivos.toString())
        value("Animales en cuarentena", cuarentena.toString())
        value("Animales muertos", muertos.toString())
        value("Animales vendidos", vendidos.toString())
        value("Animales desechados", desechados.toString())
        value("Animales prestados", prestados.toString())
        value("Animales transferidos", transferidos.toString())
        value("Animales extraviados", extraviados.toString())

        agregarGraficaEstado(animalesFiltrados)

        // Distribución por sexo
        section("Distribución por sexo")
        value("Hembras", hembras.toString())
        value("Machos", machos.toString())

        // Distribución por raza
        section("Distribución por raza")

        razasSupabase.forEach { raza ->
            val cantidad = animalesFiltrados.count {
                it.razaId == raza.razaId
            }

            if (cantidad > 0) {
                value(raza.nombre, cantidad.toString())
            }
        }

        if (animalesFiltrados.none { it.razaId != null }) {
            note("Todavía no hay animales con raza asignada.")
        }
        agregarGraficasSexoYRaza(animalesFiltrados)

        agregarGraficaEvolucionPeso(animalesFiltrados)

        note(
            "Estas estadísticas se calculan con los animales registrados " +
                    "en Supabase para el rancho actual. El total histórico " +
                    "incluye animales activos y dados de baja."
        )
    }
        private fun agregarFiltrosMetricas() {

            section("Filtros del dashboard")

            // Filtro por estado
            label("Estado del animal")

            val estados = listOf(
                "Todos",
                "vivo",
                "cuarentena",
                "muerto",
                "vendido",
                "desechado",
                "prestado",
                "transferido",
                "extraviado"
            )

            val estadoSpinner = picker(
                estados,
                View.generateViewId(),
                estados.indexOf(filtroEstado).coerceAtLeast(0)
            )

            estadoSpinner.onItemSelectedListener =
                object : AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: AdapterView<*>?) {}

                    override fun onItemSelected(
                        parent: AdapterView<*>?,
                        view: View?,
                        position: Int,
                        id: Long
                    ) {
                        val nuevo = estados[position]
                        if (filtroEstado != nuevo) {
                            filtroEstado = nuevo
                            render()
                        }
                    }
                }

            // Filtro por sexo
            label("Sexo")

            val sexos = listOf("Todos", "Hembras", "Machos")

            val sexoSpinner = picker(
                sexos,
                View.generateViewId(),
                sexos.indexOf(filtroSexo).coerceAtLeast(0)
            )

            sexoSpinner.onItemSelectedListener =
                object : AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: AdapterView<*>?) {}

                    override fun onItemSelected(
                        parent: AdapterView<*>?,
                        view: View?,
                        position: Int,
                        id: Long
                    ) {
                        val nuevo = sexos[position]
                        if (filtroSexo != nuevo) {
                            filtroSexo = nuevo
                            render()
                        }
                    }
                }

            // Filtro por raza
            label("Raza")

            val razas = listOf("Todas") + razasSupabase.map { it.nombre }

            val razaSeleccionada = if (filtroRaza == null) {
                0
            } else {
                razasSupabase.indexOfFirst {
                    it.razaId == filtroRaza
                }.let { if (it < 0) 0 else it + 1 }
            }

            val razaSpinner = picker(
                razas,
                View.generateViewId(),
                razaSeleccionada
            )

            razaSpinner.onItemSelectedListener =
                object : AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: AdapterView<*>?) {}

                    override fun onItemSelected(
                        parent: AdapterView<*>?,
                        view: View?,
                        position: Int,
                        id: Long
                    ) {
                        val nuevaRaza = if (position == 0) {
                            null
                        } else {
                            razasSupabase[position - 1].razaId
                        }

                        if (filtroRaza != nuevaRaza) {
                            filtroRaza = nuevaRaza
                            render()
                        }
                    }
                }

            // Filtro por periodo
            label("Periodo de ingreso")

            val periodos = listOf(
                "Todo el tiempo",
                "Últimos 30 días",
                "Últimos 3 meses",
                "Último año"
            )

            val periodoSpinner = picker(
                periodos,
                View.generateViewId(),
                periodos.indexOf(filtroPeriodo).coerceAtLeast(0)
            )

            periodoSpinner.onItemSelectedListener =
                object : AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: AdapterView<*>?) {}

                    override fun onItemSelected(
                        parent: AdapterView<*>?,
                        view: View?,
                        position: Int,
                        id: Long
                    ) {
                        val nuevo = periodos[position]
                        if (filtroPeriodo != nuevo) {
                            filtroPeriodo = nuevo
                            render()
                        }
                    }
                }
            }


    private fun agregarGraficaEstado(animales: List<AnimalSupabase>) {
        section("Gráfica: distribución por estado")

        val estados = listOf(
            "Vivos" to "vivo",
            "Cuarentena" to "cuarentena",
            "Muertos" to "muerto",
            "Vendidos" to "vendido",
            "Desechados" to "desechado",
            "Prestados" to "prestado",
            "Transferidos" to "transferido",
            "Extraviados" to "extraviado"
        )

        val total = animales.size

        if (total == 0) {
            note("No hay animales para mostrar con los filtros seleccionados.")
            return
        }

        estados.forEach { (nombre, estado) ->
            val cantidad = animales.count {
                it.estado.equals(estado, ignoreCase = true)
            }

            val porcentaje = (cantidad * 100) / total

            val fila = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }

            val encabezado = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val nombreView = text(nombre, 14, ink, true)
            encabezado.addView(
                nombreView,
                LinearLayout.LayoutParams(0, -2, 1f)
            )

            encabezado.addView(
                text("$cantidad ($porcentaje%)", 13, muted)
            )

            fila.addView(encabezado)

            val barra = ProgressBar(
                this,
                null,
                android.R.attr.progressBarStyleHorizontal
            ).apply {
                max = 100
                progress = porcentaje
                progressTintList = ColorStateList.valueOf(forest)
                progressBackgroundTintList = ColorStateList.valueOf(line)
            }

            fila.addView(
                barra,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(12)
                ).apply {
                    topMargin = dp(6)
                }
            )

            content.addView(
                fila,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }


    private fun agregarGraficasSexoYRaza(
        animales: List<AnimalSupabase>
    ) {
        // Función auxiliar para dibujar cada barra
        fun agregarFila(
            nombre: String,
            cantidad: Int,
            total: Int
        ) {
            val porcentaje = if (total > 0) {
                (cantidad * 100) / total
            } else {
                0
            }

            val fila = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }

            val encabezado = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            encabezado.addView(
                text(nombre, 14, ink, true),
                LinearLayout.LayoutParams(0, -2, 1f)
            )

            encabezado.addView(
                text("$cantidad ($porcentaje%)", 13, muted)
            )

            fila.addView(encabezado)

            val barra = ProgressBar(
                this,
                null,
                android.R.attr.progressBarStyleHorizontal
            ).apply {
                max = 100
                progress = porcentaje
                progressTintList = ColorStateList.valueOf(forest)
                progressBackgroundTintList =
                    ColorStateList.valueOf(line)
            }

            fila.addView(
                barra,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(12)
                ).apply {
                    topMargin = dp(6)
                }
            )

            content.addView(
                fila,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        // Gráfica por sexo
        section("Gráfica: distribución por sexo")

        val hembras = animales.count {
            it.sexo.equals("H", ignoreCase = true)
        }

        val machos = animales.count {
            it.sexo.equals("M", ignoreCase = true)
        }

        val totalSexo = hembras + machos

        if (totalSexo == 0) {
            note("No hay animales con sexo registrado.")
        } else {
            agregarFila("Hembras", hembras, totalSexo)
            agregarFila("Machos", machos, totalSexo)
        }

        // Gráfica por raza
        section("Gráfica: distribución por raza")

        val totalAnimales = animales.size

        if (totalAnimales == 0) {
            note("No hay animales para mostrar.")
            return
        }

        razasSupabase.forEach { raza ->
            val cantidad = animales.count {
                it.razaId == raza.razaId
            }

            if (cantidad > 0) {
                agregarFila(
                    raza.nombre,
                    cantidad,
                    totalAnimales
                )
            }
        }

        val sinRaza = animales.count {
            it.razaId == null
        }

        if (sinRaza > 0) {
            agregarFila(
                "Sin raza asignada",
                sinRaza,
                totalAnimales
            )
        }
    }


    private fun agregarGraficaEvolucionPeso(
        animales: List<AnimalSupabase>
    ) {
        section("Evolución del peso promedio")

        val idsAnimales = animales.map { it.animalId }.toSet()

        // Solo pesajes de animales que cumplen los filtros
        val pesajes = pesajesRanchoSupabase.filter {
            it.animalId in idsAnimales && it.pesoKg > 0
        }

        if (pesajes.isEmpty()) {
            note("Todavía no hay pesajes registrados para los animales seleccionados.")
            return
        }

        // Agrupar los pesajes por fecha y calcular el promedio
        val promedios = pesajes
            .groupBy { it.fecha.take(10) }
            .mapValues { (_, registros) ->
                registros.map { it.pesoKg }.average()
            }
            .toSortedMap()
            .toList()
            .takeLast(10)

        if (promedios.isEmpty()) {
            note("No hay suficientes datos para mostrar la evolución.")
            return
        }

        val pesoMaximo = promedios.maxOf { it.second }
        val pesoMinimo = promedios.minOf { it.second }

        value(
            "Peso promedio más reciente",
            String.format(
                Locale.US,
                "%.2f kg",
                promedios.last().second
            )
        )

        // Área de la gráfica
        val grafica = object : View(this) {
            private val pintura = android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG
            )

            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)

                val ancho = width.toFloat()
                val alto = height.toFloat()

                val margenIzquierdo = dp(42).toFloat()
                val margenDerecho = dp(12).toFloat()
                val margenSuperior = dp(20).toFloat()
                val margenInferior = dp(25).toFloat()

                val anchoUtil = ancho - margenIzquierdo - margenDerecho
                val altoUtil = alto - margenSuperior - margenInferior

                if (promedios.size == 1) {
                    val puntoX = margenIzquierdo + anchoUtil / 2
                    val puntoY = margenSuperior + altoUtil / 2

                    pintura.color = forest
                    pintura.strokeWidth = dp(3).toFloat()
                    pintura.style = android.graphics.Paint.Style.FILL

                    canvas.drawCircle(
                        puntoX,
                        puntoY,
                        dp(6).toFloat(),
                        pintura
                    )

                    return
                }

                val rango = (pesoMaximo - pesoMinimo)
                    .takeIf { it > 0 } ?: 1.0

                // Líneas horizontales de referencia
                pintura.color = line
                pintura.strokeWidth = dp(1).toFloat()

                for (i in 0..4) {
                    val y = margenSuperior + altoUtil * i / 4f

                    canvas.drawLine(
                        margenIzquierdo,
                        y,
                        ancho - margenDerecho,
                        y,
                        pintura
                    )
                }

                val trayectoria = android.graphics.Path()

                promedios.forEachIndexed { index, dato ->
                    val x = margenIzquierdo +
                            anchoUtil * index / (promedios.size - 1)

                    val proporcion =
                        (dato.second - pesoMinimo) / rango

                    val y = margenSuperior +
                            altoUtil * (1f - proporcion.toFloat())

                    if (index == 0) {
                        trayectoria.moveTo(x, y)
                    } else {
                        trayectoria.lineTo(x, y)
                    }
                }

                // Dibujar línea
                pintura.color = forest
                pintura.strokeWidth = dp(3).toFloat()
                pintura.style = android.graphics.Paint.Style.STROKE
                pintura.strokeCap = android.graphics.Paint.Cap.ROUND
                pintura.strokeJoin = android.graphics.Paint.Join.ROUND

                canvas.drawPath(trayectoria, pintura)

                // Dibujar puntos
                pintura.style = android.graphics.Paint.Style.FILL

                promedios.forEachIndexed { index, dato ->
                    val x = margenIzquierdo +
                            anchoUtil * index / (promedios.size - 1)

                    val proporcion =
                        (dato.second - pesoMinimo) / rango

                    val y = margenSuperior +
                            altoUtil * (1f - proporcion.toFloat())

                    canvas.drawCircle(
                        x,
                        y,
                        dp(5).toFloat(),
                        pintura
                    )
                }
            }
        }

        grafica.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(190)
        )

        content.addView(grafica)

        // Detalle de los promedios por fecha
        section("Detalle de pesajes")

        promedios.forEach { (fecha, peso) ->
            value(
                fecha,
                String.format(Locale.US, "%.2f kg", peso)
            )
        }

        note(
            "La gráfica muestra el peso promedio de los registros " +
                    "realizados en cada fecha. Se consideran únicamente " +
                    "los animales que cumplen los filtros seleccionados."
        )
    }

    private fun registrarRanchoScreen() {
        title("Registra tu rancho", "Completa los datos para comenzar a utilizar OvinApp.")

        val nombre = field(
            "Nombre del rancho *",
            "Ej. Rancho Los Olivos",
            View.generateViewId(),
            "",
            80
        )

        val localidad = field(
            "Localidad",
            "Ej. San Miguel",
            View.generateViewId(),
            "",
            80
        )

        val municipio = field(
            "Municipio",
            "Ej. Querétaro",
            View.generateViewId(),
            "",
            80
        )

        val estado = field(
            "Estado o región",
            "Ej. Querétaro",
            View.generateViewId(),
            "",
            80
        )

        val error = errorText()

        primary("Registrar mi rancho") {
            val nombreTexto = nombre.text.toString().trim()
            val localidadTexto = localidad.text.toString().trim()
            val municipioTexto = municipio.text.toString().trim()
            val estadoTexto = estado.text.toString().trim()

            when {
                nombreTexto.isBlank() -> {
                    showError(error, "Escribe el nombre del rancho.")
                    return@primary
                }

                localidadTexto.isBlank() -> {
                    showError(error, "Escribe la localidad.")
                    return@primary
                }

                municipioTexto.isBlank() -> {
                    showError(error, "Escribe el municipio.")
                    return@primary
                }

                estadoTexto.isBlank() -> {
                    showError(error, "Escribe el estado o región.")
                    return@primary
                }
            }

            supabaseScope.launch {
                try {
                    SupabaseRepository().registrarRancho(
                        nombre = nombreTexto,
                        localidad = localidadTexto,
                        municipio = municipioTexto,
                        estado = estadoTexto
                    )

                    val datosActualizados = SupabaseRepository().obtenerDatosUsuario()
                    val ranchoGuardado = datosActualizados?.ranchos?.firstOrNull()
                        ?: throw Exception("El rancho se registró, pero no se pudo recuperar.")
                    nombreRancho = ranchoGuardado.nombre
                    ranchoRegistrado = true
                    route = "home"
                    render()

                    Toast.makeText(
                        this@MainActivity,
                        "¡Rancho registrado correctamente!",
                        Toast.LENGTH_LONG
                    ).show()

                } catch (e: Exception) {
                    Log.e("AGROTECH_SUPABASE", "Error al registrar rancho", e)
                    showError(error, e.localizedMessage ?: "No se pudo registrar el rancho.")
                }
            }
        }
    }

    private fun settings() {
        title("Configuración", "Administra tu cuenta.")

        action(
            "Mi cuenta",
            "Cambiar contraseña",
            "user"
        ) {
            navigate("account_settings")
        }

        // Los datos del rancho solo están disponibles para ganaderos.
        if (rolActual == "ganadero") {
            action(
                "Datos del rancho",
                "Editar información del rancho",
                "home"
            ) {
                navigate("ranch_settings")
            }
        }

        section("Sesión")

        action(
            "Cerrar sesión",
            "Salir de tu cuenta de OvinApp",
            "logout"
        ) {
            confirmLogout()
        }

        bottomBackButton()
    }

    private fun accountSettings() {
        title("Mi cuenta", "Administra la seguridad de tu cuenta.")

        val correo = SupabaseClientProvider.client.auth
            .currentUserOrNull()?.email ?: "No disponible"

        section("Información de la cuenta")
        value("Correo electrónico", correo)

        note("El correo electrónico y el nombre de usuario no se pueden modificar.")

        section("Cambiar contraseña")

        val actual = field(
            "Contraseña actual *",
            "Escribe tu contraseña actual",
            View.generateViewId(),
            "",
            100
        ).apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
        }

        val nueva = field(
            "Nueva contraseña *",
            "Mínimo 8 caracteres",
            View.generateViewId(),
            "",
            100
        ).apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
        }

        val confirmar = field(
            "Confirmar nueva contraseña *",
            "Repite la nueva contraseña",
            View.generateViewId(),
            "",
            100
        ).apply {
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
        }

        val error = errorText()

        primary("Actualizar contraseña") {
            val actualTexto = actual.text.toString()
            val nuevaTexto = nueva.text.toString()
            val confirmarTexto = confirmar.text.toString()

            when {
                actualTexto.isBlank() -> {
                    showError(error, "Escribe tu contraseña actual.")
                    return@primary
                }

                nuevaTexto.length < 8 -> {
                    showError(error, "La nueva contraseña debe tener al menos 8 caracteres.")
                    return@primary
                }

                nuevaTexto != confirmarTexto -> {
                    showError(error, "Las contraseñas nuevas no coinciden.")
                    return@primary
                }

                actualTexto == nuevaTexto -> {
                    showError(error, "La nueva contraseña debe ser diferente a la actual.")
                    return@primary
                }
            }

            hideKeyboard()

            supabaseScope.launch {
                try {
                    SupabaseRepository().cambiarContrasena(
                        contrasenaActual = actualTexto,
                        nuevaContrasena = nuevaTexto
                    )

                    Toast.makeText(
                        this@MainActivity,
                        "Contraseña actualizada correctamente.",
                        Toast.LENGTH_LONG
                    ).show()

                    navigate("settings", true)

                } catch (e: Exception) {
                    Log.e("AGROTECH_AUTH", "Error al cambiar contraseña", e)
                    showError(
                        error,
                        "No se pudo actualizar la contraseña. Verifica tu contraseña actual e inténtalo nuevamente."
                    )
                }
            }
        }
        bottomBackButton()
    }

    private fun ranchSettings() {
        title("Datos del rancho", "Consulta y modifica la información de tu rancho.")

        val nombre = field(
            "Nombre del rancho *",
            "Ej. Rancho Los Olivos",
            View.generateViewId(),
            "",
            80
        )

        val localidad = field(
            "Localidad *",
            "Ej. San Miguel",
            View.generateViewId(),
            "",
            80
        )

        val municipio = field(
            "Municipio *",
            "Ej. Querétaro",
            View.generateViewId(),
            "",
            80
        )

        val estado = field(
            "Estado o región *",
            "Ej. Querétaro",
            View.generateViewId(),
            "",
            80
        )

        val error = errorText()
        var ranchoId = ""

        lateinit var guardar: Button
        guardar = primary("Guardar cambios") {
            val nombreTexto = nombre.text.toString().trim()
            val localidadTexto = localidad.text.toString().trim()
            val municipioTexto = municipio.text.toString().trim()
            val estadoTexto = estado.text.toString().trim()

            when {
                nombreTexto.isBlank() -> {
                    showError(error, "Escribe el nombre del rancho.")
                    return@primary
                }

                localidadTexto.isBlank() -> {
                    showError(error, "Escribe la localidad.")
                    return@primary
                }

                municipioTexto.isBlank() -> {
                    showError(error, "Escribe el municipio.")
                    return@primary
                }

                estadoTexto.isBlank() -> {
                    showError(error, "Escribe el estado o región.")
                    return@primary
                }
            }

            hideKeyboard()
            guardar.isEnabled = false
            guardar.text = "Guardando..."

            supabaseScope.launch {
                try {
                    SupabaseRepository().actualizarRancho(
                        ranchoId = ranchoId,
                        nombre = nombreTexto,
                        localidad = localidadTexto,
                        municipio = municipioTexto,
                        estado = estadoTexto
                    )

                    nombreRancho = nombreTexto
                    headerRancho.text = nombreTexto

                    Toast.makeText(
                        this@MainActivity,
                        "Datos del rancho actualizados correctamente.",
                        Toast.LENGTH_LONG
                    ).show()

                    navigate("settings", true)

                } catch (e: Exception) {
                    Log.e("AGROTECH_RANCHO", "Error al actualizar rancho", e)

                    showError(
                        error,
                        e.localizedMessage ?: "No se pudieron guardar los cambios."
                    )

                    guardar.isEnabled = true
                    guardar.text = "Guardar cambios"
                }
            }
        }

        guardar.isEnabled = false
        guardar.text = "Cargando datos..."

        supabaseScope.launch {
            try {
                val datos = SupabaseRepository().obtenerDatosUsuario()
                val rancho = datos?.ranchos?.firstOrNull()
                    ?: throw Exception("No se encontró un rancho registrado.")

                ranchoId = rancho.ranchoId

                nombre.setText(rancho.nombre)
                localidad.setText(rancho.localidad.orEmpty())
                municipio.setText(rancho.municipio.orEmpty())
                estado.setText(rancho.estado.orEmpty())

                guardar.isEnabled = true
                guardar.text = "Guardar cambios"

            } catch (e: Exception) {
                Log.e("AGROTECH_RANCHO", "Error al cargar rancho", e)

                showError(
                    error,
                    e.localizedMessage ?: "No se pudieron cargar los datos del rancho."
                )

                guardar.isEnabled = false
                guardar.text = "No se pudieron cargar los datos"
            }
        }
        bottomBackButton()
    }
    private fun bottomNav() {
        nav.removeAllViews()
        val active = when {
            route.startsWith("detail:") || route.startsWith("weights:") -> "inventory"; else -> route
        }
        listOf(
            Triple("home", "Inicio", "home"), Triple("add", "Agregar", "plus"),
            Triple("inventory", "Consultar", "search"), Triple("metrics", "Métricas", "chart")
        ).forEach { (destination, caption, icon) ->
            val selected = active == destination
            val item = column().apply {
                gravity = Gravity.CENTER
                minimumHeight = dp(58)
                background = rounded(if (selected) leaf else Color.WHITE, 14)
                isClickable = true; isFocusable = true; isSelected = selected
                contentDescription = caption
                addView(
                    LineIcon(this@MainActivity, icon, if (selected) forest else muted),
                    LinearLayout.LayoutParams(dp(23), dp(23))
                )
                addView(
                    text(
                        caption,
                        11,
                        if (selected) forest else muted,
                        selected
                    ).apply { setPadding(0, dp(4), 0, 0) })
                setOnClickListener { navigate(destination, true) }
            }
            nav.addView(
                item,
                LinearLayout.LayoutParams(0, -2, 1f)
                    .apply { marginStart = dp(2); marginEnd = dp(2) })
        }
    }

    private fun captureDraft() {
        if (route == "add") {
            draft.putString("id", findViewById<EditText>(R.id.animal_arete)?.text?.toString() ?: "")
            draft.putInt("sex", findViewById<Spinner>(R.id.animal_sex)?.selectedItemPosition ?: 0)
            draft.putInt(
                "category",
                findViewById<Spinner>(R.id.animal_category)?.selectedItemPosition ?: 0
            )
            draft.putString(
                "breed",
                findViewById<EditText>(R.id.animal_breed)?.text?.toString() ?: "Dorper"
            )
            draft.putString(
                "chip",
                findViewById<EditText>(R.id.animal_chip)?.text?.toString() ?: ""
            )
        } else if (route.startsWith("weights:")) {
            draft.putString(
                "weight:${route.substringAfter(':')}",
                findViewById<EditText>(R.id.weight_amount)?.text?.toString() ?: ""
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        captureDraft()
        outState.putString("route", route)
        outState.putStringArrayList("stack", ArrayList(stack))
        outState.putBundle("draft", draft)
        outState.putString("birth", birth?.toString())
        outState.putString("weightDate", weightDate.toString())
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Compatibilidad con Android 8 a 12")
    override fun onBackPressed() {
        back()
    }

    private fun back() {
        captureDraft(); hideKeyboard()
        if (stack.isNotEmpty()) {
            route = stack.removeAt(stack.lastIndex); render()
        } else if (route != "home") {
            route = "home"; render()
        } else finish()
    }

    private fun missingAnimal() {
        bottomBackButton(); title("Animal no disponible", "La sesión de demostración se reinició.")
        primary("Volver al inventario") { navigate("inventory", true) }
    }

    private fun chooseDate(initial: LocalDate, minimum: LocalDate?, selected: (LocalDate) -> Unit) {
        DatePickerDialog(
            this,
            { _, y, m, d -> selected(LocalDate.of(y, m + 1, d)) },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
            minimum?.let {
                datePicker.minDate =
                    it.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
            show()
        }
    }

    private fun title(heading: String, subtitle: String) {
        content.addView(text(heading, 24, ink, true))
        content.addView(text(subtitle, 13, muted).apply { setPadding(0, dp(4), 0, dp(12)) })
    }

    private fun section(caption: String) {
        content.addView(text(caption, 16, ink, true).apply { setPadding(0, dp(18), 0, dp(8)) })
    }

    private fun note(caption: String) {
        content.addView(text(caption, 12, muted).apply { setPadding(0, dp(16), 0, dp(4)) })
    }

    private fun label(caption: String) {
        content.addView(text(caption, 13, muted).apply { setPadding(0, dp(14), 0, dp(6)) })
    }

    private fun badge(caption: String) {
        content.addView(text(caption, 12, forest, true).apply {
            background = rounded(leaf, 8); setPadding(dp(10), dp(5), dp(10), dp(5))
        }, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(10) })
    }

    private fun value(caption: String, value: String) {
        val box =
            row().apply { setPadding(0, dp(13), 0, dp(13)); gravity = Gravity.CENTER_VERTICAL }
        box.addView(text(caption, 14, muted), LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(
            text(value, 14, ink, true).apply { gravity = Gravity.END },
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        content.addView(box)
        content.addView(
            View(this).apply { setBackgroundColor(line) },
            LinearLayout.LayoutParams(-1, dp(1))
        )
    }

    private fun action(caption: String, subtitle: String, icon: String, click: () -> Unit) {
        val box = row().apply {
            gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(96)
            setPadding(dp(16), dp(18), dp(16), dp(18)); background = rounded(Color.WHITE, 18, line)
            elevation = dp(1).toFloat(); isClickable = true; isFocusable = true
            contentDescription = "$caption. $subtitle"; setOnClickListener { click() }
        }
        val iconView = LineIcon(this, icon, forest).apply {
            background = rounded(leaf, 13); setPadding(
            dp(12),
            dp(12),
            dp(12),
            dp(12)
        )
        }
        box.addView(iconView, LinearLayout.LayoutParams(dp(50), dp(50)))
        val words = column().apply {
            setPadding(dp(14), 0, dp(8), 0)
            addView(text(caption, 20, ink, true))
            addView(text(subtitle, 12, muted))
        }
        box.addView(words, LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(LineIcon(this, "arrow", forest), LinearLayout.LayoutParams(dp(18), dp(24)))
        content.addView(
            box,
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(4) })
    }

    private fun animalCard(animal: Animal, click: () -> Unit) {
        link("Arete ${animal.id}\n${animal.breed} · ${animal.sex.label} · ${animal.stage}", click)
    }

    private fun link(caption: String, click: () -> Unit) {
        secondary("$caption  ›", click)
    }

    private fun bottomBackButton() {
        val button = Button(this).apply {
            text = "Volver"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.rgb(180, 25, 25))
            setTypeface(typeface, Typeface.BOLD)

            background = rounded(
                Color.rgb(255, 220, 220),
                10
            )

            minHeight = dp(46)
            setPadding(dp(28), dp(8), dp(28), dp(8))

            setOnClickListener {
                back()
            }
        }

        content.addView(
            button,
            LinearLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(28)
                bottomMargin = dp(12)
            }
        )
    }

    private fun primary(caption: String, click: () -> Unit) =
        button(caption, forest, Color.WHITE, click)

    private fun secondary(caption: String, click: () -> Unit) =
        button(caption, Color.rgb(252, 232, 232), Color.rgb(168, 50, 50), click, true)

    private fun button(
        caption: String,
        fill: Int,
        color: Int,
        click: () -> Unit,
        outlined: Boolean = false
    ): Button {
        val button = Button(this).apply {
            text = caption; isAllCaps = false; textSize = 15f; setTextColor(color)
            setTypeface(typeface, if (outlined) Typeface.NORMAL else Typeface.BOLD)
            background = rounded(fill, 12, if (outlined) line else null)
            stateListAnimator = null; minHeight = dp(50)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            gravity = if (outlined) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
            setOnClickListener { click() }
        }
        content.addView(button, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        return button
    }

    private fun field(
        caption: String,
        hint: String,
        viewId: Int,
        initial: String?,
        max: Int
    ): EditText {
        label(caption)
        val field = EditText(this).apply {
            id = viewId; this.hint = hint; textSize =
            16f; setTextColor(ink); setHintTextColor(muted)
            setSingleLine(true); inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(InputFilter.LengthFilter(max)); setText(initial ?: "")
            background = rounded(Color.WHITE, 10, line); setPadding(dp(14), dp(12), dp(14), dp(12))
            minHeight = dp(50)
        }
        content.addView(field, LinearLayout.LayoutParams(-1, -2))
        return field
    }

    private fun picker(options: List<String>, viewId: Int, selected: Int): Spinner {
        val spinner = Spinner(this).apply {
            id = viewId; adapter =
            ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, options)
            setSelection(selected.coerceIn(options.indices)); backgroundTintList =
            ColorStateList.valueOf(forest)
            minimumHeight = dp(50)
        }
        content.addView(spinner, LinearLayout.LayoutParams(-1, -2))
        return spinner
    }

    private fun errorText() = text("", 13, Color.rgb(160, 38, 38)).also {
        it.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        content.addView(it)
    }

    private fun showError(view: TextView, message: String) {
        view.text = message
        scroll.post { scroll.smoothScrollTo(0, view.top) }
    }

    private fun text(caption: String, size: Int, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = caption; textSize = size.toFloat(); setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(dp(2).toFloat(), 1f)
        }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    private fun rounded(fill: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat(); stroke?.let { setStroke(dp(1), it) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + .5f).toInt()
    private fun number(value: Double) = String.format(Locale.forLanguageTag("es-MX"), "%.1f", value)
    private fun hideKeyboard() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(
            root.windowToken,
            0
        ); root.clearFocus()
    }

    override fun onDestroy() {
        authScope.cancel()
        supabaseScope.cancel()
        super.onDestroy()
    }

    private fun probarConsultaSupabase() {
        supabaseScope.launch {
            try {
                val datos = SupabaseRepository().obtenerDatosUsuario()

                if (datos == null) {
                    cargandoDatos = false
                    ranchoRegistrado = false
                    nombreRancho = ""
                    render()
                    return@launch
                }

                rolActual = datos.perfil.rol.lowercase().trim()
                if (rolActual == "asociacion") {
                    ranchosAsociacion = SupabaseRepository().obtenerTodosLosRanchos()
                }
                val rancho = datos.ranchos.firstOrNull()

                ranchoRegistrado = rancho != null
                nombreRancho = rancho?.nombre ?: ""
                ranchoIdActual = rancho?.ranchoId ?: ""

                if (rancho != null) {
                    animalesSupabase = animalRepository.obtenerAnimales(rancho.ranchoId)
                    razasSupabase = animalRepository.obtenerRazas()
                    corralesSupabase = animalRepository.obtenerCorrales(rancho.ranchoId)
                    pesajesRanchoSupabase =
                        animalRepository.obtenerPesajesRancho(rancho.ranchoId)

                    Log.d("AGROTECH_ANIMALES", "Animales encontrados: ${animalesSupabase.size}")
                    Log.d("AGROTECH_RAZAS", "Razas encontradas: ${razasSupabase.size}")
                    Log.d("AGROTECH_CORRALES", "Corrales encontrados: ${corralesSupabase.size}")
                }


                Log.d("AGROTECH_SUPABASE", "Perfil: ${datos.perfil}")
                Log.d("AGROTECH_SUPABASE", "Ranchos: ${datos.ranchos}")

                cargandoDatos = false
                render()

            } catch (e: Exception) {
                cargandoDatos = false
                Log.e("AGROTECH_SUPABASE", "Error al consultar", e)
                Toast.makeText(
                    this@MainActivity,
                    "Error al consultar Supabase: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
                render()
            }
        }
    }
}