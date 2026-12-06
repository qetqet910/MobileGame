package kr.ac.lecture.mobilegame

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import kr.ac.lecture.mobilegame.foundation.core.GameSurfaceView
import kr.ac.lecture.mobilegame.foundation.debug.DebugRuntime
import kr.ac.lecture.mobilegame.foundation.audio.SoundManager
import kr.ac.lecture.mobilegame.game.tactics.GameRouter
import kr.ac.lecture.mobilegame.game.tactics.MusicPlayer
import kr.ac.lecture.mobilegame.game.tactics.Sfx
import kr.ac.lecture.mobilegame.game.tactics.TacticsSpriteCatalog

/** 사용할 게임과 그림·소리를 구성하고, Android의 시작·중지·종료를 연결합니다. */
class MainActivity : Activity() {
    private lateinit var gameView: GameSurfaceView
    private lateinit var sound: SoundManager
    private lateinit var music: MusicPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DebugRuntime.initialize(applicationContext)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // 효과음 8개를 쓰므로 채널을 최대치(8)로 엽니다.
        sound = SoundManager(this, channelCount = 8)
        music = MusicPlayer(this, R.raw.bgm_noir)
        // 9:16으로 고정해서 기기 해상도가 달라도 보드 비율이 유지되게 합니다.
        // 픽셀아트라서 nearestFiltering으로 확대해도 흐려지지 않게 합니다.
        gameView = GameSurfaceView(this, contentAspectRatio = 9f / 16f, nearestFiltering = true) { resources ->
            // 룰렛 택틱스: 타이틀 → 플레이 → 결과를 GameRouter가 전환합니다.
            // 슈팅 샘플(ShooterScene)은 참고용으로 game 패키지에 그대로 남겨 두었습니다.
            val sprites = TacticsSpriteCatalog.load(resources)
            GameRouter(sprites = sprites, sfx = Sfx(sound))
        }
        setContentView(gameView)
    }

    override fun onResume() {
        super.onResume()
        sound.onHostResume()
        music.resume()
        gameView.onHostResume()
    }

    override fun onPause() {
        gameView.onHostPause()
        sound.onHostPause()
        music.pause()
        super.onPause()
    }

    override fun onDestroy() {
        sound.release()
        music.release()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && ::gameView.isInitialized) gameView.clearInput()
    }
}
