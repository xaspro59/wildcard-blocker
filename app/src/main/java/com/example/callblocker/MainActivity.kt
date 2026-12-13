package com.example.callblocker

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var btnRequestRole: Button
    private lateinit var switchWhitelist: SwitchCompat
    private lateinit var etRuleInput: EditText
    private lateinit var btnAddRule: Button
    private lateinit var btnTabRules: Button
    private lateinit var btnTabLogs: Button
    private lateinit var tvListHeader: TextView
    private lateinit var btnClearLogs: Button
    private lateinit var lvItems: ListView

    private lateinit var adapter: ArrayAdapter<String>
    private val displayList = mutableListOf<String>()
    private var showingLogs = false

    private val roleRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(this, "Anruf-Blocker ist aktiv!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Berechtigung wurde abgelehnt.", Toast.LENGTH_SHORT).show()
        }
        updateUI()
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            BlocklistManager.setContactsWhitelisted(this, true)
            switchWhitelist.isChecked = true
            Toast.makeText(this, "Kontakte-Whitelist aktiviert", Toast.LENGTH_SHORT).show()
        } else {
            BlocklistManager.setContactsWhitelisted(this, false)
            switchWhitelist.isChecked = false
            Toast.makeText(this, "Kontakte-Berechtigung verweigert", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        btnRequestRole = findViewById(R.id.btnRequestRole)
        switchWhitelist = findViewById(R.id.switchWhitelist)
        etRuleInput = findViewById(R.id.etRuleInput)
        btnAddRule = findViewById(R.id.btnAddRule)
        btnTabRules = findViewById(R.id.btnTabRules)
        btnTabLogs = findViewById(R.id.btnTabLogs)
        tvListHeader = findViewById(R.id.tvListHeader)
        btnClearLogs = findViewById(R.id.btnClearLogs)
        lvItems = findViewById(R.id.lvItems)

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, displayList)
        lvItems.adapter = adapter

        btnRequestRole.setOnClickListener { requestCallScreeningRole() }

        val hasContactsPerm = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        switchWhitelist.isChecked = BlocklistManager.isContactsWhitelisted(this) && hasContactsPerm

        switchWhitelist.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    BlocklistManager.setContactsWhitelisted(this, true)
                } else {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            } else {
                BlocklistManager.setContactsWhitelisted(this, false)
            }
        }

        btnAddRule.setOnClickListener {
            val newRule = etRuleInput.text.toString()
            if (newRule.isNotBlank()) {
                BlocklistManager.addRule(this, newRule)
                etRuleInput.text.clear()
                showingLogs = false
                refreshList()
                Toast.makeText(this, "Regel gespeichert", Toast.LENGTH_SHORT).show()
            }
        }

        btnTabRules.setOnClickListener {
            showingLogs = false
            refreshList()
        }

        btnTabLogs.setOnClickListener {
            showingLogs = true
            refreshList()
        }

        btnClearLogs.setOnClickListener {
            BlocklistManager.clearLogs(this)
            refreshList()
        }

        lvItems.setOnItemClickListener { _, _, position, _ ->
            if (!showingLogs) {
                val selectedRule = displayList[position]
                AlertDialog.Builder(this)
                    .setTitle("Regel löschen?")
                    .setMessage("Möchtest du '$selectedRule' wirklich entfernen?")
                    .setPositiveButton("Löschen") { _, _ ->
                        BlocklistManager.removeRule(this, selectedRule)
                        refreshList()
                    }
                    .setNegativeButton("Abbrechen", null)
                    .show()
            }
        }

        updateUI()
        refreshList()
    }

    override fun onResume() {
        super.onResume()
        refreshList()
    }

    private fun refreshList() {
        displayList.clear()
        if (showingLogs) {
            tvListHeader.text = "Blockierte Anrufe (Letzte 50):"
            btnClearLogs.visibility = View.VISIBLE
            btnTabLogs.isEnabled = false
            btnTabRules.isEnabled = true
            displayList.addAll(BlocklistManager.getBlockedLogs(this))
        } else {
            tvListHeader.text = "Blockierte Muster (Antippen zum Löschen):"
            btnClearLogs.visibility = View.GONE
            btnTabRules.isEnabled = false
            btnTabLogs.isEnabled = true
            displayList.addAll(BlocklistManager.getRules(this))
        }
        adapter.notifyDataSetChanged()
    }

    private fun requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                    val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                    roleRequestLauncher.launch(intent)
                }
            }
        } else {
            Toast.makeText(this, "Benötigt mindestens Android 10", Toast.LENGTH_LONG).show()
        }
    }

    private fun updateUI() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as RoleManager
            val isHeld = roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
            if (isHeld) {
                tvStatus.text = "Status: AKTIV (Anrufe werden gefiltert)"
                btnRequestRole.isEnabled = false
            } else {
                tvStatus.text = "Status: INAKTIV (Bitte aktivieren)"
                btnRequestRole.isEnabled = true
            }
        }
    }
}
