package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.AppStrings
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings

const val DEVELOPER_NAME = "محمد السيد عبدالله"
const val DEVELOPER_EMAIL = "mohamed.elsayed.abdullah92@gmail.com"

@Composable
fun DeveloperInfoDialog(
  onDismiss: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val context = LocalContext.current
  val appName = stringResource(R.string.app_name)

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = palette.dialogBg,
      border = BorderStroke(1.dp, palette.cardTopHighlight),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("developer_info_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(palette.cyan.copy(alpha = if (palette.isLight) 0.14f else 0.18f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Code,
            contentDescription = s.devDialogTitle,
            tint = palette.cyan,
            modifier = Modifier.size(28.dp),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = s.devDialogTitle,
            style = MaterialTheme.typography.titleMedium.copy(
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
            ),
            textAlign = TextAlign.Center,
          )
          Text(
            text = appName,
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = JetBrainsMonoFontFamily,
              color = palette.amber,
              fontWeight = FontWeight.Bold,
            ),
          )
        }

        DeckDisplayWell(cornerRadius = 14.dp) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = palette.cyan,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = s.devLabel,
                  style = MaterialTheme.typography.labelSmall.copy(color = palette.textMuted),
                )
                Text(
                  text = DEVELOPER_NAME,
                  style = MaterialTheme.typography.titleSmall.copy(
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              }
            }

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.border.copy(alpha = 0.45f)),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Email,
                contentDescription = null,
                tint = palette.amber,
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = s.emailLabel,
                  style = MaterialTheme.typography.labelSmall.copy(color = palette.textMuted),
                )
                LtrContent {
                  Text(
                    text = DEVELOPER_EMAIL,
                    style = MaterialTheme.typography.labelMedium.copy(
                      fontFamily = JetBrainsMonoFontFamily,
                      color = palette.cyan,
                      fontSize = 11.5.sp,
                    ),
                  )
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              openEmailClient(context, appName, s, onShowMessage)
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = palette.cyan,
              contentColor = palette.onCyan,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("developer_email_btn"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Email,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = s.emailBtn,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
          }

          FilledTonalButton(
            onClick = {
              copyEmailToClipboard(context)
              onShowMessage(s.emailCopiedToast)
              onDismiss()
            },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = palette.chipInactiveFill,
              contentColor = palette.textPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("developer_copy_email_btn"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentCopy,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = s.copyEmailBtn,
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }

        TextButton(
          onClick = onDismiss,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("developer_dialog_close_btn"),
        ) {
          Text(
            text = s.closeBtn,
            style = MaterialTheme.typography.labelLarge.copy(color = palette.textSecondary),
          )
        }
      }
    }
  }
}

private fun openEmailClient(
  context: Context,
  appName: String,
  s: AppStrings,
  onShowMessage: (String) -> Unit,
) {
  val intent = Intent(Intent.ACTION_SENDTO).apply {
    data = Uri.parse("mailto:$DEVELOPER_EMAIL")
    putExtra(Intent.EXTRA_SUBJECT, "${s.emailSubjectPrefix}$appName")
  }
  try {
    context.startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    copyEmailToClipboard(context)
    onShowMessage(s.noEmailAppToast)
    Toast.makeText(context, s.noEmailAppToast, Toast.LENGTH_SHORT).show()
  }
}

private fun copyEmailToClipboard(context: Context) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  val clip = ClipData.newPlainText("Developer Email", DEVELOPER_EMAIL)
  clipboard?.setPrimaryClip(clip)
}
