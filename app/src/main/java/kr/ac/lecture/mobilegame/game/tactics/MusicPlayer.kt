package kr.ac.lecture.mobilegame.game.tactics

import android.content.Context
import android.media.MediaPlayer

/**
 * 배경음악 반복 재생입니다. 베이스의 SoundManager(SoundPool)는 짧은 효과음용이라
 * 24초짜리 곡은 Android의 MediaPlayer로 따로 재생합니다.
 * MainActivity의 onResume/onPause/onDestroy에서 resume/pause/release를 부릅니다.
 */
class MusicPlayer(context: Context, resourceId: Int, volume: Float = 0.45f) {
    private val player: MediaPlayer? = MediaPlayer.create(context, resourceId)?.apply {
        isLooping = true
        setVolume(volume, volume)
    }

    fun resume() {
        player?.start()
    }

    fun pause() {
        if (player?.isPlaying == true) player.pause()
    }

    fun release() {
        player?.release()
    }
}
