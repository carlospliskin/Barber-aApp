package com.barberia.feature.news.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsFailure
import com.barberia.feature.news.domain.NewsItem
import com.barberia.feature.news.domain.NewsLimits
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.koin.androidx.compose.koinViewModel

/** ZONA-1: todas las barberías van en hora del centro. */
private val ZONE = ZoneId.of("America/Mexico_City")
private val DATE = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es-MX"))

private fun NewsItem.dateLabel(): String = DATE.format(at.atZone(ZONE))

/** NEWS-1: la campanita del inicio (cliente o dueño), con cuántas noticias no ha visto. */
@Composable
fun NewsBell(audience: NewsAudience, onOpen: () -> Unit, viewModel: NewsViewModel = koinViewModel(key = "news_bell_${audience.docId}")) {
    LaunchedEffect(audience) { viewModel.onIntent(NewsIntent.Watch(audience)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    NewsBellIcon(state.feed.unread, onOpen)
}

@Composable
fun NewsBellIcon(unread: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (unread > 0) pluralStringResource(R.plurals.news_bell_unread, unread, unread) else stringResource(R.string.news_bell)
    IconButton(onClick = onOpen, modifier = modifier.semantics { contentDescription = label }) {
        BadgedBox(badge = { if (unread > 0) Badge { Text(if (unread > 9) "9+" else unread.toString()) } }) {
            Icon(Icons.Filled.Notifications, contentDescription = null)
        }
    }
}

/** NEWS-1: la lista de noticias; al abrirla la campanita queda en cero. */
@Composable
fun NewsRoute(audience: NewsAudience, onBack: () -> Unit, viewModel: NewsViewModel = koinViewModel(key = "news_list_${audience.docId}")) {
    LaunchedEffect(audience) {
        viewModel.onIntent(NewsIntent.Watch(audience))
        viewModel.onIntent(NewsIntent.MarkSeen)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    NewsScreen(state, onBack)
}

@Composable
fun NewsScreen(state: NewsState, onBack: () -> Unit) {
    Scaffold(topBar = { BarberTopBar(stringResource(R.string.news_title), onBack) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.feed.items.isEmpty()) {
                Text(stringResource(R.string.news_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.feed.items.forEach { n -> NewsCard(n) }
        }
    }
}

@Composable
private fun NewsCard(n: NewsItem, onDelete: (() -> Unit)? = null) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(n.body, style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.news_from, n.dateLabel()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            onDelete?.let {
                val label = stringResource(R.string.news_vendor_delete, n.title)
                IconButton(onClick = it, modifier = Modifier.semantics { contentDescription = label }) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                }
            }
        }
    }
}

/** NEWS-1: el panel del CEO para escribir y mandar noticias. */
@Composable
fun VendorNewsRoute(onBack: () -> Unit, viewModel: VendorNewsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    VendorNewsScreen(state, viewModel::onIntent, onBack)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VendorNewsScreen(state: VendorNewsState, onIntent: (VendorNewsIntent) -> Unit, onBack: () -> Unit) {
    Scaffold(topBar = { BarberTopBar(stringResource(R.string.news_vendor_title), onBack) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.news_vendor_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BarberTextField(state.title, { onIntent(VendorNewsIntent.TitleChanged(it)) }, stringResource(R.string.news_vendor_field_title))
            BarberTextField(state.body, { onIntent(VendorNewsIntent.BodyChanged(it)) }, stringResource(R.string.news_vendor_field_body))
            Text(
                stringResource(R.string.news_vendor_count, state.body.length, NewsLimits.MAX_BODY),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.End)
            )
            Text(stringResource(R.string.news_vendor_to), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NewsAudience.entries.forEach { a ->
                    BarberChip(a.label(), a in state.audiences, { onIntent(VendorNewsIntent.ToggleAudience(a)) })
                }
            }
            BarberButton(stringResource(R.string.news_vendor_send), {
                onIntent(VendorNewsIntent.Send)
            }, enabled = state.canSend, isLoading = state.sending)
            if (state.sent) Text(stringResource(R.string.news_vendor_sent), color = MaterialTheme.colorScheme.primary)
            BarberFailureDialog(state.failure, { onIntent(VendorNewsIntent.DismissFailure) }) { stringResource(it.messageRes()) }
            SentList(NewsAudience.CLIENTS, state.clients, onIntent)
            SentList(NewsAudience.OWNERS, state.owners, onIntent)
        }
    }
}

@Composable
private fun SentList(audience: NewsAudience, items: List<NewsItem>, onIntent: (VendorNewsIntent) -> Unit) {
    Text(
        stringResource(R.string.news_vendor_sent_to, audience.label()),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp)
    )
    if (items.isEmpty()) {
        Text(stringResource(R.string.news_vendor_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    items.forEach { n -> NewsCard(n) { onIntent(VendorNewsIntent.Delete(audience, n.id)) } }
}

@Composable
private fun NewsAudience.label(): String = stringResource(
    when (this) {
        NewsAudience.CLIENTS -> R.string.news_audience_clients
        NewsAudience.OWNERS -> R.string.news_audience_owners
    }
)

private fun NewsFailure.messageRes(): Int = when (this) {
    NewsFailure.InvalidTitle -> R.string.news_error_title
    NewsFailure.InvalidBody -> R.string.news_error_body
    NewsFailure.NoAudience -> R.string.news_error_audience
    NewsFailure.NoAccess -> R.string.news_error_access
    NewsFailure.Network -> R.string.news_error_network
}
