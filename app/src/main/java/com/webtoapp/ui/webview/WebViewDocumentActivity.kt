package com.webtoapp.ui.webview

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.webtoapp.WebToAppApplication

open class WebViewDocumentActivity : WebViewActivity() {

    companion object {
        private const val CLOSE_DOCUMENTS = "com.webtoapp.CLOSE_PREVIEW_DOCUMENTS"

        fun finishAllDocumentTasks() {
            val context = WebToAppApplication.getInstance()
            context.sendBroadcast(Intent(CLOSE_DOCUMENTS).setPackage(context.packageName))
        }
    }

    internal var launchedInSeparateTask: Boolean = false
        private set

    private val closeDocuments = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!launchedInSeparateTask && !isFinishing) finishAndRemoveTask()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        launchedInSeparateTask = intent.getBooleanExtra(EXTRA_SEPARATE_TASK, false)
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(this, closeDocuments, IntentFilter(CLOSE_DOCUMENTS), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onDestroy() {
        unregisterReceiver(closeDocuments)
        super.onDestroy()
    }
}
