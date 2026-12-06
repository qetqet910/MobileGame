package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.input.InputSnapshot

/**
 * InputSnapshot은 "지금 누르고 있는가"만 알려 줍니다.
 * 이전 프레임과 비교해서 "방금 눌렀다(pressed)", "방금 뗐다(released)"를 만듭니다.
 */
class TouchTracker {
    var pressed = false
        private set
    var released = false
        private set
    var holding = false
        private set
    var x = 0f
        private set
    var y = 0f
        private set

    fun update(input: InputSnapshot) {
        pressed = input.touching && !holding
        released = !input.touching && holding
        holding = input.touching
        // 손을 뗀 프레임에는 마지막으로 누르던 위치를 그대로 씁니다.
        if (input.touching) {
            x = input.worldX
            y = input.worldY
        }
    }
}
