package com.cemcakmak.hydrotracker.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.utils.parseBody

/** Weight, height and city. Out-of-range numbers are reported as null (not used). */
@Composable
fun BodyFields(
    weight: Double?,
    heightCm: Double?,
    city: String,
    onWeight: (Double?) -> Unit,
    onHeight: (Double?) -> Unit,
    onCity: (String) -> Unit
) {
    var weightText by rememberSaveable { mutableStateOf(weight?.let(::plain).orEmpty()) }
    var heightText by rememberSaveable { mutableStateOf(heightCm?.let(::plain).orEmpty()) }
    var cityText by rememberSaveable { mutableStateOf(city) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = weightText,
            onValueChange = { weightText = it; onWeight(parseBody(it, 30.0, 250.0)) },
            label = { Text(stringResource(R.string.body_weight_label)) },
            isError = weightText.isNotBlank() && parseBody(weightText, 30.0, 250.0) == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = heightText,
            onValueChange = { heightText = it; onHeight(parseBody(it, 120.0, 230.0)) },
            label = { Text(stringResource(R.string.body_height_label)) },
            isError = heightText.isNotBlank() && parseBody(heightText, 120.0, 230.0) == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = cityText,
            onValueChange = { cityText = it.take(60); onCity(cityText) },
            label = { Text(stringResource(R.string.body_city_label)) },
            supportingText = { Text(stringResource(R.string.body_city_hint)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
    }
}

private fun plain(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
