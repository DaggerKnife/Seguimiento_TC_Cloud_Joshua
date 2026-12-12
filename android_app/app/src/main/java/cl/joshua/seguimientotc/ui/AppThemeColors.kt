package cl.joshua.seguimientotc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

// Design System LCT + Seguimiento TC (Index2.html Sky 600 + Light Slate)
val BgPage = Color(0xFFF8FAFC)
val CardSurface = Color(0xFFFFFFFF)
val SurfaceMuted = Color(0xFFF1F5F9)
val CardBorder = Color(0xFFE2E8F0)
val BorderStrong = Color(0xFFCBD5E1)

val TextPrimary = Color(0xFF0F172A)
val TextSecondary = Color(0xFF475569)
val TextMuted = Color(0xFF64748B)

val BrandSky = Color(0xFF0284C7)       // Index2.html brand-500
val BrandSkyDark = Color(0xFF0369A1)   // Index2.html brand-600
val BrandNavy = Color(0xFF0F172A)
val BrandIndigo = Color(0xFF1E3A8A)

// Exact semantic colors matching notas.md & Index2.html
val StatePagadoFg = Color(0xFF0284C7)
val StatePagadoBg = Color(0xFFE0F2FE)
val StatePagadoBorder = Color(0xFFBAE6FD)

val StateAbonadoFg = Color(0xFF059669)
val StateAbonadoBg = Color(0xFFECFDF5)
val StateAbonadoBorder = Color(0xFFA7F3D0)

val StatePendienteFg = Color(0xFFD97706)
val StatePendienteBg = Color(0xFFFFFBEB)
val StatePendienteBorder = Color(0xFFFDE68A)

val StateAtrasadoFg = Color(0xFFDC2626)
val StateAtrasadoBg = Color(0xFFFEF2F2)
val StateAtrasadoBorder = Color(0xFFFECACA)

val StateFuturaFg = Color(0xFF7E22CE)
val StateFuturaBg = Color(0xFFFAF5FF)
val StateFuturaBorder = Color(0xFFE9D5FF)

val StateCanceladoFg = Color(0xFF111827)
val StateCanceladoBg = Color(0xFFE2E8F0)
val StateCanceladoBorder = Color(0xFFCBD5E1)

val StateDefaultFg = Color(0xFF475569)
val StateDefaultBg = Color(0xFFF1F5F9)
val StateDefaultBorder = Color(0xFFE2E8F0)

val ChartPalette = listOf(
    Color(0xFF0284C7),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFF8B5CF6),
    Color(0xFFEC4899),
    Color(0xFFEF4444),
    Color(0xFF14B8A6),
    Color(0xFF64748B)
)

data class StatusStyle(val bg: Color, val fg: Color, val border: Color)

fun statusStyleFor(state: String): StatusStyle {
    return when (state.trim().uppercase(Locale.ROOT)) {
        "PAGADO" -> StatusStyle(StatePagadoBg, StatePagadoFg, StatePagadoBorder)
        "ABONADO", "ABONO" -> StatusStyle(StateAbonadoBg, StateAbonadoFg, StateAbonadoBorder)
        "PENDIENTE" -> StatusStyle(StatePendienteBg, StatePendienteFg, StatePendienteBorder)
        "ATRASADO" -> StatusStyle(StateAtrasadoBg, StateAtrasadoFg, StateAtrasadoBorder)
        "FUTURA" -> StatusStyle(StateFuturaBg, StateFuturaFg, StateFuturaBorder)
        "CANCELADO", "ANULADO" -> StatusStyle(StateCanceladoBg, StateCanceladoFg, StateCanceladoBorder)
        else -> StatusStyle(StateDefaultBg, StateDefaultFg, StateDefaultBorder)
    }
}

val AppLightColors = lightColorScheme(
    primary = BrandSky,
    onPrimary = Color.White,
    primaryContainer = StatePagadoBg,
    onPrimaryContainer = BrandSkyDark,
    secondary = StateAbonadoFg,
    onSecondary = Color.White,
    secondaryContainer = StateAbonadoBg,
    onSecondaryContainer = StateAbonadoFg,
    tertiary = StateFuturaFg,
    onTertiary = Color.White,
    background = BgPage,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = CardBorder,
    outlineVariant = BorderStrong,
    error = StateAtrasadoFg,
    onError = Color.White
)

@Composable
fun appTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BrandSky,
    unfocusedBorderColor = BorderStrong,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = BrandSky,
    unfocusedLabelColor = TextMuted,
    focusedContainerColor = CardSurface,
    unfocusedContainerColor = CardSurface,
    cursorColor = BrandSky
)

@Composable
fun appChipColors(
    selectedBg: Color = BrandSky,
    selectedFg: Color = Color.White
): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = CardSurface,
    labelColor = TextSecondary,
    iconColor = TextMuted,
    selectedContainerColor = selectedBg,
    selectedLabelColor = selectedFg,
    selectedLeadingIconColor = selectedFg
)

@Composable
fun appChipBorder(selected: Boolean, selectedColor: Color = BrandSky): BorderStroke =
    BorderStroke(1.dp, if (selected) selectedColor else CardBorder)

@Composable
fun StatusPill(
    text: String,
    bg: Color,
    fg: Color,
    borderColor: Color = bg,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1
        )
    }
}
