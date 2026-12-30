package com.miqueias.cabruquinha

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

val Context.store by preferencesDataStore("cabruquinha")
val KEY_ITEMS = stringPreferencesKey("items_v1")
val KEY_THEME = stringPreferencesKey("theme_v1")

enum class Frente(val label: String, val cor: Color) {
    EBTT("EBTT", Color(0xFF2E7D6B)),
    DIVINA("Divina", Color(0xFF7A5C2E)),
    TREINO("Treino", Color(0xFF3E6AE1)),
    DS("Data Science", Color(0xFF6B4FA1)),
    CANDIDATURAS("Candidaturas", Color(0xFF0F766E)),
    HEUREMATA("HEURĒMATA", Color(0xFF1F3D2E)),
    CAMAMU("Camamu", Color(0xFF4D7C0F)),
    PRAZOS("Prazos", Color(0xFFB45309)),
    PESSOAL("Pessoal", Color(0xFF64748B))
}

data class Item(
    val id: String = UUID.randomUUID().toString(),
    var titulo: String,
    var frente: Frente,
    var data: LocalDate,
    var hora: String = "",
    var feito: Boolean = false,
    var nota: String = ""
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("titulo", titulo); put("frente", frente.name)
        put("data", data.toString()); put("hora", hora); put("feito", feito); put("nota", nota)
    }
    companion object {
        fun fromJson(o: JSONObject) = Item(
            id = o.optString("id", UUID.randomUUID().toString()),
            titulo = o.optString("titulo"),
            frente = runCatching { Frente.valueOf(o.optString("frente")) }.getOrDefault(Frente.PESSOAL),
            data = runCatching { LocalDate.parse(o.optString("data")) }.getOrDefault(LocalDate.now()),
            hora = o.optString("hora"), feito = o.optBoolean("feito"), nota = o.optString("nota")
        )
    }
}

fun seed(): MutableList<Item> {
    val hoje = LocalDate.now()
    val seg = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val list = mutableListOf<Item>()
    fun add(t: String, f: Frente, d: LocalDate, h: String = "", n: String = "") {
        list.add(Item(titulo = t, frente = f, data = d, hora = h, nota = n))
    }
    for (sem in 0..11) {
        val s = seg.plusWeeks(sem.toLong())
        listOf(0L, 2L, 4L).forEach { add("Simulados EBTT", Frente.EBTT, s.plusDays(it), "07:08", "Lote de 3") }
        for (d in 0L..4L) add("Treino Anilha", Frente.TREINO, s.plusDays(d))
        add("Corrida longa", Frente.TREINO, s.plusDays(6), "tarde", "Beira rio")
        add("Descanso", Frente.PESSOAL, s.plusDays(5), "", "Sábado guardado")
    }
    var dsData = LocalDate.of(2027, 1, 3)
    var mod = 3
    var aprender = true
    while (mod <= 12) {
        add("DS Mod $mod " + if (aprender) "Aprender" else "Praticar", Frente.DS, dsData, "09:00", "Até 11:00")
        dsData = dsData.plusWeeks(1)
        if (!aprender) mod++
        aprender = !aprender
    }
    add("Preparo Divina", Frente.DIVINA, seg.plusDays(1), "", "Editar horário")
    add("Aula Divina", Frente.DIVINA, seg.plusDays(3), "", "Editar horário")
    add("PROCIMM cunhado, fim das inscrições", Frente.PRAZOS, LocalDate.of(2027, 1, 10))
    add("Versão final da tese UESC", Frente.PRAZOS, LocalDate.of(2027, 1, 12))
    add("PSS Itabuna, resultado definitivo", Frente.PRAZOS, LocalDate.of(2027, 1, 13))
    add("ANPD, isenção e inscrição", Frente.PRAZOS, LocalDate.of(2027, 1, 25), "18:00")
    add("Itapé, validade da lista", Frente.PRAZOS, LocalDate.of(2027, 2, 7))
    add("ANPD, prova em Salvador", Frente.PRAZOS, LocalDate.of(2027, 4, 18))
    add("Conversa Andrea, terra Camamu", Frente.CAMAMU, seg.plusDays(2))
    add("HEURĒMATA, pauta da semana", Frente.HEUREMATA, seg.plusDays(2), "", "Publicar só com aprovação")
    return list
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    var dark by remember { mutableStateOf<Boolean?>(null) }
    var items by remember { mutableStateOf<List<Item>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val prefs = ctx.store.data.first()
        dark = prefs[KEY_THEME]?.toBooleanStrictOrNull()
        val raw = prefs[KEY_ITEMS]
        items = if (raw.isNullOrBlank()) seed() else runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { Item.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(seed())
        loaded = true
    }
    fun save(list: List<Item>) {
        items = list
        scope.launch {
            val arr = JSONArray(); list.forEach { arr.put(it.toJson()) }
            ctx.store.edit { it[KEY_ITEMS] = arr.toString() }
        }
    }
    val isDark = dark ?: systemDark
    val gold = Color(0xFFC9A961)
    val scheme = if (isDark) darkColorScheme(
        primary = gold, onPrimary = Color(0xFF0A0A0A),
        background = Color(0xFF0A0A0A), surface = Color(0xFF161616),
        surfaceVariant = Color(0xFF222222), onBackground = Color.White, onSurface = Color.White
    ) else lightColorScheme(
        primary = Color(0xFF8A6D2F), onPrimary = Color.White,
        background = Color(0xFFFAFAF7), surface = Color.White,
        surfaceVariant = Color(0xFFF0EEE6), onBackground = Color(0xFF141414), onSurface = Color(0xFF141414)
    )
    MaterialTheme(colorScheme = scheme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!loaded) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            } else {
                Tela(items, isDark,
                    onToggleTheme = {
                        dark = !isDark
                        scope.launch { ctx.store.edit { it[KEY_THEME] = (!isDark).toString() } }
                    },
                    onSave = { save(it) })
            }
        }
    }
}

@Composable
fun Tela(items: List<Item>, dark: Boolean, onToggleTheme: () -> Unit, onSave: (List<Item>) -> Unit) {
    val hoje = LocalDate.now()
    var semanaOffset by remember { mutableStateOf(0) }
    var filtro by remember { mutableStateOf<Frente?>(null) }
    var editando by remember { mutableStateOf<Item?>(null) }
    var novo by remember { mutableStateOf(false) }
    val seg = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(semanaOffset.toLong())
    val dias = (0L..6L).map { seg.plusDays(it) }
    val fmtMes = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("pt", "BR"))
    val prazos = items.filter { it.frente == Frente.PRAZOS && !it.data.isBefore(hoje) && !it.feito }
        .sortedBy { it.data }.take(6)

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val largo = maxWidth > 700.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (largo) 24.dp else 16.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Cabruquinha", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(seg.format(fmtMes).replaceFirstChar { it.uppercase() }, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                }
                IconButton(onClick = { semanaOffset-- }, Modifier.size(48.dp)) { Icon(Icons.Default.ChevronLeft, "Semana anterior") }
                TextButton(onClick = { semanaOffset = 0 }, Modifier.height(48.dp)) { Text("Hoje") }
                IconButton(onClick = { semanaOffset++ }, Modifier.size(48.dp)) { Icon(Icons.Default.ChevronRight, "Próxima semana") }
                IconButton(onClick = onToggleTheme, Modifier.size(48.dp)) {
                    Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, "Tema")
                }
                FilledIconButton(onClick = { novo = true }, Modifier.size(48.dp)) { Icon(Icons.Default.Add, "Novo") }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filtro == null, onClick = { filtro = null }, label = { Text("Tudo") }, modifier = Modifier.height(48.dp))
                Frente.values().forEach { f ->
                    FilterChip(selected = filtro == f, onClick = { filtro = if (filtro == f) null else f },
                        label = { Text(f.label) }, modifier = Modifier.height(48.dp),
                        leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(f.cor)) })
                }
            }
            Spacer(Modifier.height(12.dp))
            if (largo) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Semana(dias, hoje, items, filtro,
                            onToggle = { item -> onSave(items.map { if (it.id == item.id) it.copy(feito = !it.feito) else it }) },
                            onEdit = { editando = it })
                    }
                    Prazos(prazos, hoje, Modifier.width(280.dp)) { editando = it }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Prazos(prazos, hoje, Modifier.fillMaxWidth()) { editando = it }
                    Spacer(Modifier.height(12.dp))
                    Semana(dias, hoje, items, filtro,
                        onToggle = { item -> onSave(items.map { if (it.id == item.id) it.copy(feito = !it.feito) else it }) },
                        onEdit = { editando = it })
                }
            }
        }
    }
    if (novo) {
        Editor(Item(titulo = "", frente = Frente.PESSOAL, data = hoje), onDismiss = { novo = false },
            onSaveItem = { onSave(items + it); novo = false }, onDelete = null)
    }
    editando?.let { item ->
        Editor(item, onDismiss = { editando = null },
            onSaveItem = { novoItem -> onSave(items.map { if (it.id == item.id) novoItem else it }); editando = null },
            onDelete = { onSave(items.filter { it.id != item.id }); editando = null })
    }
}

@Composable
fun Semana(dias: List<LocalDate>, hoje: LocalDate, items: List<Item>, filtro: Frente?,
           onToggle: (Item) -> Unit, onEdit: (Item) -> Unit) {
    val nomes = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    BoxWithConstraints {
        if (maxWidth > 700.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dias.forEachIndexed { i, dia ->
                    Dia(nomes[i], dia, hoje, items.filter { it.data == dia && (filtro == null || it.frente == filtro) },
                        Modifier.weight(1f), onToggle, onEdit)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                dias.forEachIndexed { i, dia ->
                    Dia(nomes[i], dia, hoje, items.filter { it.data == dia && (filtro == null || it.frente == filtro) },
                        Modifier.fillMaxWidth(), onToggle, onEdit)
                }
            }
        }
    }
}

@Composable
fun Dia(nome: String, dia: LocalDate, hoje: LocalDate, doDia: List<Item>, modifier: Modifier,
        onToggle: (Item) -> Unit, onEdit: (Item) -> Unit) {
    val sabado = dia.dayOfWeek == DayOfWeek.SATURDAY
    val ehHoje = dia == hoje
    Card(modifier, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor =
            if (ehHoje) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface),
        border = if (ehHoje) CardDefaults.outlinedCardBorder() else null) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nome, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(dia.dayOfMonth.toString(), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                if (ehHoje) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFC9A961)))
                }
            }
            Spacer(Modifier.height(8.dp))
            if (sabado) {
                Text("Descanso", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
            }
            doDia.filter { !(sabado && it.titulo == "Descanso") }
                .sortedWith(compareBy({ it.feito }, { it.hora }))
                .forEach { item -> Linha(item, onToggle, onEdit) }
            if (doDia.isEmpty() && !sabado) {
                Text("Livre", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .45f))
            }
        }
    }
}

@Composable
fun Linha(item: Item, onToggle: (Item) -> Unit, onEdit: (Item) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onEdit(item) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape)
            .background(if (item.feito) item.frente.cor else Color.Transparent)
            .clickable { onToggle(item) }, Alignment.Center) {
            if (item.feito) Icon(Icons.Default.Check, "Feito", tint = Color.White, modifier = Modifier.size(20.dp))
            else Box(Modifier.size(18.dp).clip(CircleShape).background(item.frente.cor.copy(alpha = .35f)))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(item.titulo, style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (item.feito) TextDecoration.LineThrough else null,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (item.feito) .5f else 1f))
            val sub = listOf(item.hora, item.frente.label).filter { it.isNotBlank() }.joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f))
        }
    }
}

@Composable
fun Prazos(prazos: List<Item>, hoje: LocalDate, modifier: Modifier, onEdit: (Item) -> Unit) {
    val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    Card(modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Prazos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            if (prazos.isEmpty()) Text("Nada no radar", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
            prazos.forEach { p ->
                val dias = java.time.temporal.ChronoUnit.DAYS.between(hoje, p.data)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onEdit(p) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.titulo, style = MaterialTheme.typography.bodyMedium)
                        Text(p.data.format(fmt), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f))
                    }
                    Text(if (dias == 0L) "hoje" else "${dias}d", fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Editor(item: Item, onDismiss: () -> Unit, onSaveItem: (Item) -> Unit, onDelete: (() -> Unit)?) {
    var titulo by remember { mutableStateOf(item.titulo) }
    var frente by remember { mutableStateOf(item.frente) }
    var dataTxt by remember { mutableStateOf(item.data.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))) }
    var hora by remember { mutableStateOf(item.hora) }
    var nota by remember { mutableStateOf(item.nota) }
    var erro by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(if (item.titulo.isBlank()) "Novo item" else "Editar") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(titulo, { titulo = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(dataTxt, { dataTxt = it }, label = { Text("Data") },
                        placeholder = { Text("dd/mm/aaaa") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(hora, { hora = it }, label = { Text("Hora") },
                        placeholder = { Text("09:00") }, modifier = Modifier.weight(1f))
                }
                Text("Frente", style = MaterialTheme.typography.labelLarge)
                Frente.values().chunked(3).forEach { linha ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        linha.forEach { f ->
                            FilterChip(selected = frente == f, onClick = { frente = f },
                                label = { Text(f.label) }, modifier = Modifier.height(48.dp))
                        }
                    }
                }
                OutlinedTextField(nota, { nota = it }, label = { Text("Nota") }, modifier = Modifier.fillMaxWidth())
                if (erro.isNotBlank()) Text(erro, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val data = runCatching {
                    LocalDate.parse(dataTxt.trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                }.getOrNull()
                when {
                    titulo.isBlank() -> erro = "Falta o título"
                    data == null -> erro = "Data no formato dd/mm/aaaa"
                    else -> onSaveItem(item.copy(titulo = titulo.trim(), frente = frente, data = data,
                        hora = hora.trim(), nota = nota.trim()))
                }
            }, Modifier.height(48.dp)) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete, Modifier.height(48.dp)) {
                        Icon(Icons.Default.Delete, null); Spacer(Modifier.width(4.dp)); Text("Excluir")
                    }
                }
                TextButton(onClick = onDismiss, Modifier.height(48.dp)) { Text("Cancelar") }
            }
        })
}
