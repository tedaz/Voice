package voice.features.folderPicker.addcontent

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import voice.core.logging.api.Logger
import voice.core.strings.R as StringsR
import voice.core.ui.OnboardingButton
import voice.features.folderPicker.folderPicker.FileTypeSelection

/**
 * Picking a folder is the way to go: it can hold one book or a whole library. A server is the other
 * way to bring books, and a single file is the exception, so they are quieter.
 */
@Composable
internal fun ColumnScope.ContentTypeChoices(
  onAdd: (FileTypeSelection, Uri) -> Unit,
  onFolderPickerCancel: () -> Unit,
  onNoPicker: () -> Unit,
  onConnectAudiobookshelf: () -> Unit,
) {
  val context = LocalContext.current
  // some devices or profiles, like the Samsung Secure Folder, have no picker for folders. Then the
  // storage is browsed by the app itself.
  var useStorageBrowser by remember { mutableStateOf(!hasFolderPicker(context)) }
  var browserSelection by rememberSaveable { mutableStateOf<FileTypeSelection?>(null) }
  browserSelection?.let { selection ->
    StorageBrowser(
      selection = selection,
      onPick = { file ->
        browserSelection = null
        onAdd(selection, file.toUri())
      },
      onDismiss = {
        browserSelection = null
        if (selection == FileTypeSelection.Folder) onFolderPickerCancel()
      },
    )
  }
  val openDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onAdd(FileTypeSelection.File, uri)
      }
    }
  val documentTreeLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        onAdd(FileTypeSelection.Folder, uri)
      } else {
        onFolderPickerCancel()
      }
    }
  OnboardingButton(
    text = stringResource(StringsR.string.folder_add_action_folder),
    onClick = {
      if (useStorageBrowser) {
        browserSelection = FileTypeSelection.Folder
        return@OnboardingButton
      }
      try {
        documentTreeLauncher.launch(null)
      } catch (e: ActivityNotFoundException) {
        Logger.w(e, "Could not add folder, using the storage browser")
        useStorageBrowser = true
        browserSelection = FileTypeSelection.Folder
      }
    },
    modifier = Modifier.testTag("choose_folder"),
  )
  OnboardingButton(
    text = stringResource(StringsR.string.folder_add_action_audiobookshelf),
    onClick = onConnectAudiobookshelf,
    primary = false,
  )
  TextButton(
    modifier = Modifier.fillMaxWidth(),
    onClick = {
      if (useStorageBrowser) {
        browserSelection = FileTypeSelection.File
        return@TextButton
      }
      try {
        openDocumentLauncher.launch(arrayOf("*/*"))
      } catch (e: ActivityNotFoundException) {
        Logger.w(e, "Could not add file")
        onNoPicker()
      }
    },
  ) {
    Text(stringResource(StringsR.string.folder_add_action_file))
  }
}

// without a handler for it, the system has no picker for folders
private fun hasFolderPicker(context: Context): Boolean {
  return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).resolveActivity(context.packageManager) != null
}
