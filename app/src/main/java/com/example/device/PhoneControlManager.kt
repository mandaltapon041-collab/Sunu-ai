package com.example.device

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.data.PendingPhoneAction
import com.example.data.PhoneActionType
import java.net.URLEncoder

data class ContactMatch(val name: String, val phone: String)

class PhoneControlManager(private val context: Context) {

    fun parseCommand(rawText: String): PendingPhoneAction? {
        val text = rawText.trim()
        val lower = text.lowercase()

        // 1. Instagram Reels
        if ("instagram" in lower && "reel" in lower) {
            return PendingPhoneAction(
                type = PhoneActionType.OPEN_REELS,
                targetName = "Instagram Reels",
                targetDetail = "Opens Instagram directly to the Reels feed.",
                packageName = "com.instagram.android",
                deepLink = "https://www.instagram.com/reels/"
            )
        }

        // 2. WhatsApp prepare message
        if ("whatsapp" in lower && ("message" in lower || "send" in lower || "tell" in lower || "msg" in lower)) {
            val body = extractAfterKeywords(text, listOf("saying ", "that ", "message ", "tell "))
            return PendingPhoneAction(
                type = PhoneActionType.OPEN_WHATSAPP_CHAT,
                targetName = "WhatsApp",
                targetDetail = "Opens WhatsApp with a prepared message draft for you to review & send.",
                messageBody = body,
                packageName = "com.whatsapp",
                deepLink = "https://api.whatsapp.com/send?text=${URLEncoder.encode(body, "UTF-8")}"
            )
        }

        // 3. Open known apps
        val appMap = listOf(
            "instagram" to ("Instagram" to "com.instagram.android"),
            "youtube" to ("YouTube" to "com.google.android.youtube"),
            "whatsapp" to ("WhatsApp" to "com.whatsapp"),
            "chrome" to ("Chrome" to "com.android.chrome")
        )
        if (lower.startsWith("open ") || lower.contains(" open ") || lower.startsWith("launch ") || lower.contains("खोलो")) {
            for ((keyword, pair) in appMap) {
                if (keyword in lower) {
                    return PendingPhoneAction(
                        type = PhoneActionType.OPEN_APP,
                        targetName = pair.first,
                        targetDetail = "Launch ${pair.first} on your device.",
                        packageName = pair.second
                    )
                }
            }
        }

        // 4. Call command
        if (lower.startsWith("call ") || lower.startsWith("dial ") || lower.contains("कॉल ")) {
            val target = text.replace(Regex("(?i)^(please\\s+)?(call|dial)\\s+"), "")
                .replace(Regex("[.!?]+$"), "")
                .trim()
                .ifBlank { "Contact" }
            val match = lookupContact(target)
            return PendingPhoneAction(
                type = PhoneActionType.CALL,
                targetName = match?.name ?: target,
                targetDetail = match?.phone ?: "Contact number not found (tap Confirm to open dialer or grant Contacts permission)."
            )
        }

        // 5. SMS / Message command
        if (lower.startsWith("send a message to ") || lower.startsWith("send message to ") || lower.startsWith("message ") || lower.startsWith("text ")) {
            val afterPrefix = text
                .replace(Regex("(?i)^(send (a )?message to|message|text)\\s+"), "")
                .trim()
            val parts = afterPrefix.split(Regex("(?i)\\s+(saying|that|:|tell him|tell her|and say)\\s+"), limit = 2)
            val recipient = parts.firstOrNull()?.replace(Regex("[.!?]+$"), "")?.trim().orEmpty().ifBlank { "Contact" }
            val body = parts.getOrNull(1)?.trim().orEmpty()
            val match = lookupContact(recipient)
            return PendingPhoneAction(
                type = PhoneActionType.SMS,
                targetName = match?.name ?: recipient,
                targetDetail = match?.phone ?: "Select recipient in Messages app after confirming.",
                messageBody = body
            )
        }

        return null
    }

    private fun extractAfterKeywords(text: String, keywords: List<String>): String {
        val lower = text.lowercase()
        for (kw in keywords) {
            val idx = lower.indexOf(kw)
            if (idx >= 0) {
                return text.substring(idx + kw.length).trim().removeSurrounding("\"")
            }
        }
        return ""
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun lookupContact(query: String): ContactMatch? {
        if (!hasContactsPermission() || query.isBlank()) return null
        val cleaned = query.replace(Regex("(?i)^my\\s+"), "").trim()
        return runCatching {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$cleaned%"),
                null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    ContactMatch(
                        name = it.getString(0) ?: cleaned,
                        phone = it.getString(1) ?: ""
                    )
                } else null
            }
        }.getOrNull()
    }

    fun executeConfirmedAction(action: PendingPhoneAction): Result<String> = runCatching {
        when (action.type) {
            PhoneActionType.CALL -> {
                val uri = if (action.targetDetail.any { it.isDigit() }) {
                    Uri.parse("tel:${Uri.encode(action.targetDetail)}")
                } else {
                    Uri.parse("tel:")
                }
                val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Opened dialer for ${action.targetName}."
            }
            PhoneActionType.SMS -> {
                val phone = action.targetDetail.filter { it.isDigit() || it == '+' }
                val uri = Uri.parse("smsto:$phone")
                val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                    putExtra("sms_body", action.messageBody)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Prepared message to ${action.targetName}."
            }
            PhoneActionType.OPEN_APP -> {
                val launch = context.packageManager.getLaunchIntentForPackage(action.packageName)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    "Opened ${action.targetName}."
                } else {
                    val webFallback = when (action.packageName) {
                        "com.instagram.android" -> "https://www.instagram.com"
                        "com.google.android.youtube" -> "https://www.youtube.com"
                        "com.whatsapp" -> "https://web.whatsapp.com"
                        else -> "https://www.google.com"
                    }
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(webFallback)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    "${action.targetName} app not installed — opened in browser."
                }
            }
            PhoneActionType.OPEN_REELS, PhoneActionType.OPEN_WHATSAPP_CHAT -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(action.deepLink)).apply {
                    if (context.packageManager.getLaunchIntentForPackage(action.packageName) != null) {
                        setPackage(action.packageName)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Opened ${action.targetName}."
            }
        }
    }
}
