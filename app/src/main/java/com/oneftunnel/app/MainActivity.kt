package com.oneftunnel.app

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Starter UI only. The original APK's complete UI/navigation has not yet been decompiled. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }
        root.addView(TextView(this).apply {
            text = "1FTunnel — reconstruction starter\n\nSSH • Xray • SlowDNS\n\nCore integration is not wired yet."
            textSize = 20f
            gravity = Gravity.CENTER
        })
        setContentView(root)
    }
}
