// Makes a BottomSheetDialog look like glass: translucent surface + blur behind it (Android 12+).
// Needs the drawable res/drawable/bg_glass_sheet.xml and the colors from this kit.

package com.harsh.hpdf.glass

import android.os.Build
import android.view.View
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import com.google.android.material.bottomsheet.BottomSheetDialog

object GlassSheet {
    /** Call right after dialog.setContentView(...). Example: GlassSheet.apply(dialog, R.drawable.bg_glass_sheet) */
    fun apply(dialog: BottomSheetDialog, @DrawableRes background: Int) {
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.background =
            AppCompatResources.getDrawable(dialog.context, background)
        dialog.window?.setDimAmount(0.12f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dialog.window?.setBackgroundBlurRadius(100)
        }
    }
}
