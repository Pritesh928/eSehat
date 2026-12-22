package com.firstapp.esehat

import android.Manifest
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class Profilepage : AppCompatActivity() {

    private class Field(
        val key: String,
        val label: String,
        val viewId: Int? = null,
        val inputType: Int = InputType.TYPE_CLASS_TEXT
    )

    private val fields = listOf(
        Field("phone", "Phone", R.id.tv_phone, InputType.TYPE_CLASS_PHONE),
        Field("dob", "Date of birth", R.id.tv_dob),
        Field("age", "Age", R.id.tv_age, InputType.TYPE_CLASS_NUMBER),
        Field("gender", "Gender", R.id.tv_gender),
        Field("address", "Address", R.id.tv_address),
        Field("blood", "Blood group", R.id.tv_blood_group),
        Field("height", "Height (cm)", R.id.tv_height, InputType.TYPE_CLASS_NUMBER),
        Field("weight", "Weight (kg)", R.id.tv_weight, InputType.TYPE_CLASS_NUMBER),
        Field("allergies", "Allergies", R.id.tv_allergies),
        Field("conditions", "Ongoing conditions", R.id.tv_conditions),
        Field("emergencyName", "Emergency contact name"),
        Field("emergencyPhone", "Emergency contact number", inputType = InputType.TYPE_CLASS_PHONE)
    )

    private lateinit var session: SharedPreferences
    private lateinit var details: SharedPreferences
    private lateinit var photoFile: File

    private val takePhoto =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap != null) savePhoto(bitmap)
        }

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) openCamera() else toast("Camera permission is needed to take a photo")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profilepage)

        session = getSharedPreferences("UserSession", MODE_PRIVATE)
        val username = session.getString("username", "User")
        val email = session.getString("userEmail", null)

        // Keep each user's details and photo separate
        val userKey = (email ?: username ?: "User").hashCode()
        details = getSharedPreferences("Profile_$userKey", MODE_PRIVATE)
        photoFile = File(filesDir, "profile_$userKey.png")

        findViewById<TextView>(R.id.username_text).text = username
        findViewById<TextView>(R.id.userEmail).text = email ?: "No email saved"

        showDetails()
        showPhoto()

        onClick(R.id.editPhotoBadge) { openCamera() }
        onClick(R.id.btnEditProfile) { editProfile() }
        onClick(R.id.btnNotifications) { openNotificationSettings() }
        onClick(R.id.btnPrivacy) { showPrivacy() }
        onClick(R.id.btnEmergencyCall) { callEmergencyContact() }
        onClick(R.id.logoutBtn) { confirmLogout() }

        setupBottomNav()
    }

    private fun onClick(id: Int, action: () -> Unit) {
        findViewById<View>(id).setOnClickListener { action() }
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun value(key: String) = details.getString(key, "").orEmpty()

    private fun showDetails() {
        for (field in fields) {
            val id = field.viewId ?: continue
            val empty = if (field.key in listOf("age", "blood", "height", "weight")) "—" else "Not added"
            findViewById<TextView>(id).text = value(field.key).ifEmpty { empty }
        }
        val contact = listOf(value("emergencyName"), value("emergencyPhone"))
            .filter { it.isNotEmpty() }
            .joinToString(", ")
        findViewById<TextView>(R.id.tv_emergency_contact).text = contact.ifEmpty { "Not added" }
    }

    private fun editProfile() {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
        }
        val inputs = fields.associateWith { field ->
            EditText(this).apply {
                hint = field.label
                inputType = field.inputType
                setText(value(field.key))
                form.addView(this)
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Edit profile")
            .setView(ScrollView(this).apply { addView(form) })
            .setPositiveButton("Save") { _, _ ->
                val editor = details.edit()
                inputs.forEach { (field, input) ->
                    editor.putString(field.key, input.text.toString().trim())
                }
                editor.apply()
                showDetails()
                toast("Profile saved")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openCamera() {
        try {
            takePhoto.launch(null)
        } catch (e: SecurityException) {
            // Thrown when the manifest declares CAMERA but it isn't granted yet
            cameraPermission.launch(Manifest.permission.CAMERA)
        } catch (e: ActivityNotFoundException) {
            toast("No camera app found")
        }
    }

    private fun savePhoto(bitmap: Bitmap) {
        photoFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        showPhoto()
    }

    private fun showPhoto() {
        if (!photoFile.exists()) return
        val bitmap = BitmapFactory.decodeFile(photoFile.path) ?: return
        findViewById<ImageView>(R.id.profileImage).setImageBitmap(bitmap)
    }

    private fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }
        startActivity(intent)
    }

    private fun showPrivacy() {
        AlertDialog.Builder(this)
            .setTitle("Privacy and security")
            .setMessage("The profile details and photo added on this screen are saved on this phone.")
            .setPositiveButton("Close", null)
            .setNeutralButton("Delete my details") { _, _ -> confirmDelete() }
            .show()
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle("Delete your details?")
            .setMessage("This removes your profile details and photo from this phone.")
            .setPositiveButton("Delete") { _, _ ->
                details.edit().clear().apply()
                photoFile.delete()
                showDetails()
                findViewById<ImageView>(R.id.profileImage).setImageResource(R.drawable.ic_profile)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun callEmergencyContact() {
        val number = value("emergencyPhone")
        if (number.isEmpty()) {
            toast("Add an emergency contact number first")
            editProfile()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
        } catch (e: ActivityNotFoundException) {
            toast("No phone app found")
        }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Log out?")
            .setMessage("You'll need to sign in again to access your account.")
            .setPositiveButton("Log out") { _, _ ->
                session.edit().putBoolean("isLoggedIn", false).apply()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupBottomNav() {
        val screens = mapOf(
            R.id.homebtn to MainActivity::class.java,
            R.id.healthtrackbtn to HealthTracker::class.java,
            R.id.videoconsult to VideoConsult::class.java,
            R.id.baymaxAI to BaymaxAI::class.java
        )
        screens.forEach { (id, screen) ->
            onClick(id) {
                startActivity(Intent(this, screen).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            }
        }
        findViewById<ImageButton>(R.id.profileBtn).isEnabled = false
    }
}