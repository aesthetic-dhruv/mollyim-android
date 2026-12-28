package org.signal.registration.screens.phonenumber

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.signal.registration.baatcheet.EmailOtpLoginActivity

/** Email option on the phone-number screen, in the same style as the rest of registration. */
@Composable
fun MelloLoginExtras() {
  val context = LocalContext.current
  Spacer(modifier = Modifier.height(24.dp))
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    HorizontalDivider(modifier = Modifier.weight(1f))
    Text(
      text = "or",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    HorizontalDivider(modifier = Modifier.weight(1f))
  }
  Spacer(modifier = Modifier.height(16.dp))
  Button(
    onClick = { context.startActivity(Intent(context, EmailOtpLoginActivity::class.java)) },
    colors = ButtonDefaults.buttonColors(
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ),
    modifier = Modifier
      .fillMaxWidth()
      .height(52.dp)
  ) {
    Text(text = "Continue with email")
  }
}
