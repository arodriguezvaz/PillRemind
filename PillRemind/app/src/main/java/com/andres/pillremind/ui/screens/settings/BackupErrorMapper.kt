package com.andres.pillremind.ui.screens.settings

import androidx.annotation.StringRes
import com.andres.pillremind.R
import com.andres.pillremind.data.backup.BackupError
import com.andres.pillremind.data.backup.BackupException

/**
 * Mapea los errores de copia de seguridad a recursos de string para la UI.
 */
object BackupErrorMapper {

    /**
     * Devuelve el recurso de string correspondiente al error.
     */
    @StringRes
    fun mapError(throwable: Throwable): Int = when (throwable) {
        is BackupException -> when (throwable.error) {
            BackupError.INVALID_FILE -> R.string.backup_error_invalid_file
            BackupError.UNSUPPORTED_VERSION -> R.string.backup_error_unsupported_version
            BackupError.PASSWORD_REQUIRED -> R.string.backup_error_password_required
            BackupError.WRONG_PASSWORD -> R.string.backup_error_wrong_password
            BackupError.CORRUPTED -> R.string.backup_error_corrupted
            BackupError.TOO_LARGE -> R.string.backup_error_too_large
            BackupError.MISSING_IMAGES -> R.string.backup_error_missing_images
            BackupError.INVALID_DATA -> R.string.backup_error_invalid_data
            BackupError.IMAGES_ERROR -> R.string.backup_error_images
            BackupError.SAVE_ERROR -> R.string.backup_error_save
            BackupError.IO_ERROR -> R.string.backup_error_io
            BackupError.GENERIC -> R.string.backup_error_generic
        }

        else -> R.string.backup_error_generic
    }
}
