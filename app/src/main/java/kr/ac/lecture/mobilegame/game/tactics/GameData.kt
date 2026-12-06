package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.graphics.Color

/*
 * 밸런스 데이터만 모아 둔 파일입니다. 확률·수치·라운드 구성은 여기서만 바꿉니다.
 * 거리(사거리·이동 속도·탄속)는 전투 화면의 가로 단위입니다(화면 가로 전체 = 2.0).
 * 컨셉: 하드보일드 판타지 - 1920~50년대 느와르 도시의 해결사들 vs 뒷골목 범죄 조직.
 * 레벨 디자인 설명은 design/LEVEL_DESIGN.md 에 있습니다.
 */

/** 싸우는 캐릭터의 공통 수치입니다. projectileSpeed가 0이면 근접 공격입니다. */
data class CombatStats(
    val hp: Float,
    val damage: Float,
    val cooldownSeconds: Float,
    val range: Float,
    val moveSpeed: Float,
    val armor: Float = 0f,
    val projectileSpeed: Float = 0f,
    val splashRadius: Float = 0f,
    val healAmount: Float = 0f,
)

/** 승급하면 얻는 특성입니다. 레벨 2에서 하나, 레벨 3에서 하나를 더 얻고 둘 다 유지됩니다. */
enum class Trait {
    FAST_ATTACK,  // 공격 속도 +30%
    KILL_HEAL,    // 적을 쓰러뜨리면 체력 회복
    DOUBLE_SHOT,  // 한 번에 두 발
    EXECUTE,      // 체력이 적은 적에게 피해 2배
    CRIT,         // 확률 치명타
    PIERCE,       // 총알 관통
    ARMOR_UP,     // 방어력 증가
    REVIVE,       // 한 번 부활
    GROUP_HEAL,   // 주변 동료도 치료
    BIG_SPLASH,   // 물약 폭발 범위 2배
}

/** 특성 수치입니다. */
object Traits {
    const val FAST_ATTACK_COOLDOWN = 0.77f
    const val KILL_HEAL_RATIO = 0.25f
    const val EXECUTE_HP_RATIO = 0.3f
    const val EXECUTE_MULTIPLIER = 2f
    const val CRIT_CHANCE = 0.25f
    const val CRIT_MULTIPLIER = 2f
    const val PIERCE_DAMAGE_RATIO = 0.7f
    const val PIERCE_REACH = 0.5f
    const val ARMOR_BONUS = 4f
    const val REVIVE_HP_RATIO = 0.5f
    const val GROUP_HEAL_RADIUS = 0.3f
    const val GROUP_HEAL_RATIO = 0.5f
    const val SPLASH_MULTIPLIER = 2f
}

/**
 * 우리 영웅 한 종류입니다. id는 스프라이트·문구 순서(TacticsSpriteCatalog)와 같습니다.
 * promotionTraits[0]은 레벨 2, [1]은 레벨 3에서 얻는 특성입니다.
 */
data class UnitSpec(val id: Int, val color: Color, val stats: CombatStats, val promotionTraits: List<Trait>) {
    fun traitsAt(level: Int): Set<Trait> = promotionTraits.take((level - 1).coerceIn(0, 2)).toSet()
}

/**
 * 적 한 종류입니다. scale은 그림 크기 배율, baseDamage는 은신처에 도착했을 때 깎는 체력입니다.
 * 보스 능력: cleaveRadius > 0 이면 근접 공격이 주변을 함께 치고, summon이 있으면 부하를 부릅니다.
 */
data class EnemySpec(
    val id: Int,
    val stats: CombatStats,
    val scale: Float,
    val baseDamage: Int,
    val goldReward: Int,
    val cleaveRadius: Float = 0f,
    val summon: EnemySpec? = null,
    val summonIntervalSeconds: Float = 0f,
    val summonCount: Int = 0,
)

/** 한 라운드에서 같은 적을 일정 간격으로 내보내는 묶음입니다. 묶음들은 동시에 진행됩니다. */
data class SpawnGroup(
    val enemy: EnemySpec,
    val count: Int,
    val intervalSeconds: Float,
    val startDelaySeconds: Float = 0f,
)

data class RoundSpec(val groups: List<SpawnGroup>, val boss: Boolean = false)

/** 스테이지 = 배경 하나 + 5라운드(마지막이 보스). index는 배경·문구 순서와 같습니다. */
data class StageSpec(val index: Int, val rounds: List<RoundSpec>, val boss: EnemySpec)

/** 룰렛 칸에 나오는 심볼입니다. */
data class SymbolSpec(val unit: UnitSpec, val weight: Int)

object Units {
    /** 행동대장 → 해결사(공속) → 보스의 오른팔(처치 회복) */
    val ENFORCER = UnitSpec(0, Color(0.86f, 0.27f, 0.24f),
        CombatStats(hp = 110f, damage = 11f, cooldownSeconds = 0.7f, range = 0.14f, moveSpeed = 0.26f, armor = 1f),
        listOf(Trait.FAST_ATTACK, Trait.KILL_HEAL))
    /** 히트맨 → 청부업자(2연발) → 그림자 사신(처형) */
    val HITMAN = UnitSpec(1, Color(0.63f, 0.43f, 0.94f),
        CombatStats(hp = 65f, damage = 6f, cooldownSeconds = 0.45f, range = 0.6f, moveSpeed = 0.24f, projectileSpeed = 3.0f),
        listOf(Trait.DOUBLE_SHOT, Trait.EXECUTE))
    /** 저격수 → 밤의 눈(치명타) → 유령 저격수(관통) */
    val SNIPER = UnitSpec(2, Color(0.43f, 0.82f, 0.47f),
        CombatStats(hp = 50f, damage = 26f, cooldownSeconds = 1.9f, range = 1.5f, moveSpeed = 0.2f, projectileSpeed = 5.0f),
        listOf(Trait.CRIT, Trait.PIERCE))
    /** 보디가드 → 철벽 경호원(방어력) → 불사신(부활) */
    val BODYGUARD = UnitSpec(3, Color(0.43f, 0.63f, 0.94f),
        CombatStats(hp = 220f, damage = 5f, cooldownSeconds = 1.0f, range = 0.14f, moveSpeed = 0.22f, armor = 3f),
        listOf(Trait.ARMOR_UP, Trait.REVIVE))
    /** 암시장 연금술사 → 밀주 의사(범위 치료) → 금단의 연금술(폭발 범위 2배) */
    val ALCHEMIST = UnitSpec(4, Color(1.00f, 0.67f, 0.24f),
        CombatStats(hp = 60f, damage = 7f, cooldownSeconds = 1.3f, range = 0.7f, moveSpeed = 0.22f,
            projectileSpeed = 1.5f, splashRadius = 0.2f, healAmount = 14f),
        listOf(Trait.GROUP_HEAL, Trait.BIG_SPLASH))
    val ALL = listOf(ENFORCER, HITMAN, SNIPER, BODYGUARD, ALCHEMIST)

    const val MAX_LEVEL = 3
    /** 레벨 1, 2, 3의 체력·공격력 배율입니다. 같은 유닛 3기를 합치면 레벨이 1 오릅니다. */
    val LEVEL_STAT_MULTIPLIER = floatArrayOf(1f, 1.8f, 3.2f)
    /** 레벨 1, 2, 3 유닛을 팔 때 받는 돈입니다. */
    val SELL_GOLD = intArrayOf(1, 3, 8)
}

object Enemies {
    /** 뒷골목 깡패: 야구 방망이. */
    val THUG = EnemySpec(0, CombatStats(hp = 45f, damage = 6f, cooldownSeconds = 0.9f, range = 0.14f, moveSpeed = 0.17f),
        scale = 1f, baseDamage = 1, goldReward = 0)
    /** 갱 총잡이: 권총. */
    val GUNMAN = EnemySpec(1, CombatStats(hp = 32f, damage = 5f, cooldownSeconds = 0.8f, range = 0.6f, moveSpeed = 0.15f,
        projectileSpeed = 2.6f), scale = 1f, baseDamage = 1, goldReward = 0)
    /** 부패 경관: 곤봉, 방어력이 있습니다. */
    val COP = EnemySpec(2, CombatStats(hp = 75f, damage = 7f, cooldownSeconds = 1.0f, range = 0.14f, moveSpeed = 0.15f,
        armor = 3f), scale = 1f, baseDamage = 2, goldReward = 1)
    /** 클럽 문지기 골렘: 느리고 단단한 돌 거인. */
    val GOLEM = EnemySpec(3, CombatStats(hp = 190f, damage = 15f, cooldownSeconds = 1.6f, range = 0.16f, moveSpeed = 0.1f,
        armor = 2f), scale = 1.35f, baseDamage = 3, goldReward = 1)

    /** 스테이지 1 보스 - 밀수왕 그레이브스: 닻으로 주변을 한꺼번에 칩니다. */
    val BOSS_DOCKS = EnemySpec(5, CombatStats(hp = 520f, damage = 18f, cooldownSeconds = 1.4f, range = 0.18f, moveSpeed = 0.09f,
        armor = 2f), scale = 1.7f, baseDamage = 8, goldReward = 5, cleaveRadius = 0.3f)
    /** 스테이지 2 보스 - 클럽 사장 비니 말로: 기관단총 난사. */
    val BOSS_CLUB = EnemySpec(4, CombatStats(hp = 600f, damage = 4f, cooldownSeconds = 0.18f, range = 0.7f, moveSpeed = 0.08f,
        armor = 3f, projectileSpeed = 3.2f), scale = 1.7f, baseDamage = 8, goldReward = 5)
    /** 스테이지 3 보스 - 청장 하든 크로우: 리볼버 + 7초마다 경관 2명 호출. */
    val BOSS_CHIEF = EnemySpec(6, CombatStats(hp = 700f, damage = 14f, cooldownSeconds = 0.9f, range = 0.75f, moveSpeed = 0.07f,
        armor = 4f, projectileSpeed = 3.5f), scale = 1.7f, baseDamage = 10, goldReward = 5,
        summon = COP, summonIntervalSeconds = 7f, summonCount = 2)
}

object Roulette3x3 {
    /** weight가 클수록 자주 나옵니다. 저격수·연금술사는 강해서 조금 덜 나옵니다. */
    val SYMBOLS = listOf(
        SymbolSpec(Units.ENFORCER, weight = 23),
        SymbolSpec(Units.HITMAN, weight = 23),
        SymbolSpec(Units.SNIPER, weight = 16),
        SymbolSpec(Units.BODYGUARD, weight = 20),
        SymbolSpec(Units.ALCHEMIST, weight = 18),
    )
    const val SPIN_SECONDS = 0.7f
    const val COLUMN_STOP_DELAY = 0.25f
    /** 한 줄 다시 돌리기 횟수(라운드마다 다시 채워짐). */
    const val NUDGES_PER_ROUND = 1
}

object Economy {
    const val START_GOLD = 9
    const val SPIN_COST = 3
    const val ROUND_BASE_INCOME = 5
    /** 라운드가 끝날 때 가진 돈 10당 1씩 이자(최대 3). 아껴 쓰는 선택지가 생깁니다. */
    const val INTEREST_STEP = 10
    const val MAX_INTEREST = 3
    /** 보스를 잡고 스테이지를 넘기면 받는 보너스입니다. */
    const val STAGE_CLEAR_BONUS = 8
    /** 유닛 심볼이 한 줄로 맞았을 때 받는 유닛의 레벨입니다. */
    const val LINE_UNIT_LEVEL = 2
    const val BASE_HP = 20
    const val PREPARE_SECONDS = 45f
    /** 적이 나오는 시각(시작 지연·간격)에 곱합니다. 1보다 크면 천천히 나와 전투가 길어집니다. */
    const val SPAWN_TIME_SCALE = 3.2f
    const val MAX_SHOTS = 120

    /** 적 체력·공격력 배율. 1라운드 1배에서 라운드마다 ENEMY_GROWTH씩 오릅니다. */
    const val ENEMY_GROWTH = 0.83f
    fun enemyScale(roundIndex: Int): Float = 1f + ENEMY_GROWTH * roundIndex
}

object Synergy {
    /** 같은 유닛이 보드에 이만큼 이상 있으면 그 유닛의 공격력이 오릅니다. */
    const val SAME_TYPE_COUNT = 3
    const val SAME_TYPE_DAMAGE_BONUS = 0.3f
    /** 5종을 모두 보드에 두면 모든 유닛의 공격 간격에 곱합니다. */
    const val ALL_TYPES_COOLDOWN_MULTIPLIER = 0.8f
}

object Stages {
    private fun round(vararg groups: SpawnGroup, boss: Boolean = false) = RoundSpec(groups.toList(), boss)
    private fun group(enemy: EnemySpec, count: Int, interval: Float, delay: Float = 0f) =
        SpawnGroup(enemy, count, interval, delay)

    const val ROUNDS_PER_STAGE = 5

    /** 1. 부두 창고가: 깡패로 기본을 익히고, 3라운드부터 총잡이(원거리)가 나옵니다. */
    private val DOCKS = StageSpec(0, listOf(
        round(group(Enemies.THUG, 4, 1.5f)),
        round(group(Enemies.THUG, 6, 1.2f)),
        round(group(Enemies.THUG, 4, 1.3f), group(Enemies.GUNMAN, 3, 1.8f, delay = 3f)),
        round(group(Enemies.THUG, 6, 1.0f), group(Enemies.GUNMAN, 4, 1.4f, delay = 2f)),
        round(group(Enemies.THUG, 4, 1.2f), group(Enemies.BOSS_DOCKS, 1, 1f, delay = 4f), boss = true),
    ), Enemies.BOSS_DOCKS)

    /** 2. 재즈 거리: 7라운드에 골렘(탱커)이 등장. 앞줄을 버티는 배치가 필요해집니다. */
    private val JAZZ = StageSpec(1, listOf(
        round(group(Enemies.GUNMAN, 6, 1.0f), group(Enemies.THUG, 6, 1.0f, delay = 1f)),
        round(group(Enemies.GOLEM, 2, 4f), group(Enemies.THUG, 6, 0.9f)),
        round(group(Enemies.GUNMAN, 8, 0.8f), group(Enemies.GOLEM, 2, 4f, delay = 3f)),
        round(group(Enemies.GOLEM, 3, 3f), group(Enemies.GUNMAN, 6, 0.9f), group(Enemies.THUG, 8, 0.7f, delay = 2f)),
        round(group(Enemies.GOLEM, 2, 4f), group(Enemies.GUNMAN, 4, 1f), group(Enemies.BOSS_CLUB, 1, 1f, delay = 6f), boss = true),
    ), Enemies.BOSS_CLUB)

    /** 3. 시청 마천루: 방어력 있는 경관이 주력. 관통·처형 같은 승급 특성이 빛나는 구간입니다. */
    private val UPTOWN = StageSpec(2, listOf(
        round(group(Enemies.COP, 6, 1.0f), group(Enemies.GUNMAN, 6, 0.9f, delay = 2f)),
        round(group(Enemies.COP, 10, 0.8f), group(Enemies.GOLEM, 2, 4f, delay = 3f)),
        round(group(Enemies.COP, 8, 0.8f), group(Enemies.GUNMAN, 10, 0.6f, delay = 2f), group(Enemies.GOLEM, 2, 4f, delay = 5f)),
        round(group(Enemies.GOLEM, 5, 2.2f), group(Enemies.COP, 10, 0.7f), group(Enemies.GUNMAN, 8, 0.7f, delay = 3f)),
        round(group(Enemies.COP, 6, 1f), group(Enemies.GUNMAN, 6, 1f, delay = 2f), group(Enemies.BOSS_CHIEF, 1, 1f, delay = 6f), boss = true),
    ), Enemies.BOSS_CHIEF)

    val ALL = listOf(DOCKS, JAZZ, UPTOWN)
}

object Rounds {
    /** 15라운드를 한 줄로 펼친 목록입니다. */
    val ALL: List<RoundSpec> = Stages.ALL.flatMap { it.rounds }

    fun stageOf(roundIndex: Int): StageSpec = Stages.ALL[roundIndex / Stages.ROUNDS_PER_STAGE]
}
