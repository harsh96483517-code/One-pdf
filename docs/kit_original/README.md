# Liquid Glass Kit

Ye wahi liquid glass hai jo H PDF mein hai, ek alag kit mein. Kisi bhi Android app mein lagao.
Backdrop library (Kyant0, Apache-2.0) par bana hai: https://github.com/Kyant0/AndroidLiquidGlass

## Kit mein kya hai

| File | Kaam |
|---|---|
| `kotlin/LiquidGlassKit.kt` | Asli liquid glass: `liquidGlass()` modifier, tab dock (drag se), round button, animated popup menu, backdrop hosts |
| `kotlin/ViewThemeColors.kt` | XML/Material app ke theme se glass ke colors uthata hai |
| `kotlin/GlassSheet.kt` | BottomSheet ko glass banata hai (blur + translucent) |
| `res/color/*`, `res/drawable/*` | Compose ke bina bhi chalne wale glass backgrounds (pill, circle, sheet, chips) |
| `gradle/GRADLE_SETUP.txt` | Dependencies aur versions jo kaam kar chuke hain |
| `example/*` | View-based aur Compose-only app ka example |

## Lagane ke steps

1. `gradle/GRADLE_SETUP.txt` ke hisaab se Gradle badlo (compose plugin + 5 dependencies).
2. `kotlin/*.kt` ko apne project mein copy karo. Har file ki pehli `package com.example.liquidglass` line apne package se badlo.
3. Agar app XML/Material wali hai to `res/color` aur `res/drawable` bhi copy karo.
4. Use karo:

**XML (View) wala app:** screen ke upar ek `ComposeView` rakho aur `ViewBackdropHost(sourceView = tumhari_list_ya_pager, ...)` mein glass pieces rakho. Source view har frame backdrop mein draw hota hai, to glass scroll ke saath chalta hai. Dekho `example/ExampleViewApp.kt`.

**Compose-only app:** `ComposeBackdropHost(background = { ... }, glass = { backdrop -> ... })`. Dekho `example/ExampleComposeApp.kt`.

**Sirf look (Compose ke bina):** `android:background="@drawable/bg_glass_pill"` (ya `bg_glass_circle`) kisi bhi View par, aur `GlassSheet.apply(dialog, R.drawable.bg_glass_sheet)` bottom sheet par.

## Zaroori baatein

- Versions mat badlo: `backdrop 2.x` aur `Compose 1.12` ke liye API 37 aur naya AGP chahiye, warna build `checkDebugAarMetadata` par rukta hai.
- Lens (kinaaron par bend hona) Android 13+ par chalta hai. Purane phones par sirf blur milta hai.
- Glass tabhi achha dikhta hai jab uske peeche kuch content ho. Khaali background par sirf shishe jaisa surface dikhega.
- View wale app mein source view har frame draw hota hai, to bahut bhaari screen par battery thodi zyada lagti hai.
- `GlassPopupMenu` ko button ke theek upar, neeche-daayein corner mein rakho (animation wahin se ugti hai).
- License: Backdrop library Apache-2.0 hai, uska notice apne app mein rakhna.
- Ye kit maine compile karke test nahi kiya. H PDF mein inhi tukdon ka chalta hua version hai, par alag app mein pehli baar lagane par chhoti galtiyan aa sakti hain.
