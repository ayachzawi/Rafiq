package com.ayach.rafiq.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(containerColor = if (danger) C.Error else C.Navy, contentColor = Color.White),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White) }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, C.Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = C.Card, contentColor = C.Ink),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) { Text(text, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
fun SectionCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(C.Card, CardShape)
            .border(1.dp, C.Line, CardShape)
            .padding(Margin)
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 10.dp))
        }
        content()
    }
}

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    hidden: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    ltr: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                textDirection = if (ltr) androidx.compose.ui.text.style.TextDirection.Ltr
                else androidx.compose.ui.text.style.TextDirection.Content
            ),
            visualTransformation = if (hidden) androidx.compose.ui.text.input.PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = keyboard,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = C.Accent, unfocusedBorderColor = C.Line,
                focusedContainerColor = C.Sheet, unfocusedContainerColor = C.Sheet,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelMedium, modifier = modifier.padding(top = 6.dp))
}
