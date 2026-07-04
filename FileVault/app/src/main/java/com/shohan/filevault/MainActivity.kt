package com.shohan.filevault

import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.shohan.filevault.crypto.CryptoManager
import com.shohan.filevault.databinding.ActivityMainBinding
import com.shohan.filevault.utils.FileUtils
import com.shohan.filevault.utils.StorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var pendingMode: Mode? = null

    private enum class Mode { LOCK, UNLOCK }

    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            askPasswordAndProcess(uri)
        } else {
            pendingMode = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLock.setOnClickListener {
            pendingMode = Mode.LOCK
            filePicker.launch(arrayOf("*/*"))
        }

        binding.btnUnlock.setOnClickListener {
            pendingMode = Mode.UNLOCK
            filePicker.launch(arrayOf("*/*"))
        }
    }

    private fun askPasswordAndProcess(uri: Uri) {
        val mode = pendingMode ?: return
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = getString(R.string.password_hint)
        }
        val titleRes = if (mode == Mode.LOCK) R.string.lock_file else R.string.unlock_file

        AlertDialog.Builder(this)
            .setTitle(titleRes)
            .setView(input)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val password = input.text.toString()
                if (password.isBlank()) {
                    Toast.makeText(this, getString(R.string.password_empty), Toast.LENGTH_SHORT).show()
                } else {
                    when (mode) {
                        Mode.LOCK -> processLock(uri, password)
                        Mode.UNLOCK -> processUnlock(uri, password)
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun processLock(uri: Uri, password: String) {
        setLoading(true)
        lifecycleScope.launch {
            var outUri: Uri? = null
            try {
                val originalName = FileUtils.getFileName(this@MainActivity, uri) ?: "file"
                outUri = StorageHelper.createDownloadFile(this@MainActivity, "$originalName.slk")
                    ?: throw IllegalStateException("output_create_failed")

                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)!!.use { input ->
                        contentResolver.openOutputStream(outUri)!!.use { output ->
                            CryptoManager.encrypt(input, output, password.toCharArray())
                        }
                    }
                }
                binding.tvStatus.text = getString(R.string.lock_success, "Download/FileVault/$originalName.slk")
            } catch (e: Exception) {
                outUri?.let { contentResolver.delete(it, null, null) }
                binding.tvStatus.text = getString(R.string.lock_failed, e.message ?: "")
            } finally {
                setLoading(false)
            }
        }
    }

    private fun processUnlock(uri: Uri, password: String) {
        setLoading(true)
        lifecycleScope.launch {
            var outUri: Uri? = null
            try {
                val originalName = (FileUtils.getFileName(this@MainActivity, uri) ?: "file").removeSuffix(".slk")
                outUri = StorageHelper.createDownloadFile(this@MainActivity, originalName)
                    ?: throw IllegalStateException("output_create_failed")

                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)!!.use { input ->
                        contentResolver.openOutputStream(outUri)!!.use { output ->
                            CryptoManager.decrypt(input, output, password.toCharArray())
                        }
                    }
                }
                binding.tvStatus.text = getString(R.string.unlock_success, "Download/FileVault/$originalName")
            } catch (e: SecurityException) {
                outUri?.let { contentResolver.delete(it, null, null) }
                binding.tvStatus.text = getString(R.string.wrong_password)
            } catch (e: IllegalArgumentException) {
                outUri?.let { contentResolver.delete(it, null, null) }
                binding.tvStatus.text = getString(R.string.invalid_format)
            } catch (e: Exception) {
                outUri?.let { contentResolver.delete(it, null, null) }
                binding.tvStatus.text = getString(R.string.unlock_failed, e.message ?: "")
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnLock.isEnabled = !loading
        binding.btnUnlock.isEnabled = !loading
    }
}
