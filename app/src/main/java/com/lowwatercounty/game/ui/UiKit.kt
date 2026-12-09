package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import com.lowwatercounty.game.R
import com.lowwatercounty.game.media.PixelAssetStore

class UiKit(
    private val context: Context,
    private val assets: PixelAssetStore
) {
    val riverInk = ContextCompat.getColor(context, R.color.lc_river_ink)
    val panelPine = ContextCompat.getColor(context, R.color.lc_panel_pine)
    val paper = ContextCompat.getColor(context, R.color.lc_paper)
    val amber = ContextCompat.getColor(context, R.color.lc_signal_amber)
    val rust = ContextCompat.getColor(context, R.color.lc_rust)
    val moss = ContextCompat.getColor(context, R.color.lc_moss)
    val alert = ContextCompat.getColor(context, R.color.lc_alert)
    val recovery = ContextCompat.getColor(context, R.color.lc_recovery)

    fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()

    fun panel(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = ContextCompat.getDrawable(context, R.drawable.lc_panel)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(10)
        }
    }

    fun titleText(text: String, color: Int = paper): TextView = TextView(context).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(4) }
    }

    fun sectionHeader(text: String): TextView = TextView(context).apply {
        this.text = text.uppercase(java.util.Locale.US)
        setTextColor(amber)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTypeface(null, Typeface.BOLD)
        letterSpacing = 0.06f
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(4)
            bottomMargin = dp(6)
        }
    }

    fun bodyText(text: String, color: Int = paper, bold: Boolean = false): TextView = TextView(context).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        if (bold) setTypeface(null, Typeface.BOLD)
        setLineSpacing(dp(2).toFloat(), 1.05f)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }
    }

    fun primaryButton(label: String, enabled: Boolean = true, onClick: () -> Unit): Button {
        val themed = ContextThemeWrapper(context, R.style.LowwaterAction)
        return Button(themed, null, 0).apply {
            text = label
            background = ContextCompat.getDrawable(context, R.drawable.lc_button)
            setTextColor(ContextCompat.getColorStateList(context, R.color.lc_button_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            minHeight = dp(48)
            minWidth = dp(48)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            isEnabled = enabled
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            setOnClickListener { onClick() }
        }
    }

    fun secondaryButton(label: String, enabled: Boolean = true, onClick: () -> Unit): Button {
        val themed = ContextThemeWrapper(context, R.style.LowwaterSecondaryAction)
        return Button(themed, null, 0).apply {
            text = label
            background = ContextCompat.getDrawable(context, R.drawable.lc_secondary_button)
            setTextColor(ContextCompat.getColorStateList(context, R.color.lc_secondary_button_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            minHeight = dp(48)
            minWidth = dp(48)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            isEnabled = enabled
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            setOnClickListener { onClick() }
        }
    }

    fun pixelIcon(assetPath: String, sizeDp: Int = 24, contentDesc: String? = null): ImageView {
        val bmp = assets.getBitmap(assetPath)
        return ImageView(context).apply {
            if (bmp != null) {
                val drawable = BitmapDrawable(context.resources, bmp).apply {
                    setFilterBitmap(false)
                    setAntiAlias(false)
                }
                setImageDrawable(drawable)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            if (contentDesc == null) {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            } else {
                contentDescription = contentDesc
            }
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
                gravity = Gravity.CENTER_VERTICAL
            }
        }
    }

    fun portraitImage(assetPath: String, widthDp: Int = 72, heightDp: Int = 84, speakerName: String): ImageView {
        val bmp: Bitmap? = assets.getBitmap(assetPath)
        return ImageView(context).apply {
            if (bmp != null) {
                val drawable = BitmapDrawable(context.resources, bmp).apply {
                    setFilterBitmap(false)
                    setAntiAlias(false)
                }
                setImageDrawable(drawable)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "$speakerName portrait"
            layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(heightDp)).apply {
                marginEnd = dp(12)
                gravity = Gravity.TOP
            }
        }
    }

    fun iconTextRow(iconAsset: String, text: String, color: Int = paper, bold: Boolean = false): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            addView(pixelIcon(iconAsset, 22).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
            })
            addView(TextView(context).apply {
                this.text = text
                setTextColor(color)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                if (bold) setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }

    /**
     * Accessible small-screen-safe confirmation dialog: wraps, scrolls, and keeps both buttons reachable
     * at 320 dp width and 200% system font scale (PRD Gate G4).
     */
    fun showAccessibleConfirmDialog(
        title: String,
        message: String,
        confirmLabel: String,
        cancelLabel: String = "Cancel",
        onConfirm: () -> Unit
    ) {
        val scroll = ScrollView(context).apply {
            setBackgroundColor(riverInk)
            isFillViewport = true
        }
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        var dialog: AlertDialog? = null
        box.addView(titleText(title, amber))
        box.addView(bodyText(message, paper))
        box.addView(primaryButton(confirmLabel) {
            dialog?.dismiss()
            onConfirm()
        })
        box.addView(secondaryButton(cancelLabel) {
            dialog?.dismiss()
        })
        scroll.addView(box)

        dialog = AlertDialog.Builder(context)
            .setView(scroll)
            .setCancelable(true)
            .create()
        dialog.show()
    }
}
