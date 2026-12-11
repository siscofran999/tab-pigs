package com.sisco.tabpigs.utils

import androidx.annotation.DrawableRes
import com.sisco.tabpigs.R

data class LevelThemeAssets(
    @DrawableRes val backgroundRes: Int,
    @DrawableRes val holeRes: Int,
    @DrawableRes val normalPigRes: Int,
    @DrawableRes val goldenPigRes: Int,
    @DrawableRes val bombPigRes: Int
)

fun getLevelThemeAssets(level: Int): LevelThemeAssets {
    return if (level <= 10) {
        LevelThemeAssets(
            backgroundRes = R.drawable.bg_whack_mole_lv1_10,
            holeRes = R.drawable.ic_mole_lv_1_10,
            normalPigRes = R.drawable.ic_pig_lv_1_10,
            goldenPigRes = R.drawable.ic_pig_golden_lv_1_10,
            bombPigRes = R.drawable.ic_pig_bomb_lv_1_10
        )
    } else {
        LevelThemeAssets(
            backgroundRes = R.drawable.bg_whack_mole_lv11_20,
            holeRes = R.drawable.ic_mole_lv_11_20,
            normalPigRes = R.drawable.ic_pig_lv_11_20,
            goldenPigRes = R.drawable.ic_pig_golden_lv_11_20,
            bombPigRes = R.drawable.ic_pig_bomb_lv_11_20
        )
    }
}
