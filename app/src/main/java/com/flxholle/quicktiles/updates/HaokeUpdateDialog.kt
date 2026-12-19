package com.flxholle.quicktiles.updates

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.AppCompatButton
import com.flxholle.quicktiles.R
import com.flxholle.quicktiles.utils.AppLanguageHelper
import java.util.Locale

object HaokeUpdateDialog {
    fun show(
        context: Context,
        client: HaokeUpdateClient,
        release: HaokeUpdateModels.Release,
        manual: Boolean,
    ): Boolean {
        if (context is Activity && (context.isFinishing || context.isDestroyed)) {
            return false
        }
        val isZh = AppLanguageHelper.isChinesePrimary()
        val notes = if (isZh) {
            release.notesZh.ifBlank { release.notesEn }
        } else {
            release.notesEn.ifBlank { release.notesZh }
        }
        val sizeMb = String.format(Locale.US, "%.2f MB", release.sizeBytes / (1024.0 * 1024.0))
        val versionLine = context.getString(R.string.update_dialog_version, release.versionName, sizeMb)

        return client.present(
            release = release,
            manual = manual,
            presenter = object : HaokeUpdateClient.OfferPresenter {
                override fun show(release: HaokeUpdateModels.Release) {
                    var actionTaken = false
                    val themed = ContextThemeWrapper(context, R.style.myDialog)
                    val view = LayoutInflater.from(themed).inflate(R.layout.dialog_25d_message, null, false)
                    val titleTv = view.findViewById<TextView>(R.id.dlg_title)
                    val bodyTv = view.findViewById<TextView>(R.id.dlg_body)
                    val neutralBtn = view.findViewById<AppCompatButton>(R.id.dlg_btn_neutral)
                    val negBtn = view.findViewById<AppCompatButton>(R.id.dlg_btn_negative)
                    val posBtn = view.findViewById<AppCompatButton>(R.id.dlg_btn_positive)

                    titleTv.setText(R.string.update_dialog_title)
                    bodyTv.text = if (notes.isNotBlank()) "$versionLine\n\n$notes" else versionLine

                    neutralBtn.visibility = View.VISIBLE
                    neutralBtn.setText(R.string.update_action_ignore)
                    negBtn.visibility = View.VISIBLE
                    negBtn.setText(R.string.update_action_later)
                    posBtn.setText(R.string.update_action_download)

                    val dialog = AlertDialog.Builder(themed)
                        .setView(view)
                        .setOnDismissListener {
                            if (!actionTaken) {
                                client.onOfferClosed()
                            }
                        }
                        .create()
                    dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
                    dialog.window?.setDimAmount(0.55f)

                    neutralBtn.setOnClickListener {
                        actionTaken = true
                        client.dismissOfferIgnore(release.versionCode)
                        dialog.dismiss()
                    }
                    negBtn.setOnClickListener {
                        actionTaken = true
                        client.dismissOfferLater(release.versionCode)
                        dialog.dismiss()
                    }
                    posBtn.setOnClickListener {
                        actionTaken = true
                        client.onOfferClosed()
                        dialog.dismiss()
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl))
                        runCatching { context.startActivity(intent) }.onFailure {
                            Toast.makeText(context, R.string.error_open_browser, Toast.LENGTH_SHORT).show()
                        }
                    }
                    dialog.show()
                }
            },
        )
    }
}
