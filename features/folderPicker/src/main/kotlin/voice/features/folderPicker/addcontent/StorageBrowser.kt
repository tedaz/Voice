package voice.features.folderPicker.addcontent

import android.content.ActivityNotFoundException
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import voice.core.documentfile.FileAccess
import voice.core.logging.api.Logger
import voice.core.strings.R as StringsR
import voice.features.folderPicker.folderPicker.FileTypeSelection

/**
 * Browses the device storage by itself, for devices or profiles that have no system document
 * picker. One of them is the Samsung Secure Folder: there nothing handles
 * `ACTION_OPEN_DOCUMENT_TREE`, so the system picker can't be used.
 *
 * The picked file or folder is a plain path, so it needs the all files access.
 */
@Composable
internal fun StorageBrowser(
  selection: FileTypeSelection,
  onPick: (File) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.surface,
    ) {
      val context = LocalContext.current
      var hasAccess by remember { mutableStateOf(FileAccess.hasAccess(context)) }
      val accessLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
          hasAccess = FileAccess.hasAccess(context)
        }
      Column(
        modifier =
          Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
      ) {
        Text(
          text =
            stringResource(
              when (selection) {
                FileTypeSelection.File -> StringsR.string.folder_browser_title_file
                FileTypeSelection.Folder -> StringsR.string.folder_browser_title_folder
              },
            ),
          style = MaterialTheme.typography.headlineSmall,
        )
        if (hasAccess) {
          Browser(
            selection = selection,
            onPick = onPick,
            onDismiss = onDismiss,
            modifier = Modifier.weight(1f),
          )
        } else {
          AllowAccess(
            onAllow = {
              try {
                accessLauncher.launch(FileAccess.requestIntent(context))
              } catch (_: ActivityNotFoundException) {
                try {
                  accessLauncher.launch(FileAccess.fallbackRequestIntent(context))
                } catch (e: ActivityNotFoundException) {
                  Logger.w(e, "Could not open the all files access settings")
                }
              }
            },
            onDismiss = onDismiss,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun AllowAccess(
  onAllow: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(StringsR.string.folder_browser_permission_message),
      style = MaterialTheme.typography.bodyLarge,
    )
    Button(onClick = onAllow) {
      Text(stringResource(StringsR.string.folder_browser_permission_action))
    }
    TextButton(onClick = onDismiss) {
      Text(stringResource(StringsR.string.folder_browser_cancel))
    }
  }
}

@Composable
private fun Browser(
  selection: FileTypeSelection,
  onPick: (File) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val roots = remember { storageRoots(context) }
  var currentPath by rememberSaveable { mutableStateOf(roots.first().file.path) }
  val current = File(currentPath)
  val currentRoot = roots.firstOrNull { current.path.startsWith(it.file.path) } ?: roots.first()
  val entries by
    produceState<List<File>?>(initialValue = null, current, selection) {
      value =
        withContext(Dispatchers.IO) {
          current
            .listFiles()
            .orEmpty()
            .filter { !it.name.startsWith(".") }
            .filter { it.isDirectory || selection == FileTypeSelection.File }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
        }
    }

  Column(modifier = modifier) {
    if (roots.size > 1) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        roots.forEach { root ->
          TextButton(onClick = { currentPath = root.file.path }) {
            Text(root.label)
          }
        }
      }
    }
    Text(
      text = current.path,
      style = MaterialTheme.typography.bodySmall,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(vertical = 8.dp),
    )
    LazyColumn(modifier = Modifier.weight(1f)) {
      if (current.path != currentRoot.file.path) {
        item(key = "up") {
          Text(
            text = ".. (${stringResource(StringsR.string.folder_browser_up)})",
            style = MaterialTheme.typography.bodyLarge,
            modifier =
              Modifier.fillMaxWidth()
                .clickable { current.parentFile?.let { currentPath = it.path } }
                .padding(vertical = 12.dp),
          )
        }
      }
      val loaded = entries
      if (loaded != null && loaded.isEmpty()) {
        item(key = "empty") {
          Text(
            text = stringResource(StringsR.string.folder_browser_empty),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 12.dp),
          )
        }
      }
      items(loaded.orEmpty(), key = { it.path }) { file ->
        Text(
          text = if (file.isDirectory) file.name + "/" else file.name,
          style = MaterialTheme.typography.bodyLarge,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                if (file.isDirectory) {
                  currentPath = file.path
                } else {
                  onPick(file)
                }
              }
              .padding(vertical = 12.dp),
        )
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
    ) {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.folder_browser_cancel))
      }
      if (selection == FileTypeSelection.Folder) {
        Button(onClick = { onPick(current) }) {
          Text(stringResource(StringsR.string.folder_browser_select_folder))
        }
      }
    }
  }
}

private class StorageRoot(
  val label: String,
  val file: File,
)

// the primary storage of the profile the app runs in comes first. In the Secure Folder that is
// the storage of the Secure Folder.
private fun storageRoots(context: Context): List<StorageRoot> {
  val volumes: List<StorageRoot> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      context
        .getSystemService(StorageManager::class.java)
        .storageVolumes
        .sortedByDescending { it.isPrimary }
        .mapNotNull { volume ->
          volume.directory?.let { StorageRoot(volume.getDescription(context), it) }
        }
    } else {
      emptyList()
    }
  val roots = volumes.ifEmpty {
    @Suppress("DEPRECATION")
    listOf(StorageRoot("Storage", Environment.getExternalStorageDirectory()))
  }
  return roots.distinctBy { it.file.path }
}
