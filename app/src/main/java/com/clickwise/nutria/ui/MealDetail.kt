package com.clickwise.nutria.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clickwise.nutria.Meal
import com.clickwise.nutria.R
import com.clickwise.nutria.loadPhoto
import com.clickwise.nutria.macroPercents
import com.clickwise.nutria.ui.theme.CarbsColor
import com.clickwise.nutria.ui.theme.Card
import com.clickwise.nutria.ui.theme.FatColor
import com.clickwise.nutria.ui.theme.ProteinColor
import com.clickwise.nutria.ui.theme.TextSecondary
import com.clickwise.nutria.ui.theme.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId

/** Resultado de leer una foto: [image] es null si no hay. */
internal class LoadedPhoto(val image: ImageBitmap?)

/** Lee la foto en segundo plano; null mientras tanto. Ligado a [file] para no enseñar la de otra comida. */
@Composable
internal fun rememberPhoto(file: File, minSide: Int? = null): LoadedPhoto? {
    var photo by remember(file) { mutableStateOf<LoadedPhoto?>(null) }
    LaunchedEffect(file) {
        photo = LoadedPhoto(withContext(Dispatchers.IO) { loadPhoto(file, minSide)?.asImageBitmap() })
    }
    return photo
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MealDetailSheet(meal: Meal, photoFile: File, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Card,
        contentColor = Color.White,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val photo = rememberPhoto(photoFile)
            val image = photo?.image
            if (image != null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(
                        image, "Foto de ${meal.name}",
                        Modifier
                            .heightIn(max = 320.dp)
                            .aspectRatio(image.width.toFloat() / image.height)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }
            } else if (photo != null) {
                Text("Esta comida no tiene foto guardada en este móvil", color = TextSecondary, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    meal.name, Modifier.weight(1f).semantics { heading() },
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                )
                Text(
                    meal.eatenAt.atZone(ZoneId.systemDefault()).format(timeFormat),
                    Modifier.padding(start = 8.dp), color = TextSecondary,
                )
            }
            Text("${meal.calories} kcal", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)
            val (protein, carbs, fat) = macroPercents(meal.proteinG, meal.carbsG, meal.fatG)
            MacroRow("Proteínas", meal.proteinG, protein, R.drawable.ic_protein, ProteinColor)
            MacroRow("Carbohidratos", meal.carbsG, carbs, R.drawable.ic_carbs, CarbsColor)
            MacroRow("Grasas", meal.fatG, fat, R.drawable.ic_fat, FatColor)
            if (meal.description.isNotBlank()) {
                Text("Descripción", Modifier.semantics { heading() }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(meal.description)
            }
        }
    }
}

@Composable
private fun MacroRow(name: String, grams: Int, percent: Int, @DrawableRes icon: Int, color: Color) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(8.dp))
            Text(name, Modifier.weight(1f))
            Text("$grams g · $percent % de las calorías", color = TextSecondary, fontSize = 13.sp)
        }
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = color,
            trackColor = Track,
            drawStopIndicator = {},
        )
    }
}
