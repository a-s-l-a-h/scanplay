package app.scanplay

import android.app.Application
import app.scanplay.data.DefaultGame
import app.scanplay.data.GameRepository
import app.scanplay.data.Settings
import app.scanplay.game.GamePage

class App : Application() {
    lateinit var repo: GameRepository
    lateinit var settings: Settings

    override fun onCreate() {
        super.onCreate()
        repo = GameRepository(filesDir)
        settings = Settings(this)

        // DefaultGame: on the very first launch, add the built-in game as a normal card.
        // To remove this feature, delete this line and the DefaultGame.kt file.
        DefaultGame.seedIfFirstRun(this, repo)

        // Read frame.html into memory on a background thread, so opening a game
        // never waits for disk. Errors are ignored: GameActivity will just read it itself.
        Thread { runCatching { GamePage.template(this) } }.start()
    }
}