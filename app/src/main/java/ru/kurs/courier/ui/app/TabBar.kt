package ru.kurs.courier.ui.app

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.kurs.courier.R
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.KursDimens
import ru.kurs.courier.core.ui.topLine

/** Вкладка нижней панели. */
enum class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    ROUTE(Destinations.ROUTE, R.string.tab_route, KursIcons.Route),
    ORDERS(Destinations.ORDERS, R.string.tab_orders, KursIcons.Box),
    SHIFT(Destinations.SHIFT, R.string.tab_shift, KursIcons.Clock),
}

/** Нижняя панель вкладок; зелёная черта переезжает к выбранной вкладке. */
@Composable
fun TabBar(selected: Tab, unseenOrders: Int, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val colors = Kurs.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.background)
            .topLine(colors.line)
            .navigationBarsPadding(),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(KursDimens.tabBarHeight)) {
            val itemWidth = maxWidth / Tab.entries.size
            val indicatorX by animateDpAsState(
                targetValue = itemWidth * selected.ordinal + (itemWidth - INDICATOR_WIDTH) / 2,
                animationSpec = tween(INDICATOR_MS, easing = FastOutSlowInEasing),
                label = "tabIndicator",
            )
            Box(Modifier.offset(x = indicatorX).width(INDICATOR_WIDTH).height(2.dp).background(colors.accent))
            Row(Modifier.fillMaxSize()) {
                Tab.entries.forEach { tab ->
                    TabItem(tab, tab == selected, if (tab == Tab.ORDERS) unseenOrders else 0, { onSelect(tab) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Иконка и подпись вкладки, у заказов — счётчик новых. */
@Composable
private fun TabItem(tab: Tab, selected: Boolean, badge: Int, onClick: () -> Unit, modifier: Modifier) {
    val colors = Kurs.colors
    val iconColor by animateColorAsState(if (selected) colors.accent else colors.textDim, label = "tabIcon")
    val textColor by animateColorAsState(if (selected) colors.text else colors.textDim, label = "tabText")
    Box(modifier.fillMaxHeight().clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(tab.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = iconColor)
            Text(stringResource(tab.label).uppercase(), style = Kurs.type.label, color = textColor)
        }
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .offset(x = 14.dp)
                    .height(16.dp)
                    .widthIn(min = 16.dp)
                    .background(colors.server, CircleShape)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge.toString(), style = Kurs.type.mono.copy(fontSize = Kurs.type.label.fontSize), color = Color.White)
            }
        }
    }
}

private val INDICATOR_WIDTH = 34.dp
private const val INDICATOR_MS = 400
