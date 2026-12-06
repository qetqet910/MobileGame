package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.graphics.ResourceManager
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteSheetLoader
import kr.ac.lecture.mobilegame.game.sprite.UiSpriteCatalog

/** 캐릭터 한 명의 애니메이션 묶음입니다(각 4프레임). */
class FighterFrames(
    val idle: List<SpriteRegion>,
    val walk: List<SpriteRegion>,
    val attack: List<SpriteRegion>,
    val dead: List<SpriteRegion>,
)

/** 스테이지 배경 한 세트입니다. */
class StageBackdrop(val sky: SpriteRegion, val far: SpriteRegion, val near: SpriteRegion, val street: SpriteRegion)

/** UI 판 그림들입니다. */
class UiSprites(
    val slotFrame: SpriteRegion,
    val spinButton: SpriteRegion,
    val fightButton: SpriteRegion,
    val benchSlot: SpriteRegion,
    val hud: SpriteRegion,
    val bottom: SpriteRegion,
    val caseFile: SpriteRegion,
    val arrow: SpriteRegion,
    val traitIcons: List<SpriteRegion>,
)

/** 미리 그려 둔 한글 문구 이미지입니다(폰트 렌더링 대신). */
class TextSprites(
    val title: SpriteRegion,
    val subtitle: SpriteRegion,
    val tapStart: SpriteRegion,
    val win: SpriteRegion,
    val lose: SpriteRegion,
    val promoTitle: SpriteRegion,
    val mergeHint: SpriteRegion,
    val closeHint: SpriteRegion,
    val nudgeHint: SpriteRegion,
    val stageNames: List<SpriteRegion>,
    val bossNames: List<SpriteRegion>,
    val bossDescriptions: List<SpriteRegion>,
    /** heroNames[영웅 id][레벨-1] */
    val heroNames: List<List<SpriteRegion>>,
    val heroDescriptions: List<List<SpriteRegion>>,
)

/** 이 게임이 쓰는 그림 전부입니다. tools/gen_assets.py가 만든 PNG와 베이스의 숫자·하트를 씁니다. */
class TacticsSprites(
    val units: List<FighterFrames>,
    val enemies: List<FighterFrames>,
    val hitSpark: List<SpriteRegion>,
    val potionSplash: List<SpriteRegion>,
    val heal: List<SpriteRegion>,
    val smoke: List<SpriteRegion>,
    val cash: SpriteRegion,
    val hideout: SpriteRegion,
    val stages: List<StageBackdrop>,
    val ui: UiSprites,
    val text: TextSprites,
    val digits: List<SpriteRegion>,
    val heart: SpriteRegion,
)

object TacticsSpriteCatalog {
    fun load(resources: ResourceManager): TacticsSprites {
        val loader = SpriteSheetLoader(resources)
        // 캐릭터 시트: 4열 × 4행 = 대기 / 걷기 / 공격 / 쓰러짐
        fun fighter(resourceId: Int): FighterFrames {
            val sheet = loader.load(resourceId, columns = 4, rows = 4)
            return FighterFrames(sheet.row(0), sheet.row(1), sheet.row(2), sheet.row(3))
        }
        fun whole(resourceId: Int): SpriteRegion = loader.load(resourceId, columns = 1, rows = 1).region(0, 0)
        fun wholeList(vararg ids: Int): List<SpriteRegion> = ids.map { whole(it) }

        val fx = loader.load(R.drawable.fx_sprites, columns = 4, rows = 4)
        val baseUi = UiSpriteCatalog.load(resources)
        return TacticsSprites(
            // 순서는 GameData의 UnitSpec.id / EnemySpec.id와 같아야 합니다.
            units = listOf(
                fighter(R.drawable.unit_enforcer), fighter(R.drawable.unit_hitman), fighter(R.drawable.unit_sniper),
                fighter(R.drawable.unit_bodyguard), fighter(R.drawable.unit_alchemist),
            ),
            enemies = listOf(
                fighter(R.drawable.enemy_thug), fighter(R.drawable.enemy_gunman), fighter(R.drawable.enemy_cop),
                fighter(R.drawable.enemy_golem), fighter(R.drawable.enemy_boss),
                fighter(R.drawable.enemy_boss_docks), fighter(R.drawable.enemy_boss_chief),
            ),
            hitSpark = fx.row(0),
            potionSplash = fx.row(1),
            heal = fx.row(2),
            smoke = fx.row(3),
            cash = whole(R.drawable.icon_cash),
            hideout = whole(R.drawable.bg_hideout),
            stages = listOf(
                StageBackdrop(whole(R.drawable.bg_sky_1), whole(R.drawable.bg_far_1), whole(R.drawable.bg_near_1), whole(R.drawable.bg_street_1)),
                StageBackdrop(whole(R.drawable.bg_sky_2), whole(R.drawable.bg_far_2), whole(R.drawable.bg_near_2), whole(R.drawable.bg_street_2)),
                StageBackdrop(whole(R.drawable.bg_sky_3), whole(R.drawable.bg_far_3), whole(R.drawable.bg_near_3), whole(R.drawable.bg_street_3)),
            ),
            ui = UiSprites(
                slotFrame = whole(R.drawable.ui_slot_frame),
                spinButton = whole(R.drawable.ui_button_spin),
                fightButton = whole(R.drawable.ui_button_fight),
                benchSlot = whole(R.drawable.ui_bench_slot),
                hud = whole(R.drawable.ui_hud),
                bottom = whole(R.drawable.ui_bottom),
                caseFile = whole(R.drawable.ui_case_file),
                arrow = whole(R.drawable.icon_arrow),
                traitIcons = loader.load(R.drawable.icons_traits, columns = 5, rows = 1).row(0),
            ),
            text = TextSprites(
                title = whole(R.drawable.txt_title),
                subtitle = whole(R.drawable.txt_subtitle),
                tapStart = whole(R.drawable.txt_tap_start),
                win = whole(R.drawable.txt_win),
                lose = whole(R.drawable.txt_lose),
                promoTitle = whole(R.drawable.txt_promo_title),
                mergeHint = whole(R.drawable.txt_merge_hint),
                closeHint = whole(R.drawable.txt_close_hint),
                nudgeHint = whole(R.drawable.txt_nudge_hint),
                stageNames = wholeList(R.drawable.txt_stage_1, R.drawable.txt_stage_2, R.drawable.txt_stage_3),
                bossNames = wholeList(R.drawable.txt_boss_1, R.drawable.txt_boss_2, R.drawable.txt_boss_3),
                bossDescriptions = wholeList(R.drawable.txt_boss_1_desc, R.drawable.txt_boss_2_desc, R.drawable.txt_boss_3_desc),
                heroNames = listOf(
                    wholeList(R.drawable.txt_u0_1_name, R.drawable.txt_u0_2_name, R.drawable.txt_u0_3_name),
                    wholeList(R.drawable.txt_u1_1_name, R.drawable.txt_u1_2_name, R.drawable.txt_u1_3_name),
                    wholeList(R.drawable.txt_u2_1_name, R.drawable.txt_u2_2_name, R.drawable.txt_u2_3_name),
                    wholeList(R.drawable.txt_u3_1_name, R.drawable.txt_u3_2_name, R.drawable.txt_u3_3_name),
                    wholeList(R.drawable.txt_u4_1_name, R.drawable.txt_u4_2_name, R.drawable.txt_u4_3_name),
                ),
                heroDescriptions = listOf(
                    wholeList(R.drawable.txt_u0_1_desc, R.drawable.txt_u0_2_desc, R.drawable.txt_u0_3_desc),
                    wholeList(R.drawable.txt_u1_1_desc, R.drawable.txt_u1_2_desc, R.drawable.txt_u1_3_desc),
                    wholeList(R.drawable.txt_u2_1_desc, R.drawable.txt_u2_2_desc, R.drawable.txt_u2_3_desc),
                    wholeList(R.drawable.txt_u3_1_desc, R.drawable.txt_u3_2_desc, R.drawable.txt_u3_3_desc),
                    wholeList(R.drawable.txt_u4_1_desc, R.drawable.txt_u4_2_desc, R.drawable.txt_u4_3_desc),
                ),
            ),
            // 베이스 숫자·하트 시트는 칸 안에 여백이 많아서 그림이 있는 부분만 잘라 씁니다.
            digits = baseUi.digits.map { it.crop(0.2f, 0.25f, 0.84f, 0.95f) },
            heart = baseUi.healthFull.crop(0.2f, 0.36f, 0.98f, 1f),
        )
    }
}

/** 그림의 픽셀 비율을 유지하는 세로 크기입니다. NDC는 가로·세로 길이가 달라서 ASPECT를 곱합니다. */
fun heightFor(region: SpriteRegion, width: Float): Float =
    width * (region.heightPixels / region.widthPixels) * Layout.ASPECT

/**
 * 문구 이미지를 그립니다. 문구는 1080×1920 화면 기준 1픽셀 = 1픽셀로 만들었으므로
 * 가로 NDC = 픽셀/540, 세로 NDC = 픽셀/960 입니다.
 */
fun Renderer2D.drawText(region: SpriteRegion, x: Float, y: Float, scale: Float = 1f, tint: Color = Palette.WHITE) {
    drawSprite(region, Vec2(x, y), Vec2(region.widthPixels / 540f * scale, region.heightPixels / 960f * scale), tint = tint)
}

/** 숫자 텍스처로 정수를 그립니다. HUD 숫자는 모두 이것을 씁니다. */
class NumberDrawer(private val digits: List<SpriteRegion>) {
    fun draw(renderer: Renderer2D, value: Int, centerX: Float, centerY: Float, height: Float, color: Color = Palette.WHITE) {
        val text = value.coerceAtLeast(0).toString()
        // 잘라 낸 숫자 그림의 가로/세로 픽셀 비율은 0.73입니다.
        val digitWidth = height * 0.73f / Layout.ASPECT
        val spacing = digitWidth * 0.85f
        val startX = centerX - spacing * (text.length - 1) / 2f
        text.forEachIndexed { i, ch ->
            renderer.drawSprite(digits[ch - '0'], Vec2(startX + i * spacing, centerY), Vec2(digitWidth, height), tint = color)
        }
    }
}
