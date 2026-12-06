package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.foundation.audio.SoundManager

/**
 * 효과음 8개를 SoundManager의 채널 0~7에 한 번만 등록하고, 이벤트가 생기면 재생합니다.
 * (SoundManager는 MainActivity에서 channelCount = 8로 만듭니다.)
 * 같은 채널을 너무 자주 다시 재생하면 소리가 끊기므로 채널마다 최소 간격을 둡니다.
 */
class Sfx(private val sound: SoundManager?) {
    // 채널 번호 = 배열 순서입니다. 아래 shot()~heal() 함수의 번호와 맞춰야 합니다.
    private val resourceIds = intArrayOf(
        R.raw.sfx_shot, R.raw.sfx_hit, R.raw.sfx_coin, R.raw.sfx_spin,
        R.raw.sfx_promote, R.raw.sfx_nudge, R.raw.sfx_boss, R.raw.sfx_heal,
    )
    private val volumes = floatArrayOf(0.5f, 0.7f, 0.5f, 0.6f, 0.8f, 0.8f, 0.9f, 0.5f)
    /** 같은 소리를 다시 낼 수 있을 때까지의 최소 간격(초). */
    private val minIntervals = floatArrayOf(0.07f, 0.08f, 0.06f, 0.05f, 0.2f, 0.2f, 0.5f, 0.15f)
    private val waitLeft = FloatArray(resourceIds.size)

    init {
        if (sound != null) {
            for (channel in resourceIds.indices) {
                sound.register(channel, sound.loadSound(resourceIds[channel], volume = volumes[channel]))
            }
        }
    }

    fun update(deltaTime: Float) {
        for (i in waitLeft.indices) waitLeft[i] -= deltaTime
    }

    fun shot() = play(0)
    fun hit() = play(1)
    fun coin() = play(2)
    fun spin() = play(3)
    fun promote() = play(4)
    fun nudge() = play(5)
    fun boss() = play(6)
    fun heal() = play(7)

    private fun play(channel: Int) {
        if (waitLeft[channel] > 0f) return
        waitLeft[channel] = minIntervals[channel]
        sound?.play(channel)
    }
}
