// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import mozilla.components.compose.base.EtesianSquircle
import mozilla.components.feature.top.sites.TopSite
import org.mozilla.fenix.R
import org.mozilla.fenix.compose.ContextualMenu
import org.mozilla.fenix.compose.Favicon
import org.mozilla.fenix.compose.MenuItem
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.home.collections.Collections
import org.mozilla.fenix.home.collections.CollectionsState
import org.mozilla.fenix.home.collections.migration.CollectionsMigrationCardAction
import org.mozilla.fenix.home.interactor.HomepageInteractor
import org.mozilla.fenix.home.recentsyncedtabs.RecentSyncedTab
import org.mozilla.fenix.home.recenttabs.RecentTab
import org.mozilla.fenix.home.recentvisits.RecentlyVisitedItem.RecentHistoryGroup
import org.mozilla.fenix.home.recentvisits.RecentlyVisitedItem.RecentHistoryHighlight
import org.mozilla.fenix.home.store.HomepageState
import org.mozilla.fenix.home.store.RecentSyncedTabSectionState
import org.mozilla.fenix.home.topsites.getMenuItems
import org.mozilla.fenix.home.ui.HomepageTestTag.HOMEPAGE

private const val SITES = 8

/** One line of a list: what it says and what it does. */
private class Entry(
    val title: String,
    val url: String,
    val onClick: () -> Unit,
    val menu: @Composable () -> List<MenuItem>,
)

/**
 * The start page as on the N9: "Top sites" in huge type, then the bookmarks as a list. Takes the place of upstream's
 * Homepage, with the same arguments, and shows the same data; what the user turns off in the settings stays away.
 */
@Composable
internal fun EtesianHomepage(
    state: HomepageState,
    interactor: HomepageInteractor,
    @Suppress("UNUSED_PARAMETER") onCollectionsMigrationCardAction: (CollectionsMigrationCardAction) -> Unit,
    @Suppress("UNUSED_PARAMETER") onTopSitesItemBound: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onMiddleSearchBarVisibilityChanged: (isVisible: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
                .testTag(HOMEPAGE)
                .pointerInput(state.isSearchInProgress) {
                    if (state.isSearchInProgress) {
                        awaitEachGesture {
                            awaitFirstDown(false, PointerEventPass.Initial)
                            interactor.onHomeContentFocusedWhileSearchIsActive()
                        }
                    }
                }
                .verticalScroll(rememberScrollState()),
    ) {
        if (!state.firstFrameDrawn) return@Column
        when (state) {
            is HomepageState.Private -> PrivatePage(interactor)
            is HomepageState.Normal -> NormalPage(state, interactor)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NormalPage(state: HomepageState.Normal, interactor: HomepageInteractor) {
    val showsTopSites = LocalContext.current.components.settings.showTopSitesFeature
    val sites = if (showsTopSites) topSites(state, interactor) else emptyList()
    val bookmarks = state.bookmarks.orEmpty().mapNotNull { bookmark ->
        val url = bookmark.url ?: return@mapNotNull null
        Entry(bookmark.title.orUrl(url), url, { interactor.onBookmarkClicked(bookmark) }) {
            listOf(
                openPrivately(url, interactor),
                MenuItem(stringResource(R.string.home_bookmarks_menu_item_remove)) {
                    interactor.onBookmarkRemoved(bookmark)
                },
            )
        }
    }
    val recent = continueWith(state, interactor)
    val visited = visited(state, interactor)
    val collections = state.collectionsState as? CollectionsState.Content

    if (sites.isEmpty() && bookmarks.isEmpty() && recent.isEmpty() && visited.isEmpty() && collections == null) {
        EmptyPage()
        return
    }
    if (sites.isNotEmpty()) {
        SmallHeader(stringResource(R.string.homepage_shortcuts_title))
        HugeList(sites)
    }
    CardList(stringResource(R.string.home_bookmarks_title), bookmarks)
    CardList(stringResource(R.string.recent_tabs_header_2), recent)
    CardList(stringResource(R.string.history_metadata_header_2), visited)
    if (collections != null) {
        ListTitle(stringResource(R.string.collections_header))
        Collections(
            modifier = Modifier.padding(horizontal = 16.dp),
            collections = collections.collections,
            expandedCollections = collections.expandedCollections,
            showAddTabToCollection = collections.showSaveTabsToCollection,
            interactor = interactor,
        )
    }
}

/** The sites the user pinned, then the bookmarks, then the most visited ones, each of those sites once. */
private fun topSites(state: HomepageState.Normal, interactor: HomepageInteractor): List<Entry> {
    val sites = state.topSiteState?.topSites.orEmpty()
    fun entry(site: TopSite) =
        Entry(
            title = site.title.orUrl(site.url),
            url = site.url,
            onClick = { interactor.onSelectTopSite(site, sites.indexOf(site)) },
            menu = {
                getMenuItems(
                    topSite = site,
                    onOpenInPrivateTabClicked = interactor::onOpenInPrivateTabClicked,
                    onEditTopSiteClicked = interactor::onEditTopSiteClicked,
                    onRemoveTopSiteClicked = interactor::onRemoveTopSiteClicked,
                    onSettingsClicked = interactor::onSettingsClicked,
                    onSponsorPrivacyClicked = interactor::onSponsorPrivacyClicked,
                )
            },
        )
    val (visited, pinned) = sites.partition { it is TopSite.Frecent }
    val bookmarked = state.bookmarks.orEmpty().mapNotNull { bookmark ->
        val url = bookmark.url ?: return@mapNotNull null
        Entry(bookmark.title.orUrl(url), url, { interactor.onBookmarkClicked(bookmark) }) {
            listOf(openPrivately(url, interactor))
        }
    }
    val chosen = (pinned.map(::entry) + bookmarked).distinctBy { it.url.removeSuffix("/") }
    val known = chosen.map { host(it.url) }.toSet()
    return (chosen + visited.map(::entry).distinctBy { host(it.url) }.filterNot { host(it.url) in known }).take(SITES)
}

private fun continueWith(state: HomepageState.Normal, interactor: HomepageInteractor): List<Entry> {
    val tabs = state.recentTabs.orEmpty().filterIsInstance<RecentTab.Tab>().map { tab ->
        val content = tab.state.content
        Entry(content.title.orUrl(content.url), content.url, { interactor.onRecentTabClicked(tab.state.id) }) {
            listOf(MenuItem(stringResource(R.string.recent_tab_menu_item_remove)) { interactor.onRemoveRecentTab(tab) })
        }
    }
    val synced: RecentSyncedTab? = (state.recentSyncedTabSectionState as? RecentSyncedTabSectionState.Visible)?.tab
    if (state.recentTabs == null || synced == null) return tabs
    return tabs +
        Entry(synced.title.orUrl(synced.url), synced.url, { interactor.onRecentSyncedTabClicked(synced) }) {
            listOf(
                MenuItem(stringResource(R.string.recent_synced_tab_menu_item_remove)) {
                    interactor.onRemovedRecentSyncedTab(synced)
                }
            )
        }
}

private fun visited(state: HomepageState.Normal, interactor: HomepageInteractor): List<Entry> =
    state.recentlyVisited.orEmpty().map { item ->
        when (item) {
            is RecentHistoryHighlight ->
                Entry(item.title.orUrl(item.url), item.url, { interactor.onRecentHistoryHighlightClicked(item) }) {
                    listOf(
                        MenuItem(stringResource(R.string.recently_visited_menu_item_remove)) {
                            interactor.onRemoveRecentHistoryHighlight(item.url)
                        }
                    )
                }
            is RecentHistoryGroup ->
                Entry(
                    item.title,
                    item.historyMetadata.firstOrNull()?.key?.url.orEmpty(),
                    { interactor.onRecentHistoryGroupClicked(item) },
                ) {
                    listOf(
                        MenuItem(stringResource(R.string.recently_visited_menu_item_remove)) {
                            interactor.onRemoveRecentHistoryGroup(item.title)
                        }
                    )
                }
        }
    }

@Composable
private fun openPrivately(url: String, interactor: HomepageInteractor) =
    MenuItem(stringResource(R.string.bookmark_menu_open_in_private_tab_button)) {
        interactor.onOpenInPrivateTabClicked(TopSite.Frecent(id = null, title = null, url = url, createdAt = null))
    }

private fun host(url: String) = url.toUri().host?.removePrefix("www.") ?: url

/** A page without a title is known by its host, which upstream then has as its title. */
private fun String?.orUrl(url: String) = takeUnless { it.isNullOrBlank() || it == url.toUri().host } ?: host(url)

/** Private browsing: the same page, with what it does and does not do in place of the sites. */
@Composable
private fun PrivatePage(interactor: HomepageInteractor) {
    SmallHeader(stringResource(R.string.etesian_private_browsing))
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright)) {
        HugeText(stringResource(R.string.felt_privacy_desc_card_title), maxLines = Int.MAX_VALUE)
    }
    Text(
        text = stringResource(R.string.felt_privacy_info_card_subtitle_3, stringResource(R.string.app_name)),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    )
    Text(
        text = stringResource(R.string.felt_privacy_info_card_subtitle_link_text),
        modifier =
            Modifier.combinedClickable(onClick = interactor::onLearnMoreClicked)
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        color = MaterialTheme.colorScheme.primary,
        style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    )
}

/** Before the first visit: huge, thin and grey, as the N9's own apps say that there is nothing yet. */
@Composable
private fun EmptyPage() {
    val height = LocalConfiguration.current.screenHeightDp.dp
    Box(Modifier.fillMaxWidth().heightIn(min = height * 0.7f).padding(horizontal = 24.dp), Alignment.Center) {
        Text(
            text = stringResource(R.string.etesian_no_sites_yet),
            color = MaterialTheme.colorScheme.outline,
            style =
                TextStyle(
                    fontSize = 44.sp,
                    lineHeight = 50.sp,
                    fontWeight = FontWeight.Light,
                    textAlign = TextAlign.Center,
                ),
        )
    }
}

/** Small and bold at the right, after a hairline. */
@Composable
private fun SmallHeader(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = text,
            modifier = Modifier.semantics { heading() },
            color = MaterialTheme.colorScheme.onSurface,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun HugeList(entries: List<Entry>) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright)) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Touchable(entry) { HugeText(entry.title, maxLines = 2) }
        }
    }
}

@Composable
private fun HugeText(text: String, maxLines: Int) {
    val first = text.trim().substringBefore(' ')
    Text(
        text =
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(first) }
                append(text.trim().removePrefix(first))
            },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light),
    )
}

@Composable
private fun ListTitle(text: String) {
    Text(
        text = text,
        modifier =
            Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Light),
    )
}

/** A titled list on a card: icon, title and address. Not there at all if it has nothing in it. */
@Composable
private fun CardList(title: String, entries: List<Entry>) {
    if (entries.isEmpty()) return
    ListTitle(title)
    Column(
        Modifier.padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceBright)
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Touchable(entry) {
                Row(
                    modifier =
                        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Favicon(url = entry.url, size = 32.dp, shape = EtesianSquircle)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = entry.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontSize = 18.sp),
                        )
                        Text(
                            text = entry.url,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontSize = 14.sp),
                        )
                    }
                }
            }
        }
    }
}

/** Opens at a tap; a long press, or a right click, shows what else can be done with it. */
@Suppress("DEPRECATION") // upstream's own start page uses this menu too
@Composable
private fun Touchable(entry: Entry, content: @Composable () -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = entry.onClick, onLongClick = { showMenu = true })
            .onRightClick { showMenu = true }
    ) {
        content()
        if (showMenu) {
            ContextualMenu(menuItems = entry.menu(), showMenu = true, onDismissRequest = { showMenu = false })
        }
    }
}

private fun Modifier.onRightClick(action: () -> Unit) =
    pointerInput(action) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press &&
                    event.buttons.isSecondaryPressed) {
                    event.changes.forEach { it.consume() }
                    action()
                }
            }
        }
    }
