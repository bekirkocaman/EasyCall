package com.accessibility.whatsappcall

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject

class ManageContactsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_contacts)

        val nameInput = findViewById<EditText>(R.id.etName)
        val phoneInput = findViewById<EditText>(R.id.etPhone)
        val drawableInput = findViewById<EditText>(R.id.etDrawable)
        val addBtn = findViewById<Button>(R.id.btnAdd)
        val listContainer = findViewById<LinearLayout>(R.id.savedContactsList)

        // Kayıtlı kişileri göster
        refreshList(listContainer)

        addBtn.setOnClickListener {
            val name = nameInput.text.toString().trim()
            val phone = phoneInput.text.toString().trim()
            val drawableName = drawableInput.text.toString().trim()

            if (name.isEmpty() || phone.isEmpty() || drawableName.isEmpty()) {
                Toast.makeText(this, "Lütfen tüm alanları doldurun!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val resId = resources.getIdentifier(drawableName, "drawable", packageName)
            if (resId == 0) {
                Toast.makeText(this, "Bu isimde resim bulunamadı! drawable klasörüne eklediğiniz dosyanın adını yazın.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            saveContact(name, phone, resId)
            Toast.makeText(this, "$name eklendi!", Toast.LENGTH_SHORT).show()

            // Alanları temizle
            nameInput.text.clear()
            phoneInput.text.clear()
            drawableInput.text.clear()

            // Listeyi güncelle
            refreshList(listContainer)
        }
    }

    private fun saveContact(name: String, phone: String, resId: Int) {
        val prefs = getSharedPreferences("my_app_prefs", MODE_PRIVATE)
        val current = prefs.getString("manual_contacts", "[]")
        val array = JSONArray(current)

        val obj = JSONObject()
        obj.put("name", name)
        obj.put("phone", phone)
        obj.put("resId", resId)
        array.put(obj)

        prefs.edit().putString("manual_contacts", array.toString()).apply()
    }

    private fun refreshList(container: LinearLayout) {
        container.removeAllViews()
        val prefs = getSharedPreferences("my_app_prefs", MODE_PRIVATE)
        val current = prefs.getString("manual_contacts", "[]")
        val array = JSONArray(current)

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val name = obj.getString("name")
            val phone = obj.getString("phone")

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, 16, 0, 16)

            val info = TextView(this)
            info.text = "$name  →  $phone"
            info.setTextColor(android.graphics.Color.WHITE)
            info.textSize = 18f
            info.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val deleteBtn = Button(this)
            deleteBtn.text = "SİL"
            deleteBtn.setTextColor(android.graphics.Color.WHITE)
            deleteBtn.setBackgroundColor(android.graphics.Color.RED)
            deleteBtn.setOnClickListener {
                deleteContact(i)
                refreshList(container)
                Toast.makeText(this, "$name silindi!", Toast.LENGTH_SHORT).show()
            }

            row.addView(info)
            row.addView(deleteBtn)
            container.addView(row)
        }

        if (array.length() == 0) {
            val emptyText = TextView(this)
            emptyText.text = "Henüz kayıtlı kişi yok."
            emptyText.setTextColor(android.graphics.Color.GRAY)
            emptyText.textSize = 16f
            container.addView(emptyText)
        }
    }

    private fun deleteContact(index: Int) {
        val prefs = getSharedPreferences("my_app_prefs", MODE_PRIVATE)
        val current = prefs.getString("manual_contacts", "[]")
        val array = JSONArray(current)
        val newArray = JSONArray()
        for (i in 0 until array.length()) {
            if (i != index) {
                newArray.put(array.getJSONObject(i))
            }
        }
        prefs.edit().putString("manual_contacts", newArray.toString()).apply()
    }
}
