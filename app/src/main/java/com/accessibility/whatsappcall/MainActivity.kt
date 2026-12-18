package com.accessibility.whatsappcall

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var contactsContainer: LinearLayout
    private lateinit var statusText: TextView
    private val manualContactMap = mutableMapOf<String, Int>()
    private val manualNameMap = mutableMapOf<String, String>()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            loadContacts()
        } else {
            statusText.visibility = android.view.View.GONE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        contactsContainer = findViewById(R.id.contactsContainer)
        statusText = findViewById(R.id.statusText)

        // ===== MANUEL KİŞİLER BAŞLANGIÇ =====
        kisiEkleManuel("BEKİR", "+38975594903", R.drawable.bekirtorun)
        kisiEkleManuel("semra kizim", "+905388499038", R.drawable.semrakizim)
        kisiEkleManuel("sallih oglum", "+905343570446", R.drawable.sallihoglum)
        kisiEkleManuel("Gül Baskın", "05397439864", R.drawable.gulbaskin)
        kisiEkleManuel("nes kizim", "+905359320563", R.drawable.neskizim)
        // ===== MANUEL KİŞİLER BİTİŞ =====

        // Gelen arama intent'ini kontrol et
        handleIncomingIntent(intent)

        // Erişilebilirlik ve Üstte Göster izinlerini kontrol et, yoksa ayarlara yönlendir
        checkPermissions()

        // Otomatik kişiler (rehberden fotoğraflı olanlar)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            loadContacts()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun checkPermissions() {
        // 1. Üzerinde göster izni (Telefon açılınca otomatik başlamak için zorunlu)
        if (!android.provider.Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Lütfen otomatik açılma için 'Üstte Göster' izni verin!", Toast.LENGTH_LONG).show()
            val intent = Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
            return
        }

        // 1.5 Otomatik Başlatma izni (Xiaomi vb. için tek seferlik)
        requestAutoStartPermission()

        // 2. Erişilebilirlik izni
        val enabledServices = android.provider.Settings.Secure.getString(
            contentResolver,
            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
        if (!enabledServices.contains(packageName)) {
            Toast.makeText(this, "Lütfen EasyCall için Erişilebilirlik iznini açın!", Toast.LENGTH_LONG).show()
            val intent = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.let { handleIncomingIntent(it) }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "mycall" && uri.host == "call") {
            val phone = uri.getQueryParameter("phone") ?: return
            contactsContainer.removeAllViews()

            if (manualContactMap.containsKey(phone)) {
                val resId = manualContactMap[phone]!!
                val name = manualNameMap[phone]!!
                showSingleContact(name, phone, resId)
            } else {
                loadContactByPhone(phone)
            }
        }
    }

    private fun showSingleContact(name: String, phoneNumber: String, resimDosyasi: Int) {
        val contactLayout = createContactLayout()
        val imageView = createImageView(name)
        imageView.setImageResource(resimDosyasi)
        val nameView = createNameView(name)

        contactLayout.addView(imageView)
        contactLayout.addView(nameView)
        addDoubleClickListener(contactLayout, name, phoneNumber)
        contactsContainer.addView(contactLayout)
        statusText.visibility = android.view.View.GONE
    }

    private fun loadContactByPhone(phone: String) {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
        )
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?",
            arrayOf("%${phone.takeLast(10)}%"),
            null
        )
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val photoIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val name = it.getString(nameIdx) ?: "İsimsiz"
                val photoUri = it.getString(photoIdx)

                if (photoUri != null) {
                    kisiEkleOtomatik(name, phone, photoUri)
                } else {
                    val contactLayout = createContactLayout()
                    val imageView = createImageView(name)
                    val nameView = createNameView(name)
                    contactLayout.addView(imageView)
                    contactLayout.addView(nameView)
                    addDoubleClickListener(contactLayout, name, phone)
                    contactsContainer.addView(contactLayout)
                }
                statusText.visibility = android.view.View.GONE
            }
        }
    }

    // =====================================================================
    // MANUEL KİŞİ EKLEME (drawable klasöründen resim)
    // Bu fonksiyon bilgisayardaki Yönetim Paneli tarafından otomatik çağrılır
    // =====================================================================
    private fun kisiEkleManuel(isim: String, telefonNumarasi: String, resimDosyasi: Int) {
        manualContactMap[telefonNumarasi] = resimDosyasi
        manualNameMap[telefonNumarasi] = isim

        val contactLayout = createContactLayout()
        val imageView = createImageView(isim)
        imageView.setImageResource(resimDosyasi)
        val nameView = createNameView(isim)

        contactLayout.addView(imageView)
        contactLayout.addView(nameView)
        addDoubleClickListener(contactLayout, isim, telefonNumarasi)
        contactsContainer.addView(contactLayout)
        statusText.visibility = android.view.View.GONE
    }

    // =====================================================================
    // OTOMATİK KİŞİLERİ REHBERDEN YÜKLE
    // =====================================================================
    private fun loadContacts() {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.PHOTO_URI} IS NOT NULL"
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection, selection, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )

        val customSortOrder = listOf<String>()
        val uniqueContacts = mutableSetOf<String>()
        var foundAny = false

        val photoDir = java.io.File(getExternalFilesDir(null), "photos")
        if (!photoDir.exists()) photoDir.mkdirs()
        
        data class TempContact(val id: String, val name: String, val phone: String, val photoUri: String)
        val loadedContacts = mutableListOf<TempContact>()

        cursor?.use {
            val idIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val phoneIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

            while (it.moveToNext()) {
                val id = it.getString(idIndex)
                val name = it.getString(nameIndex) ?: "İsimsiz"
                var phoneNumber = it.getString(phoneIndex) ?: ""
                val photoUriString = it.getString(photoIndex)

                phoneNumber = phoneNumber.replace(" ", "").replace("-", "").replace("(", "").replace(")", "")

                if (photoUriString != null && !uniqueContacts.contains(id)) {
                    uniqueContacts.add(id)
                    loadedContacts.add(TempContact(id, name, phoneNumber, photoUriString))
                }
            }
        }
        
        loadedContacts.sortBy { 
            val idx = customSortOrder.indexOf(it.id)
            if (idx == -1) 999999 else idx
        }
        
        loadedContacts.forEach {
            kisiEkleOtomatik(it.name, it.phone, it.photoUri)
            foundAny = true
            try {
                val outFile = java.io.File(photoDir, "${it.id}.jpg")
                if (!outFile.exists()) {
                    contentResolver.openInputStream(Uri.parse(it.photoUri))?.use { input ->
                        java.io.FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            } catch (e: Exception) { }
        }
        if (foundAny) statusText.visibility = android.view.View.GONE
    }

    private fun kisiEkleOtomatik(isim: String, telefonNumarasi: String, photoUriString: String) {
        val contactLayout = createContactLayout()
        val imageView = createImageView(isim)
        try { imageView.setImageURI(Uri.parse(photoUriString)) } catch (e: Exception) { }
        val nameView = createNameView(isim)

        contactLayout.addView(imageView)
        contactLayout.addView(nameView)
        addDoubleClickListener(contactLayout, isim, telefonNumarasi)
        contactsContainer.addView(contactLayout)
    }

    // =====================================================================
    // YARDIMCI FONKSİYONLAR
    // =====================================================================
    private fun createContactLayout(): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 0, 0, 80)
        layout.layoutParams = lp
        return layout
    }

    private fun createImageView(desc: String): ImageView {
        val iv = ImageView(this)
        iv.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1000)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.setBackgroundColor(android.graphics.Color.DKGRAY)
        iv.contentDescription = desc
        return iv
    }

    private fun createNameView(name: String): TextView {
        val tv = TextView(this)
        tv.text = name.uppercase()
        tv.setTextColor(android.graphics.Color.WHITE)
        tv.textSize = 42f
        tv.textAlignment = TextView.TEXT_ALIGNMENT_CENTER
        tv.setPadding(0, 16, 0, 0)
        return tv
    }

    private fun addDoubleClickListener(layout: LinearLayout, name: String, phone: String) {
        var lastClickTime: Long = 0
        layout.setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastClickTime < 1000) {
                startWhatsAppVideoCall(phone)
            } else {
                Toast.makeText(this, "${name.uppercase()} aramak için üst üste 2 kez dokunun", Toast.LENGTH_LONG).show()
            }
            lastClickTime = now
        }
    }

    private fun startWhatsAppVideoCall(phoneNumber: String) {
        try {
            WhatsAppVideoCallService.isCallRequested = true
            val url = "https://api.whatsapp.com/send?phone=$phoneNumber"
            val intent = Intent(Intent.ACTION_VIEW)
            intent.data = Uri.parse(url)
            intent.setPackage("com.whatsapp")
            startActivity(intent)
            finish()
        } catch (e: Exception) {
            Toast.makeText(this, "WhatsApp bulunamadı!", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestAutoStartPermission() {
        val prefs = getSharedPreferences("EasyCallPrefs", android.content.Context.MODE_PRIVATE)
        if (prefs.getBoolean("autostart_requested", false)) return

        val manufacturer = android.os.Build.MANUFACTURER.lowercase()
        val intent = Intent()
        try {
            when {
                manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco") -> 
                    intent.component = ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
                manufacturer.contains("oppo") -> 
                    intent.component = ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")
                manufacturer.contains("vivo") -> 
                    intent.component = ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")
                manufacturer.contains("huawei") || manufacturer.contains("honor") -> 
                    intent.component = ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")
                manufacturer.contains("samsung") -> 
                    intent.component = ComponentName("com.samsung.android.sm_cn", "com.samsung.android.sm.ui.ram.AutoRunActivity")
                else -> return
            }

            val list = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            if (list.size > 0) {
                prefs.edit().putBoolean("autostart_requested", true).apply()
                Toast.makeText(this, "Lütfen EasyCall'un otomatik başlamasına izin verin", Toast.LENGTH_LONG).show()
                startActivity(intent)
            }
        } catch (e: Exception) {}
    }
}
