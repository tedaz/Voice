package voice.core.documentfile

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import voice.core.logging.api.Logger

/**
 * Access to folders that are addressed by their plain file path (`file://`), instead of a uri that
 * the system's document picker granted.
 *
 * Some devices have no document picker in some of their profiles, for example the Samsung Secure
 * Folder. There the app has to browse the storage itself, which needs the all files access.
 */
object FileAccess {

  fun isFileUri(uri: Uri): Boolean = uri.scheme == "file"

  /**
   * The all files access. Read from the `android:manage_external_storage` app op, which is what
   * `Environment.isExternalStorageManager` answers from. Asking the mount service instead throws
   * where there is none, and this is read while the stored folders are listed, where an exception
   * would take the library down with it. Without a readable answer there is no access, which falls
   * back to the system's picker.
   */
  fun hasAccess(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      managesAllFiles(context)
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED
    }
  }

  private fun managesAllFiles(context: Context): Boolean {
    val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
    return try {
      appOps.checkOpNoThrow(
        // AppOpsManager.OPSTR_MANAGE_EXTERNAL_STORAGE, which is not visible in the SDK
        "android:manage_external_storage",
        Process.myUid(),
        context.packageName,
      ) == AppOpsManager.MODE_ALLOWED
    } catch (e: RuntimeException) {
      Logger.w(e, "The all files access app op cannot be read")
      false
    }
  }

  /** The settings screen where the user allows the access. */
  fun requestIntent(context: Context): Intent {
    val packageUri = Uri.fromParts("package", context.packageName, null)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri)
    } else {
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
    }
  }

  /** The intent to show all apps that may manage all files, if the app specific one isn't there. */
  fun fallbackRequestIntent(context: Context): Intent {
    val packageUri = Uri.fromParts("package", context.packageName, null)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    } else {
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
    }
  }
}
