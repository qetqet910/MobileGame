package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.input.InputSnapshot
import kr.ac.lecture.mobilegame.foundation.scene.Scene
import kr.ac.lecture.mobilegame.foundation.scene.SceneManager

/**
 * 장면 전환 담당입니다. 베이스의 SceneManager는 GameRenderer 안에 숨어 있어서 Scene이 꺼내 쓸 수 없습니다.
 * 그래서 이 Scene이 자기 SceneManager를 하나 더 갖고, 각 장면은 router의 함수를 불러 전환을 요청합니다.
 */
class GameRouter(private val sprites: TacticsSprites, private val sfx: Sfx) : Scene {
    private val scenes = SceneManager(TitleScene(this, sprites))

    fun showTitle() = scenes.change(TitleScene(this, sprites))
    fun startGame() = scenes.change(PlayScene(this, sprites, sfx))
    fun showResult(won: Boolean, round: Int) = scenes.change(ResultScene(this, sprites, won, round))

    override fun resize(width: Int, height: Int) = scenes.resize(width, height)
    override fun update(deltaTime: Float, input: InputSnapshot) = scenes.update(deltaTime, input)
    override fun draw(renderer: Renderer2D) = scenes.draw(renderer)
}
