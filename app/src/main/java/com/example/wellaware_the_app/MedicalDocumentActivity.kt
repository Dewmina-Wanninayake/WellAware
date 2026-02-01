package com.example.wellaware_the_app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken


class MedicalDocumentsActivity : AppCompatActivity() {

    private lateinit var rvMedicalDocuments: RecyclerView
    private lateinit var cvAddDocumentButton: CardView
    private lateinit var bottomNav: BottomNavigationView

    // Documents list holds the persisted data
    private val documentsList = mutableListOf<MedicalDocument>()
    private lateinit var documentAdapter: MedicalAdapterActivity

    private val filePickerLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data: Intent? = result.data
                data?.data?.let { uri ->
                    // Take persistable URI permission for permanent access
                    val flag = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    contentResolver.takePersistableUriPermission(uri, flag)

                    handleSelectedFile(uri)
                }
            } else {
                Toast.makeText(this, "Document selection cancelled.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_medical_documents)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.cl_main_documents_layout)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Initialize Views
        rvMedicalDocuments = findViewById(R.id.rv_medical_documents)
        cvAddDocumentButton = findViewById(R.id.cv_add_document_button)
        bottomNav = findViewById(R.id.bottom_navigation)

        // 3. Load data before setting up the adapter
        loadMedicalDocuments()

        // 1. Setup RecyclerView with GridLayoutManager and Adapter
        // Pass the viewing function as the click listener
        // NOTE: This assumes MedicalAdapterActivity is correctly defined to accept 2 arguments.
        documentAdapter = MedicalAdapterActivity(documentsList, this::viewDocument)

        rvMedicalDocuments.adapter = documentAdapter
        rvMedicalDocuments.layoutManager = GridLayoutManager(this, 3)

        // 2. Setup Add Button click listener
        cvAddDocumentButton.setOnClickListener {
            launchFilePicker()
        }

        // 3. Setup Bottom Navigation
        bottomNav.selectedItemId = R.id.nav_home
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    val intent = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    startActivity(intent)
                    true
                }

                R.id.nav_analysis -> {
                    startActivity(Intent(this, AnalysisActivity::class.java))
                    finish() // Close this activity when navigating away
                    true
                }
                R.id.nav_mood -> {
                    startActivity(Intent(this, MoodJournalActivity::class.java))
                    finish() // Close this activity when navigating away
                    true
                }
                R.id.nav_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    finish() // Close this activity when navigating away
                    true
                }
                // END ADDED NAVIGATION
                else -> false
            }
        }
    }


    private fun launchFilePicker() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            // Use EXTRA_MIME_TYPES to allow both images and PDFs
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "application/pdf"))
            // Important for persistent access
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        filePickerLauncher.launch(intent)
    }

    private fun handleSelectedFile(uri: Uri) {
        val mimeType = contentResolver.getType(uri) ?: "unknown"
        val documentType = when {
            mimeType.startsWith("image/") -> "Image"
            mimeType == "application/pdf" -> "PDF"
            else -> "Document"
        }

        val newDocument = MedicalDocument(
            id = System.currentTimeMillis(),
            uriString = uri.toString(),
            type = documentType,
            timestamp = System.currentTimeMillis()
        )

        saveMedicalDocument(newDocument)

        Toast.makeText(this, "$documentType loaded and saved.", Toast.LENGTH_LONG).show()
    }


    private fun viewDocument(document: MedicalDocument) {
        try {
            val uri = Uri.parse(document.uriString)
            val mimeType = contentResolver.getType(uri) ?: when (document.type) {
                "PDF" -> "application/pdf"
                "Image" -> "image/*"
                else -> "*/*"
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                // Need to grant read permission for the external viewer app
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Error opening document. File may have been moved or permissions revoked.", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }




    private fun loadMedicalDocuments() {
        val sharedPrefs = getSharedPreferences("MedicalDocsPrefs", Context.MODE_PRIVATE)
        val json = sharedPrefs.getString("documents_key", null)

        if (json != null) {
            val type = object : TypeToken<MutableList<MedicalDocument>>() {}.type
            val loadedList: MutableList<MedicalDocument> = Gson().fromJson(json, type)
            documentsList.clear()
            documentsList.addAll(loadedList)
        }
    }

    private fun saveMedicalDocument(document: MedicalDocument) {
        // 1. Update the in-memory list
        documentsList.add(document)

        // 2. Persist the updated list
        val sharedPrefs = getSharedPreferences("MedicalDocsPrefs", Context.MODE_PRIVATE)
        val editor = sharedPrefs.edit()
        val json = Gson().toJson(documentsList)
        editor.putString("documents_key", json)
        editor.apply()

        // 3. Notify the adapter to update UI
        documentAdapter.notifyItemInserted(documentsList.size - 1)
    }
}