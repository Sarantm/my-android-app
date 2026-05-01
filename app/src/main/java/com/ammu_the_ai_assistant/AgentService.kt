package com.ammu_the_ai_assistant

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.SmsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AgentService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val phoneNumber = callDetails.handle?.schemeSpecificPart ?: ""
        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

        if (!prefs.getBoolean("mode_enabled", false) || phoneNumber.isEmpty()) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val allowed = prefs.getString("allowed_contacts", "")?.split("|") ?: emptyList()
        val cleanIncoming = phoneNumber.replace(Regex("[^0-9]"), "")
        val isVip = allowed.any { it.split(":").getOrElse(1) { "" }.contains(cleanIncoming) }

        val response = CallResponse.Builder()

        if (!isVip) {
            response.setDisallowCall(true)
            response.setRejectCall(true)
            response.setSkipCallLog(false)
            response.setSkipNotification(true)

            // 1. LOG THE BLOCKED CALL
            val db = AppDatabase.getDatabase(this)
            CoroutineScope(Dispatchers.IO).launch {
                db.logDao().insert(ActivityLog(type = "CALL", sender = phoneNumber, content = "Screened by Ammu"))
            }

            // 2. SEND AUTO-REPLY
            val replyMessage = prefs.getString("auto_reply", "Currently at work, reply with 'URGENT' for emergencies.") ?: ""
            sendSmsReply(phoneNumber, replyMessage)
        }
        respondToCall(callDetails, response.build())
    }

    private fun sendSmsReply(number: String, message: String) {
        try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                this.getSystemService(SmsManager::class.java)
            } else {
                SmsManager.getDefault()
            }
            smsManager.sendTextMessage(number, null, message, null, null)
        } catch (e: Exception) { e.printStackTrace() }
    }
}