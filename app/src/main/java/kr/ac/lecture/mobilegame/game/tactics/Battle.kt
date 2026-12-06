package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.collision.CollisionSystem
import kr.ac.lecture.mobilegame.foundation.core.ObjectPool
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import kotlin.math.abs
import kotlin.random.Random

/**
 * 한 라운드의 가로뷰 전투입니다. 우리 유닛은 왼쪽, 적은 오른쪽에서 나옵니다.
 * update 순서: 적 생성 → 보스 능력 → 각 캐릭터 판단(이동/공격) → 중독 → 투사체 이동 → 충돌 → 은신처 도착 → 제거.
 * 슈팅 샘플 ShooterScene.update()의 "생성 → 이동 → 충돌 → 제거" 순서를 그대로 따릅니다.
 */
class Battle(private val sprites: TacticsSprites?, private val sfx: Sfx) {
    private val allies = mutableListOf<Fighter>()
    private val enemies = mutableListOf<Fighter>()
    private val shots = mutableListOf<Shot>()
    private val shotPool = ObjectPool { Shot() }
    private val effects = mutableListOf<Effect>()

    private var roundIndex = 0
    private var round: RoundSpec = Rounds.ALL.first()
    private var elapsed = 0f
    private var spawnedPerGroup = IntArray(0)
    private var cameraX = 0f
    private var bossAppeared = false

    var kills = 0
        private set
    /** 전투 중에 번 돈입니다. PlayScene이 매 프레임 가져가고 0으로 돌립니다. */
    private var pendingGold = 0

    /** 보드에 놓인 유닛으로 우리 편 캐릭터를 만듭니다. 레벨·시너지·특성은 이때 수치에 반영합니다. */
    fun start(roundIndex: Int, army: Army) {
        this.roundIndex = roundIndex
        round = Rounds.ALL[roundIndex]
        elapsed = 0f
        spawnedPerGroup = IntArray(round.groups.size)
        kills = 0
        pendingGold = 0
        bossAppeared = false
        allies.clear()
        enemies.clear()
        for (index in army.board.indices) {
            val unit = army.board[index] ?: continue
            allies += Fighter(
                isEnemy = false, stats = allyStats(unit, army), frames = sprites?.units?.get(unit.spec.id),
                scale = levelScale(unit.level),
                x = Layout.formationX(index % Layout.BOARD_COLUMNS),
                feetY = Layout.feetY(index / Layout.BOARD_COLUMNS),
                level = unit.level,
                traits = unit.spec.traitsAt(unit.level),
            )
        }
    }

    /** 기본 수치에 레벨 배율, 시너지, 승급 특성을 반영한 우리 유닛의 전투 수치입니다. */
    private fun allyStats(unit: BoardUnit, army: Army): CombatStats {
        val traits = unit.spec.traitsAt(unit.level)
        val multiplier = Units.LEVEL_STAT_MULTIPLIER[unit.level - 1]
        val base = unit.spec.stats

        var cooldown = base.cooldownSeconds * army.cooldownMultiplier()
        if (Trait.FAST_ATTACK in traits) cooldown *= Traits.FAST_ATTACK_COOLDOWN
        var armor = base.armor
        if (Trait.ARMOR_UP in traits) armor += Traits.ARMOR_BONUS
        var splash = base.splashRadius
        if (Trait.BIG_SPLASH in traits) splash *= Traits.SPLASH_MULTIPLIER

        return base.copy(
            hp = base.hp * multiplier,
            damage = base.damage * multiplier * (1f + army.damageBonus(unit.spec)),
            cooldownSeconds = cooldown,
            armor = armor,
            splashRadius = splash,
            healAmount = base.healAmount * multiplier,
        )
    }

    /** 이번 라운드의 적이 전부 나왔고 전부 쓰러졌거나 은신처에 도착했으면 true. */
    val isFinished: Boolean
        get() = enemies.isEmpty() && allSpawned()

    private fun allSpawned(): Boolean {
        for (i in round.groups.indices) {
            if (spawnedPerGroup[i] < round.groups[i].count) return false
        }
        return true
    }

    fun takeGold(): Int {
        val gold = pendingGold
        pendingGold = 0
        return gold
    }

    /** 보스가 막 나타났으면 한 번만 true. PlayScene이 경고 문구와 효과음에 씁니다. */
    fun takeBossAppeared(): Boolean {
        val appeared = bossAppeared
        bossAppeared = false
        return appeared
    }

    /** 카메라가 따라갈 x입니다. 우리 맨 앞 유닛과 가장 가까운 적의 가운데를 봅니다. */
    fun focusX(): Float {
        var hasAlly = false
        var front = 0f
        for (ally in allies) {
            if (!ally.isAlive) continue
            if (!hasAlly || ally.position.x > front) front = ally.position.x
            hasAlly = true
        }
        var hasEnemy = false
        var nearestEnemy = 0f
        for (enemy in enemies) {
            if (!enemy.isAlive) continue
            if (!hasEnemy || enemy.position.x < nearestEnemy) nearestEnemy = enemy.position.x
            hasEnemy = true
        }
        if (hasAlly && hasEnemy) return (front + nearestEnemy) / 2f
        if (hasAlly) return front + 0.3f
        if (hasEnemy) return nearestEnemy - 0.5f
        return 0f
    }

    /** 이번 프레임에 은신처가 받은 피해를 돌려줍니다. */
    fun update(deltaTime: Float, cameraX: Float): Int {
        this.cameraX = cameraX
        elapsed += deltaTime
        spawnEnemies()
        useBossAbilities(deltaTime)
        for (fighter in allies) act(fighter, enemies, allies, deltaTime)
        for (fighter in enemies) act(fighter, allies, enemies, deltaTime)
        for (fighter in allies) fighter.update(deltaTime)
        for (fighter in enemies) fighter.update(deltaTime)
        for (shot in shots) shot.update(deltaTime)
        resolveShotHits()
        val baseDamage = resolveBaseReached()
        removeFinished()
        return baseDamage
    }

    /** 전투가 아닐 때도 효과는 끝까지 재생합니다. */
    fun updateEffects(deltaTime: Float) {
        for (effect in effects) effect.update(deltaTime)
        effects.removeAll { !it.active }
    }

    private fun spawnEnemies() {
        for (i in round.groups.indices) {
            val group = round.groups[i]
            // 묶음마다 "시작 지연 + 순번 × 간격"이 지나면 한 명씩 나옵니다.
            while (spawnedPerGroup[i] < group.count &&
                elapsed >= (group.startDelaySeconds + spawnedPerGroup[i] * group.intervalSeconds) * Economy.SPAWN_TIME_SCALE) {
                val x = maxOf(2.0f, cameraX + 1f + Layout.SPAWN_OFFSCREEN) + Random.nextFloat() * 0.2f
                spawnEnemy(group.enemy, x)
                if (group.enemy == Rounds.stageOf(roundIndex).boss) bossAppeared = true
                spawnedPerGroup[i] += 1
            }
        }
    }

    private fun spawnEnemy(spec: EnemySpec, x: Float) {
        // 라운드가 오를수록 적의 체력과 공격력이 같이 오릅니다.
        val scale = Economy.enemyScale(roundIndex)
        enemies += Fighter(
            isEnemy = true, stats = spec.stats.copy(hp = spec.stats.hp * scale, damage = spec.stats.damage * scale),
            frames = sprites?.enemies?.get(spec.id), scale = spec.scale,
            x = x, feetY = Layout.feetY(Random.nextInt(Layout.BOARD_ROWS)),
            enemySpec = spec,
        )
    }

    /** 부하를 부르는 보스: 시간이 되면 자기 뒤쪽에 부하를 내보냅니다. */
    private fun useBossAbilities(deltaTime: Float) {
        // 반복 중에 부하가 목록 끝에 더해지므로, 시작할 때의 마릿수까지만 돕니다.
        val count = enemies.size
        for (i in 0 until count) {
            val boss = enemies[i]
            val spec = boss.enemySpec ?: continue
            val minion = spec.summon ?: continue
            if (!boss.isAlive) continue
            boss.summonLeft -= deltaTime
            if (boss.summonLeft > 0f) continue
            boss.summonLeft = spec.summonIntervalSeconds
            for (i in 0 until spec.summonCount) spawnEnemy(minion, boss.position.x + 0.15f + i * 0.1f)
            addEffect(sprites?.smoke, boss.position.x + 0.15f, boss.feetY + 0.05f, 0.25f)
            sfx.boss()
        }
    }

    /**
     * 캐릭터 한 명의 판단입니다. 가로뷰라 거리는 x 차이만 봅니다.
     * 1) 치료 능력이 있고 다친 동료가 사거리 안에 있으면 치료
     * 2) 가장 가까운 상대가 사거리 밖이면 다가가고, 안이면 공격
     * 3) 상대가 없으면 적은 은신처(왼쪽)로 걸어가고, 우리 유닛은 제자리에 섭니다.
     */
    private fun act(self: Fighter, opponents: List<Fighter>, friends: List<Fighter>, deltaTime: Float) {
        if (!self.isAlive) return
        val stats = self.stats
        if (stats.healAmount > 0f && self.cooldownLeft <= 0f && tryHeal(self, friends)) return
        val target = nearestAlive(opponents, self.position.x)
        if (target == null) {
            if (self.isEnemy) self.walk(-1f, deltaTime) else self.stand()
            return
        }
        val dx = target.position.x - self.position.x
        if (abs(dx) > stats.range) {
            self.walk(if (dx > 0f) 1f else -1f, deltaTime)
            return
        }
        self.stand()
        if (self.cooldownLeft > 0f) return
        self.cooldownLeft = stats.cooldownSeconds
        self.playAttack()
        if (stats.projectileSpeed > 0f) fire(self, target) else melee(self, target, opponents)
    }

    /** x에서 가장 가까운 살아 있는 캐릭터. 없으면 null. */
    private fun nearestAlive(list: List<Fighter>, x: Float): Fighter? {
        var best: Fighter? = null
        var bestDistance = 0f
        for (fighter in list) {
            if (!fighter.isAlive) continue
            val distance = abs(fighter.position.x - x)
            if (best == null || distance < bestDistance) {
                best = fighter
                bestDistance = distance
            }
        }
        return best
    }

    private fun tryHeal(self: Fighter, friends: List<Fighter>): Boolean {
        val stats = self.stats
        // 사거리 안에서 체력 비율이 가장 낮은(가장 다친) 동료를 고칩니다.
        var patient: Fighter? = null
        for (friend in friends) {
            if (!friend.isAlive || friend.hp >= friend.maxHp) continue
            if (abs(friend.position.x - self.position.x) > stats.range) continue
            if (patient == null || friend.hp / friend.maxHp < patient.hp / patient.maxHp) patient = friend
        }
        if (patient == null) return false
        healWithEffect(patient, stats.healAmount)
        // 밀주 의사: 환자 주변 동료도 절반만큼 치료
        if (Trait.GROUP_HEAL in self.traits) {
            for (other in friends) {
                if (other === patient || !other.isAlive) continue
                if (abs(other.position.x - patient.position.x) <= Traits.GROUP_HEAL_RADIUS) {
                    healWithEffect(other, stats.healAmount * Traits.GROUP_HEAL_RATIO)
                }
            }
        }
        self.playAttack()
        self.cooldownLeft = stats.cooldownSeconds
        sfx.heal()
        return true
    }

    private fun healWithEffect(fighter: Fighter, amount: Float) {
        fighter.heal(amount)
        addEffect(sprites?.heal, fighter.position.x, fighter.position.y + 0.03f, 0.12f)
    }

    private fun fire(self: Fighter, target: Fighter) {
        // 청부업자: 한 번에 두 발. 두 번째 총알은 살짝 아래에서 나갑니다.
        val count = if (Trait.DOUBLE_SHOT in self.traits) 2 else 1
        for (i in 0 until count) {
            if (shots.size >= Economy.MAX_SHOTS) return
            val crit = Trait.CRIT in self.traits && Random.nextFloat() < Traits.CRIT_CHANCE
            val damage = self.stats.damage * (if (crit) Traits.CRIT_MULTIPLIER else 1f)
            val shot = shotPool.obtain()
            val muzzleX = self.position.x + (if (self.isEnemy) -1f else 1f) * self.size.x * 0.4f
            shot.launch(muzzleX, self.position.y + self.size.y * 0.05f - i * 0.02f, self, target, damage, crit,
                if (self.isEnemy) Palette.ENEMY_TRACER else Palette.GOLD)
            shots += shot
        }
        if (self.stats.splashRadius <= 0f) sfx.shot()
    }

    private fun melee(self: Fighter, target: Fighter, opponents: List<Fighter>) {
        sfx.hit()
        addEffect(sprites?.hitSpark, target.position.x, target.position.y + 0.02f, 0.1f)
        dealDamage(self, target, self.stats.damage)
        // 밀수왕의 닻: 주변 상대도 같이 맞습니다.
        val cleave = self.enemySpec?.cleaveRadius ?: 0f
        if (cleave > 0f) {
            addEffect(sprites?.smoke, target.position.x, target.feetY + 0.03f, 0.3f)
            for (other in opponents) {
                if (other === target || !other.isAlive) continue
                if (abs(other.position.x - target.position.x) <= cleave) dealDamage(self, other, self.stats.damage * 0.7f)
            }
        }
    }

    /** 피해를 주고, 쓰러뜨렸으면 처리합니다. 처형·처치 회복 특성을 여기서 봅니다. */
    private fun dealDamage(attacker: Fighter?, target: Fighter, amount: Float) {
        var damage = amount
        if (attacker != null && Trait.EXECUTE in attacker.traits && target.hp / target.maxHp <= Traits.EXECUTE_HP_RATIO) {
            damage *= Traits.EXECUTE_MULTIPLIER
        }
        if (target.takeDamage(damage)) {
            onDown(target)
            if (attacker != null && attacker.isAlive && Trait.KILL_HEAL in attacker.traits) {
                healWithEffect(attacker, attacker.maxHp * Traits.KILL_HEAL_RATIO)
            }
        }
    }

    private fun resolveShotHits() {
        for (shot in shots) {
            if (!shot.active) continue
            val target = shot.target ?: continue
            if (!CollisionSystem.intersects(shot, target)) continue
            shot.active = false
            val shooter = shot.shooter
            if (shot.isFlask) {
                sfx.hit()
                addEffect(sprites?.potionSplash, target.position.x, target.position.y, 0.2f)
                val side = if (target.isEnemy) enemies else allies
                for (other in side) {
                    if (other === target || !other.isAlive) continue
                    if (abs(other.position.x - target.position.x) <= shot.splashRadius) {
                        dealDamage(shooter, other, shot.damage * 0.6f)
                    }
                }
            } else {
                val size = if (shot.isCrit) 0.16f else 0.08f
                addEffect(sprites?.hitSpark, target.position.x, target.position.y + 0.02f, size)
            }
            dealDamage(shooter, target, shot.damage)
            // 유령 저격수: 맞은 적 뒤쪽의 적 하나를 더 뚫습니다.
            if (shooter != null && Trait.PIERCE in shooter.traits) pierce(shooter, target, shot.damage)
        }
    }

    private fun pierce(shooter: Fighter, first: Fighter, damage: Float) {
        // 맞은 적보다 더 멀리(쏜 쪽의 반대편) 있으면서 가장 가까운 적을 찾습니다.
        val direction = if (first.position.x >= shooter.position.x) 1f else -1f
        var behind: Fighter? = null
        var bestDistance = Traits.PIERCE_REACH
        for (enemy in enemies) {
            if (enemy === first || !enemy.isAlive) continue
            val distance = (enemy.position.x - first.position.x) * direction
            if (distance in 0f..bestDistance) {
                behind = enemy
                bestDistance = distance
            }
        }
        if (behind == null) return
        addEffect(sprites?.hitSpark, behind.position.x, behind.position.y + 0.02f, 0.1f)
        dealDamage(shooter, behind, damage * Traits.PIERCE_DAMAGE_RATIO)
    }

    /** 효과를 하나 띄웁니다. 그림 없이 돌리는 테스트에서는 frames가 null이라 아무것도 하지 않습니다. */
    private fun addEffect(frames: List<SpriteRegion>?, x: Float, y: Float, width: Float) {
        if (frames != null) effects += Effect(x, y, frames, width)
    }

    /** 누군가 쓰러졌을 때. 적이면 처치 수와 돈을 올립니다. */
    private fun onDown(fighter: Fighter) {
        addEffect(sprites?.smoke, fighter.position.x, fighter.feetY + 0.03f, 0.14f)
        if (!fighter.isEnemy) return
        kills += 1
        pendingGold += fighter.goldReward
        sfx.coin()
    }

    private fun resolveBaseReached(): Int {
        var damage = 0
        for (enemy in enemies) {
            if (enemy.active && enemy.isAlive && enemy.position.x <= Layout.BASE_X) {
                enemy.active = false
                damage += enemy.baseDamage
            }
        }
        return damage
    }

    private fun removeFinished() {
        enemies.removeAll { !it.active || it.isGone }
        // 우리 유닛은 쓰러져도 목록에 남겨 둡니다(쓰러진 모습). 다음 라운드에 다시 만듭니다.
        val iterator = shots.iterator()
        while (iterator.hasNext()) {
            val shot = iterator.next()
            if (!shot.active) {
                iterator.remove()
                shot.clear()
                shotPool.recycle(shot)
            }
        }
    }

    /** 라운드가 끝나면 남은 투사체를 풀로 돌려보내고 캐릭터를 지웁니다. */
    fun clear() {
        for (shot in shots) {
            shot.clear()
            shotPool.recycle(shot)
        }
        shots.clear()
        allies.clear()
        enemies.clear()
    }

    /** 먼 줄(위)부터 그려야 가까운 줄 캐릭터가 앞에 보입니다. 줄 번호 0이 가장 먼 줄입니다. */
    fun draw(renderer: Renderer2D, cameraX: Float) {
        for (row in 0 until Layout.BOARD_ROWS) {
            val feetY = Layout.feetY(row)
            for (fighter in allies) if (fighter.feetY == feetY) fighter.drawAt(renderer, cameraX)
            for (fighter in enemies) if (fighter.feetY == feetY) fighter.drawAt(renderer, cameraX)
        }
        for (shot in shots) shot.drawAt(renderer, cameraX)
        for (effect in effects) effect.drawAt(renderer, cameraX)
    }

    companion object {
        /** 레벨이 높을수록 조금 크게 그립니다. */
        fun levelScale(level: Int): Float = 1f + (level - 1) * 0.12f
    }
}
