# 🐷 Tab Pigs

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-blue.svg)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-green.svg)](https://developer.android.com/jetpack/compose)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-orange.svg)](https://developer.android.com/about/versions/nougat)

Tab Pigs is an addictive farm-themed casual Android game. Inspired by the classic "Whack-a-Mole" mechanics, this game challenges players to tap on popping pigs as fast as possible, collect rare golden pigs, and avoid time bomb traps!

## 📸 Preview
<p align="center">
  <img src="./images/menu_screen.jpg" width="250" alt="Main Menu">
  <img src="./images/saga_map_screen_lv_1.jpg" width="250" alt="Saga Map 1">
  <img src="./images/saga_map_screen_lv_10.jpg" width="250" alt="Saga Map 2">
  <img src="./images/play_screen.jpg" width="250" alt="Game Play Screen">
  <img src="./images/play_boss_screen.jpg" width="250" alt="Game Play Boss Screen">
</p>

## ✨ Key Features
* **Dynamic Item Spawning:**
    * Normal Pig = +1 Point
    * Golden Pig = +3 Points
    * Random Bomb = -1 Point
* **Saga Map Journey (Lv. 1–10):** Follow a winding level map with auto-saved progress. New players jump straight into Level 1, while returning players resume from the Saga Map.
* **Boss Battle Arena (Lv. 10):** Face the Boss Pig in a special 2x2 arena with a Boss HP bar, hit animations, and surprise Pig Bomb traps that heal the boss (+5 HP) if tapped.
* **Dynamic Audio:** Features upbeat country background music that automatically switches to Boss Battle music in boss stages, complete with a mute toggle and tap sound effects.

## 🛠️ Tech Stack & Architecture
This game is built using modern native Android technologies:
* **Language:** Kotlin
* **UI Framework:** Jetpack Compose
* **Navigation:** Jetpack Navigation Compose
* **Local Storage:** Jetpack DataStore (Preferences)
* **Asynchronous:** Kotlin Coroutines & Flow
* **Audio:** MediaPlayer API & SoundPool
* **Monetization:** Google Mobile Ads SDK (Interstitial Ads)

## 🎵 Music Credit
* **Background Music:** [Bright Sun - Optimistic Country Music Loop](https://pixabay.com/music/upbeat-bright-sun-optimistic-country-music-loop-459690/) by **sonican** (via Pixabay).
* **Boss Music:** [OpenMindAudio - Japanese Gaming Boss Battle Music](https://pixabay.com/music/video-games-japanese-gaming-boss-battle-music-624650/) by **OpenMindAudio** (via Pixabay).

## 📌 ToDo Features
- [x] Add save/load memory system.
- [ ] Add Lv.11 - more
- [ ] add Achievements Google Play
- [ ] And many more...