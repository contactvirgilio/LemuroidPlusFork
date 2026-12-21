package com.swordfish.lemuroid.app.mobile.feature.systems

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import com.swordfish.lemuroid.app.mobile.feature.main.rememberVerticalBar
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidEmptyView
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidSystemCard
import com.swordfish.lemuroid.app.shared.systems.MetaSystemInfo

@Composable
fun MetaSystemsScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: MetaSystemsViewModel,
) {
    val metaSystems = viewModel.availableMetaSystems.collectAsState(emptyList())
    MetaSystemsScreen(
        modifier = modifier,
        metaSystems = metaSystems.value,
        onSystemClicked = { navController.navigate("systems/${it.metaSystem.name}") },
        onAllSystemsClicked = { navController.navigate("systems/$ALL_SYSTEMS_ID") },
    )
}

@Composable
private fun MetaSystemsScreen(
    modifier: Modifier = Modifier,
    metaSystems: List<MetaSystemInfo>,
    onSystemClicked: (MetaSystemInfo) -> Unit,
    onAllSystemsClicked: () -> Unit,
) {
    if (metaSystems.isEmpty()) {
        LemuroidEmptyView()
        return
    }

    // Pixel style (owner, 2026-12-21): list plus the chosen system's controller.
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()) {
        val context = androidx.compose.ui.platform.LocalContext.current
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelSystemsList(
            modifier = modifier,
            systems = metaSystems,
            allSystemsName = if (metaSystems.size > 1) context.getString(com.swordfish.lemuroid.R.string.title_all_systems) else null,
            onSystemClick = onSystemClicked,
            onAllSystemsClick = onAllSystemsClicked,
        )
        return
    }

    // Text style (owner, 2026-12-18): each system's full name in a pill of its colour.
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberTextStyle()) {
        val context = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.foundation.lazy.LazyColumn(modifier = modifier.fillMaxSize()) {
            if (metaSystems.size > 1) {
                item(key = ALL_SYSTEMS_ID) {
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextSystemRow(
                        name = context.getString(com.swordfish.lemuroid.R.string.title_all_systems),
                        count = metaSystems.sumOf { it.count },
                        pillColor = androidx.compose.ui.graphics.Color(0xFFE8E8E0),
                        textColor = androidx.compose.ui.graphics.Color(0xFF1C1C1C),
                        monospace = true,
                        onClick = onAllSystemsClicked,
                    )
                }
            }
            items(metaSystems.size, key = { metaSystems[it].metaSystem }) { index ->
                val system = metaSystems[index]
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextMetaSystemRow(system = system, onClick = { onSystemClicked(system) })
            }
        }
        return
    }

    // The vertical layout shows small system tiles, so more fit on the RPC's 4:3 screen.
    val vertical = rememberVerticalBar()
    LazyVerticalGrid(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(if (vertical) 12.dp else 16.dp),
        columns = GridCells.Adaptive(if (vertical) 88.dp else 116.dp),
        horizontalArrangement = Arrangement.spacedBy(if (vertical) 12.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (vertical) 12.dp else 16.dp),
    ) {
        // "All systems" first, when there is more than one system (owner, 2026-11-27).
        if (metaSystems.size > 1) {
            item(key = ALL_SYSTEMS_ID) {
                AllSystemsCard(modifier = Modifier.animateItem(), systems = metaSystems, onClick = onAllSystemsClicked)
            }
        }
        items(metaSystems.size, key = { metaSystems[it].metaSystem }) { index ->
            val system = metaSystems[index]
            LemuroidSystemCard(
                modifier = Modifier.animateItem(),
                system = system,
                onClick = { onSystemClicked(system) },
            )
        }
    }
}
