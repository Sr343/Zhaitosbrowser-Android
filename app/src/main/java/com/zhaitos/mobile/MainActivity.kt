package com.zhaitos.mobile

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView

private const val BLANK = "about:blank"
private const val MAX_TABS = 12

private object Engine {
    private var instance: GeckoRuntime? = null
    fun runtime(context: Context): GeckoRuntime = instance ?: GeckoRuntime.create(context.applicationContext).also { instance = it }
}

private class Tab(val id: Int, val privateMode: Boolean, initial: Entry?) {
    val session = GeckoSession(GeckoSessionSettings.Builder().usePrivateMode(privateMode).build())
    var url by mutableStateOf(initial?.url ?: BLANK)
    var title by mutableStateOf(initial?.title.orEmpty())
    var back by mutableStateOf(false)
    var forward by mutableStateOf(false)
    var progress by mutableIntStateOf(0)
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var started = false
}

class MainActivity : ComponentActivity() {
    private val tabs = mutableStateListOf<Tab>()
    private var active by mutableStateOf<Tab?>(null)
    private var nextId = 0
    private lateinit var store: LocalStore
    private lateinit var view: GeckoView
    private var attached: Tab? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = LocalStore(this)
        view = GeckoView(this)
        store.read("tabs").take(MAX_TABS).forEach { tabs.add(makeTab(false, it)) }
        if (tabs.isEmpty()) tabs.add(makeTab(false, null))
        select(tabs.first())
        setContent { Browser() }
    }

    private fun makeTab(privateMode: Boolean, initial: Entry?): Tab {
        val tab = Tab(++nextId, privateMode, initial)
        tab.session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) { tab.back = canGoBack }
            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) { tab.forward = canGoForward }
            override fun onLocationChange(session: GeckoSession, url: String?, perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean) {
                if (url == BLANK || Address.isWeb(url)) tab.url = url ?: BLANK
            }
            override fun onLoadRequest(session: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<AllowOrDeny>? =
                if (request.uri == BLANK || Address.isWeb(request.uri)) null else GeckoResult.deny()
        }
        tab.session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) { tab.title = title.orEmpty() }
            override fun onCrash(session: GeckoSession) { tab.loading = false; tab.failed = true }
        }
        tab.session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (Address.isWeb(url)) tab.url = url
                tab.loading = true; tab.failed = false; tab.progress = 0
            }
            override fun onProgressChange(session: GeckoSession, progress: Int) { tab.progress = progress }
            override fun onPageStop(session: GeckoSession, success: Boolean) {
                tab.loading = false; tab.failed = !success
                if (success && !tab.privateMode && tab in tabs && Address.isWeb(tab.url)) {
                    store.visit(Entry(tab.url, tab.title)); saveTabs()
                }
            }
        }
        return tab
    }

    private fun select(tab: Tab) {
        if (attached !== tab) {
            if (attached != null) view.releaseSession()
            val needsLoad = !tab.session.isOpen
            if (needsLoad) tab.session.open(Engine.runtime(this))
            view.setSession(tab.session)
            attached = tab
            if (needsLoad) { tab.started = true; tab.session.loadUri(tab.url) }
        }
        active = tab
    }

    private fun addTab(privateMode: Boolean) {
        if (tabs.size >= MAX_TABS) { toast("Límite de $MAX_TABS pestañas en esta alfa."); return }
        makeTab(privateMode, null).also { tabs.add(it); select(it) }
    }

    private fun close(tab: Tab) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        if (attached === tab) { view.releaseSession(); attached = null }
        tabs.removeAt(index)
        if (tab.started && tab.session.isOpen) tab.session.close()
        if (tabs.isEmpty()) addTab(false)
        else if (active === tab) select(tabs[index.coerceAtMost(tabs.lastIndex)])
        saveTabs()
    }

    private fun saveTabs() = store.write("tabs", tabs.filterNot { it.privateMode }.map { Entry(it.url, it.title) })
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    override fun onStop() { saveTabs(); super.onStop() }
    override fun onDestroy() {
        if (attached != null) view.releaseSession()
        attached = null
        tabs.forEach { if (it.started && it.session.isOpen) it.session.close() }
        super.onDestroy()
    }

    @Composable private fun Browser() {
        val tab = active ?: return
        var menu by remember { mutableStateOf(false) }
        var panel by remember { mutableStateOf<String?>(null) }
        var entries by remember { mutableStateOf(emptyList<Entry>()) }
        var input by remember(tab.id, tab.url) { mutableStateOf(if (tab.url == BLANK) "" else tab.url) }
        val focus = LocalFocusManager.current
        fun navigate(raw: String) {
            val url = Address.resolve(raw)
            if (url == null) toast("Escribe una búsqueda o una dirección HTTP/HTTPS válida.")
            else {
                focus.clearFocus()
                if (!tab.session.isOpen) { view.releaseSession(); tab.session.open(Engine.runtime(this@MainActivity)); view.setSession(tab.session) }
                tab.session.loadUri(url)
            }
        }
        fun show(key: String) { entries = store.read(key); panel = key; menu = false }
        BackHandler(enabled = panel != null || tab.back || tab.privateMode || tabs.size > 1) {
            when { panel != null -> panel = null; tab.back -> tab.session.goBack(); else -> close(tab) }
        }
        MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFE0C8F4), background = Color(0xFF131018), surface = Color(0xFF211A28))) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.zhaid), contentDescription = null, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (tab.privateMode) "Zhaitos · Privada" else "Zhaitos Browser", modifier = Modifier.weight(1f))
                        TextButton(onClick = { panel = "tabs" }) { Text("Pestañas (${tabs.size})") }
                    }
                    if (tab.loading) LinearProgressIndicator(progress = { tab.progress.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth())
                    if (tab.failed) Text("No se pudo cargar la página. Prueba otra dirección o recarga.", Modifier.padding(12.dp))
                    AndroidView(factory = { view }, modifier = Modifier.weight(1f).fillMaxWidth())
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = input, onValueChange = { input = it.take(4096) }, modifier = Modifier.weight(1f),
                            label = { Text("Dirección o búsqueda") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigate(input) }))
                        TextButton(onClick = { navigate(input) }) { Text("Ir") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(onClick = { tab.session.goBack() }, enabled = tab.back) { Text("Atrás") }
                        TextButton(onClick = { tab.session.goForward() }, enabled = tab.forward) { Text("Adelante") }
                        TextButton(onClick = {
                            if (tab.session.isOpen) tab.session.reload()
                            else { view.releaseSession(); tab.session.open(Engine.runtime(this@MainActivity)); view.setSession(tab.session); tab.session.loadUri(tab.url) }
                        }) { Text("Recargar") }
                        Box {
                            TextButton(onClick = { menu = true }) { Text("Menú") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Nueva pestaña") }, onClick = { menu = false; addTab(false) })
                                DropdownMenuItem(text = { Text("Nueva pestaña privada") }, onClick = { menu = false; addTab(true) })
                                DropdownMenuItem(text = { Text("Guardar favorito") }, enabled = !tab.privateMode && Address.isWeb(tab.url), onClick = {
                                    store.write("favorites", listOf(Entry(tab.url, tab.title)) + store.read("favorites").filterNot { it.url == tab.url })
                                    menu = false; toast("Favorito guardado")
                                })
                                DropdownMenuItem(text = { Text("Favoritos") }, onClick = { show("favorites") })
                                DropdownMenuItem(text = { Text("Historial") }, onClick = { show("history") })
                            }
                        }
                    }
                }
            }
            val key = panel
            if (key != null) AlertDialog(onDismissRequest = { panel = null }, title = {
                Text(when (key) { "tabs" -> "Pestañas"; "history" -> "Historial"; else -> "Favoritos" })
            }, text = {
                LazyColumn(Modifier.heightIn(max = 350.dp)) {
                    if (key == "tabs") items(tabs, key = { it.id }) { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { select(t); panel = null }, modifier = Modifier.weight(1f)) {
                                Text((if (t.privateMode) "Privada · " else "") + t.title.ifBlank { if (t.url == BLANK) "Nueva pestaña" else t.url }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { close(t) }) { Text("Cerrar") }
                        }
                    } else {
                        if (entries.isEmpty()) item { Text("No hay entradas.") }
                        items(entries, key = { it.url }) { e ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { panel = null; navigate(e.url) }, modifier = Modifier.weight(1f)) {
                                    Text(e.title.ifBlank { e.url }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = { entries = entries.filterNot { it.url == e.url }; store.write(key, entries) }) { Text("Quitar") }
                            }
                        }
                    }
                }
            }, confirmButton = { TextButton(onClick = { panel = null }) { Text("Listo") } }, dismissButton = {
                if (key == "tabs") TextButton(onClick = { panel = null; addTab(false) }) { Text("Nueva pestaña") }
            })
        }
    }
}
