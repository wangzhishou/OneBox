package com.wanbaohe.snake.component

import kotlin.math.*
import kotlin.random.Random

internal enum class Prize { Food, Shield, Magnet, Double }

internal class Drop(var x: Float, var y: Float, var prize: Prize, var value: Int = 1)

internal class BurstParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.4f,
    var radius: Float = 4f,
    var colorIndex: Int = 0,
)

internal class ScorePopup(
    var x: Float = 0f,
    var y: Float = 0f,
    var text: String = "",
    var life: Float = 0f,
    var maxLife: Float = 0.85f,
    var accentIndex: Int = 0,
)

internal class Swimmer(var x: Float, var y: Float, var angle: Float, var length: Int, val prize: Prize) {
    var target = angle
    var shield = 0f
    var magnet = 0f
    var bonus = 0f
    var alive = true
    var respawnCooldown = 0f

    // 碰撞粗筛 AABB 包围盒，过滤 90%+ 无关蛇对
    var minX = x
    var maxX = x
    var minY = y
    var maxY = y

    val radius get() = 8f + min(12f, sqrt(length.toFloat()) * .55f)

    // 每走 6 个世界单位记录一个轨迹点，扩容时按头尾顺序复制。
    private var xs = FloatArray(max(64, length))
    private var ys = FloatArray(xs.size)
    private var first = 0
    private var count = length
    private var distance = 0f
    // 仅绘制时沿轨迹插值，碰撞仍使用原始采样点。
    val trailProgress get() = distance / 6f
    val segments get() = min(count, length)
    fun px(i: Int) = xs[(first + i) % xs.size]
    fun py(i: Int) = ys[(first + i) % ys.size]

    init {
        for (i in 0 until length) {
            xs[i] = x - cos(angle) * i * 6
            ys[i] = y - sin(angle) * i * 6
        }
        recomputeBounds()
    }

    fun bodyRadius(i: Int) = radius * (.57f + .38f * min(1f, (segments - i) / 9f))
    fun cx(i: Int) = if (i < 0) x else px(i)
    fun cy(i: Int) = if (i < 0) y else py(i)
    fun cr(i: Int) = if (i < 0) radius else bodyRadius(i)

    fun recomputeBounds() {
        val r = radius
        var x0 = x - r
        var x1 = x + r
        var y0 = y - r
        var y1 = y + r
        val segs = segments
        val cap = xs.size
        var idx = first
        for (i in 0 until segs) {
            val sx = xs[idx]
            val sy = ys[idx]
            if (sx - r < x0) x0 = sx - r
            if (sx + r > x1) x1 = sx + r
            if (sy - r < y0) y0 = sy - r
            if (sy + r > y1) y1 = sy + r
            idx++
            if (idx == cap) idx = 0
        }
        minX = x0
        maxX = x1
        minY = y0
        maxY = y1
    }

    fun repel(dx: Float, dy: Float, isHero: Boolean) {
        x += dx
        y += dy
        // 只柔和带偏头部与颈部前几节，避免整条蛇刚体瞬移；不劫持玩家操控方向
        val blendCount = min(segments, 6)
        val cap = xs.size
        for (i in 0 until blendCount) {
            val factor = 1f - i / (blendCount + 1f)
            val index = (first + i) % cap
            xs[index] += dx * factor
            ys[index] += dy * factor
        }
        if (!isHero) {
            val pushAngle = atan2(dy, dx)
            val delta = pushAngle - angle
            angle += atan2(sin(delta), cos(delta)) * 0.45f
            target = pushAngle
        }
        recomputeBounds()
    }

    fun move(dt: Float, speed: Float, player: Boolean) {
        val r = radius
        val delta = (target - angle).let { atan2(sin(it), cos(it)) }
        // 转向：指数逼近目标角 + 角速度上限。起转跟手、收尾无顿挫，
        // 玩家转弯半径约 1.2 倍体宽，避免匀速硬拐导致蛇身原地折叠；AI 更柔，游出 S 形弧线而非 Z 字折线。
        val maxTurn = dt * if (player) PLAYER_MAX_TURN else max(5.2f, 92f / r)
        val ease = if (player) PLAYER_TURN_EASE else BOT_TURN_EASE
        angle += (delta * (1f - exp(-ease * dt))).coerceIn(-maxTurn, maxTurn)
        val step = dt * speed
        val dirX = cos(angle)
        val dirY = sin(angle)
        x += dirX * step
        y += dirY * step
        distance += step
        var pushed = false
        while (distance >= 6f) {
            distance -= 6f
            if (count == xs.size && length > count) {
                val nx = FloatArray(count * 2) { if (it < count) px(it) else 0f }
                ys = FloatArray(nx.size) { if (it < count) py(it) else 0f }
                xs = nx
                first = 0
            }
            first = (first + xs.lastIndex) % xs.size
            xs[first] = x - dirX * distance
            ys[first] = y - dirY * distance
            count = min(count + 1, length)
            pushed = true
        }
        if (pushed) {
            recomputeBounds()
        } else {
            if (x - r < minX) minX = x - r
            if (x + r > maxX) maxX = x + r
            if (y - r < minY) minY = y - r
            if (y + r > maxY) maxY = y + r
        }
        shield = max(0f, shield - dt)
        magnet = max(0f, magnet - dt)
        bonus = max(0f, bonus - dt)
    }

    private companion object {
        const val PLAYER_MAX_TURN = 11f
        const val PLAYER_TURN_EASE = 16f
        const val BOT_TURN_EASE = 6f
    }
}

// 零分配空间哈希网格，加速掉落物吞噬与 AI 寻食
private class DropGrid {
    val buckets = IntArray(GRID_BUCKETS)
    val next = IntArray(MAX_DROPS)
    var originX = 0f
    var originY = 0f

    fun rebuild(drops: Array<Drop>, centerX: Float, centerY: Float) {
        originX = centerX - GRID_HALF_SPAN
        originY = centerY - GRID_HALF_SPAN
        buckets.fill(-1)
        for (i in drops.indices) {
            val d = drops[i]
            val cx = ((d.x - originX) * INV_CELL).toInt().coerceIn(0, GRID_DIM - 1)
            val cy = ((d.y - originY) * INV_CELL).toInt().coerceIn(0, GRID_DIM - 1)
            val b = cy * GRID_DIM + cx
            next[i] = buckets[b]
            buckets[b] = i
        }
    }

    inline fun forEachNearby(x: Float, y: Float, radius: Float, action: (Int) -> Unit) {
        val x0 = ((x - radius - originX) * INV_CELL).toInt().coerceIn(0, GRID_DIM - 1)
        val x1 = ((x + radius - originX) * INV_CELL).toInt().coerceIn(0, GRID_DIM - 1)
        val y0 = ((y - radius - originY) * INV_CELL).toInt().coerceIn(0, GRID_DIM - 1)
        val y1 = ((y + radius - originY) * INV_CELL).toInt().coerceIn(0, GRID_DIM - 1)
        for (cy in y0..y1) {
            val row = cy * GRID_DIM
            for (cx in x0..x1) {
                var idx = buckets[row + cx]
                while (idx != -1) {
                    val nxt = next[idx]
                    action(idx)
                    idx = nxt
                }
            }
        }
    }

    companion object {
        const val CELL_SIZE = 128f
        const val INV_CELL = 1f / CELL_SIZE
        const val GRID_DIM = 16
        const val GRID_BUCKETS = GRID_DIM * GRID_DIM
        const val GRID_HALF_SPAN = GRID_DIM * CELL_SIZE * 0.5f
        const val MAX_DROPS = 256
    }
}

internal class Arena(val goal: Int, val points: Int) {
    val hero = Swimmer(0f, 0f, -.8f, 14, Prize.Food).apply { shield = 5f }
    val snakes = mutableListOf(hero)
    val drops = Array(230) { Drop(0f, 0f, Prize.Food).also { scatter(it, true) } }
    val particles = Array(32) { BurstParticle() }
    val popups = Array(8) { ScorePopup() }

    var elapsed = 0f
    var score = 0
    var foods = 0
    var kills = 0
    var reached = false
    var boost = 0f
    var boosting = false
    var rescueFlash = 0f
    var hapticKillSeq = 0
    var hapticRescueSeq = 0
    var comboCount = 1
    var comboTimer = 0f
    var lastEatEventSeq = 0
        private set
    var lastPrizeEventSeq = 0
        private set
    var lastKillEventSeq = 0
        private set
    var keySteerX = 0f
    var keySteerY = 0f
    var killer: Swimmer? = null
        private set
    var deathX = 0f
        private set
    var deathY = 0f
        private set

    // 镜头视野（世界单位）平滑跟随蛇长，避免吃到大残骸时画面瞬间缩放跳变。
    var viewSpan = targetViewSpan()
        private set

    private fun targetViewSpan() = 420f + min(260f, sqrt(hero.length.toFloat()) * 9)

    val isBoosting: Boolean
        get() = (boosting || boost > 0f) && hero.length > 5

    private var boostDrain = 0f
    private var botCursor = 1
    private var debris = 0
    private var particleCursor = 0
    private var popupCursor = 0
    private val contact = SnakeContact()
    private val dropGrid = DropGrid()

    init {
        repeat(22) { snakes.add(spawn()) }
    }

    fun triggerBurstBoost() {
        if (hero.length > 5 && boost <= 0f) {
            hero.length--
            boost = 1.4f
            dropBoostPellet()
        }
    }

    private fun dropBoostPellet() {
        val segs = hero.segments
        if (segs <= 0) return
        val d = drops[debris]
        debris = (debris + 1) % drops.size
        d.x = hero.px(segs - 1)
        d.y = hero.py(segs - 1)
        d.prize = Prize.Food
        d.value = 1
    }

    private fun spawn(): Swimmer {
        repeat(10) {
            val candidate = candidate()
            if (snakes.none { it.alive && contact.find(candidate, it) }) return candidate
        }
        return candidate().apply {
            alive = false
            respawnCooldown = 0.5f
        }
    }

    private fun candidate(): Swimmer {
        val a = Random.nextFloat() * 6.283f
        val r = Random.nextInt(270, 840)
        val gift = Random.nextInt(5) == 0
        return Swimmer(
            hero.x + cos(a) * r,
            hero.y + sin(a) * r,
            a + 3f,
            if (gift) 9 else Random.nextInt(8, min(450, hero.length * 2 + 18)),
            if (gift) Prize.entries[Random.nextInt(1, 4)] else Prize.Food,
        )
    }

    private fun scatter(d: Drop, initial: Boolean = false) {
        val a = Random.nextFloat() * 6.283f
        val r = if (initial) sqrt(Random.nextFloat()) * 900 else 170f + sqrt(Random.nextFloat()) * 730f
        d.x = hero.x + cos(a) * r
        d.y = hero.y + sin(a) * r
        d.prize = if (Random.nextInt(32) == 0) Prize.entries[Random.nextInt(1, 4)] else Prize.Food
        d.value = 1
    }

    private fun emitBurst(x: Float, y: Float, count: Int, colorIndex: Int) {
        repeat(count) {
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % particles.size
            val a = Random.nextFloat() * 6.283f
            val spd = 45f + Random.nextFloat() * 120f
            p.x = x
            p.y = y
            p.vx = cos(a) * spd
            p.vy = sin(a) * spd
            p.maxLife = 0.28f + Random.nextFloat() * 0.24f
            p.life = p.maxLife
            p.radius = 2.8f + Random.nextFloat() * 3.5f
            p.colorIndex = colorIndex
        }
    }

    private fun emitPopup(x: Float, y: Float, text: String, accentIndex: Int) {
        val pop = popups[popupCursor]
        popupCursor = (popupCursor + 1) % popups.size
        pop.x = x
        pop.y = y
        pop.text = text
        pop.maxLife = 0.85f
        pop.life = pop.maxLife
        pop.accentIndex = accentIndex
    }

    private fun steerBot(s: Swimmer) {
        var best = Float.MAX_VALUE
        fun seek(x: Float, y: Float, weight: Float, flee: Boolean = false) {
            val dx = x - s.x
            val dy = y - s.y
            val cost = (dx * dx + dy * dy) * weight
            if (cost < best) {
                best = cost
                s.target = atan2(dy, dx) + if (flee) 3.14159f else 0f
            }
        }
        // 只查询周边网格内的掉落物，优先追高价值残骸和道具
        dropGrid.forEachNearby(s.x, s.y, 260f) { idx ->
            val d = drops[idx]
            val w = when {
                d.prize != Prize.Food -> 0.45f
                d.value > 1 -> 0.55f
                else -> 1f
            }
            seek(d.x, d.y, w)
        }
        for (other in snakes) {
            if (!other.alive || other === s) continue
            if (abs(other.x - s.x) > 220f || abs(other.y - s.y) > 220f) continue
            if (other.length > s.length) seek(other.x, other.y, .04f, true)
            else if (s.length > other.length && other.shield <= 0f) seek(other.x, other.y, .14f)
        }
    }

    private fun grow(s: Swimmer, amount: Int, prize: Prize, isKill: Boolean = false) {
        val gain = amount * if (s.bonus > 0) 2 else 1
        s.length += gain
        when (prize) {
            Prize.Shield -> s.shield = 8f
            Prize.Double -> s.bonus = 12f
            Prize.Magnet -> s.magnet = 10f
            Prize.Food -> Unit
        }
        if (s === hero) {
            score += 10 * gain
            foods++
            comboCount = if (comboTimer > 0f) (comboCount + 1).coerceAtMost(12) else 1
            comboTimer = COMBO_WINDOW_SECONDS
            if (isKill) {
                kills++
                lastKillEventSeq++
                hapticKillSeq++
                emitPopup(hero.x, hero.y - hero.radius - 10f, "+$gain", prize.ordinal)
            } else if (prize != Prize.Food) {
                lastPrizeEventSeq++
                val label = when (prize) {
                    Prize.Shield -> "+8s"
                    Prize.Magnet -> "+10s"
                    Prize.Double -> "×2"
                    Prize.Food -> ""
                }
                if (label.isNotEmpty()) emitPopup(hero.x, hero.y - hero.radius - 10f, label, prize.ordinal)
            } else {
                lastEatEventSeq++
            }
        }
    }

    // 每局首次被咬自动触发短暂无敌，给玩家留出转向时间。
    private var rescueAvailable = true

    private fun collide(a: Swimmer, b: Swimmer) {
        if (!contact.find(a, b)) return
        val big = if (a.length > b.length) a else b
        val small = if (big === a) b else a
        val bite = big.length > small.length && small.shield <= 0f && contact.biting
        if (bite && small === hero && rescueAvailable) {
            rescueAvailable = false
            hero.shield = 3.2f
            rescueFlash = 1f
            hapticRescueSeq++
            emitBurst(hero.x, hero.y, 12, Prize.Shield.ordinal)
        }
        if (!bite || small.shield > 0f) {
            a.repel(contact.pushX, contact.pushY, isHero = a === hero)
            b.repel(-contact.pushX, -contact.pushY, isHero = b === hero)
            return
        }
        small.alive = false
        if (small === hero) {
            // 保留玩家阵亡瞬间的蛇身与击杀者状态，方便结束后回看死因
            killer = big
            deathX = contact.biteX
            deathY = contact.biteY
            emitBurst(deathX, deathY, 14, Prize.Food.ordinal)
            return
        }
        val rewardLen = max(2, small.length / 3)
        grow(big, rewardLen, small.prize, isKill = true)
        emitBurst(small.x, small.y, 10, small.prize.ordinal)
        // 战利品残骸为高价值大光点，增强击杀正反馈
        for (i in 0 until min(small.segments, 48) step 3) {
            val d = drops[debris]
            debris = (debris + 1) % drops.size
            d.x = small.px(i)
            d.y = small.py(i)
            d.prize = Prize.Food
            d.value = 2
        }
    }

    fun tick(dt: Float) {
        elapsed += dt
        boost = max(0f, boost - dt)
        rescueFlash = max(0f, rescueFlash - dt * 1.8f)
        comboTimer = max(0f, comboTimer - dt)
        if (comboTimer <= 0f) comboCount = 1
        viewSpan += (targetViewSpan() - viewSpan) * (1f - exp(-2.5f * dt))

        if (keySteerX != 0f || keySteerY != 0f) {
            hero.target = atan2(keySteerY, keySteerX)
        }

        // 按住加速持续消耗长度并在尾部留光点
        if (boosting && boost <= 0f && hero.length > 5) {
            boostDrain += dt * 1.8f
            if (boostDrain >= 1f) {
                boostDrain -= 1f
                hero.length--
                dropBoostPellet()
            }
        } else if (!boosting) {
            boostDrain = 0f
        }

        // 重建掉落物空间网格
        dropGrid.rebuild(drops, hero.x, hero.y)

        // 错峰更新部分 AI 思考（每步 3 条），消除单帧峰值
        val botCount = snakes.size - 1
        if (botCount > 0) {
            repeat(min(3, botCount)) {
                val s = snakes[botCursor]
                if (s.alive) steerBot(s)
                botCursor++
                if (botCursor >= snakes.size) botCursor = 1
            }
        }

        val heroBoosting = isBoosting
        for (i in snakes.indices) {
            var s = snakes[i]
            if (!s.alive) {
                if (i == 0) continue
                s.respawnCooldown -= dt
                if (s.respawnCooldown <= 0f) {
                    s = spawn()
                    snakes[i] = s
                }
                if (!s.alive) continue
            } else if (i > 0 && (abs(s.x - hero.x) > 960f || abs(s.y - hero.y) > 960f)) {
                s = spawn()
                snakes[i] = s
                if (!s.alive) continue
            }
            val baseSpeed = (if (i == 0) 165f else 128f) - s.radius * 1.15f
            val extra = if (i == 0 && heroBoosting) 92f else 0f
            s.move(dt, baseSpeed + extra, player = i == 0)
        }

        // 越界光点重新散播
        for (d in drops) {
            if (abs(d.x - hero.x) > 960f || abs(d.y - hero.y) > 960f) scatter(d)
        }

        // 利用空间网格处理磁铁吸附与吞噬
        for (s in snakes) {
            if (!s.alive) continue
            val eatR = s.radius + 7f
            val eatRSq = eatR * eatR
            val queryR = if (s.magnet > 0f) 136f else eatR
            val queryRSq = queryR * queryR
            dropGrid.forEachNearby(s.x, s.y, queryR) { idx ->
                val d = drops[idx]
                val dx = s.x - d.x
                val dy = s.y - d.y
                val distSq = dx * dx + dy * dy
                if (distSq <= eatRSq) {
                    grow(s, d.value, d.prize)
                    scatter(d)
                } else if (s.magnet > 0f && distSq <= queryRSq && distSq > 1f) {
                    // 磁铁范围内光点高速飞向蛇头
                    val invDist = 1f / sqrt(distSq)
                    val pull = min(sqrt(distSq), 420f * dt)
                    d.x += dx * invDist * pull
                    d.y += dy * invDist * pull
                }
            }
        }

        // 蛇与蛇碰撞
        for (i in snakes.indices) {
            val a = snakes[i]
            if (!a.alive) continue
            for (j in i + 1 until snakes.size) {
                val b = snakes[j]
                if (b.alive) {
                    collide(a, b)
                    if (!hero.alive) return
                }
            }
        }

        // 更新粒子与飘字
        for (p in particles) {
            if (p.life > 0f) {
                p.life = max(0f, p.life - dt)
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= 0.92f
                p.vy *= 0.92f
            }
        }
        for (pop in popups) {
            if (pop.life > 0f) {
                pop.life = max(0f, pop.life - dt)
                pop.y -= 28f * dt
            }
        }
    }
}

// 头部索引为 -1。先用 AABB 粗筛，再按轨迹间距 6 跳步剪枝。
private const val COMBO_WINDOW_SECONDS = 2.2f

private class SnakeContact {
    var biting = false
    var pushX = 0f
    var pushY = 0f
    var biteX = 0f
    var biteY = 0f

    fun find(a: Swimmer, b: Swimmer): Boolean {
        biting = false
        if (a.maxX < b.minX || b.maxX < a.minX || a.maxY < b.minY || b.maxY < a.minY) return false
        val big = if (a.length > b.length) a else b
        val outer = if (a.segments <= b.segments) a else b
        val inner = if (outer === a) b else a
        val limit = outer.radius + inner.radius
        val limitSq = limit * limit
        val skipThresholdSq = (limit + 6f) * (limit + 6f)
        val bigCos = cos(big.angle)
        val bigSin = sin(big.angle)
        var depth = 0f
        for (i in -1 until outer.segments) {
            val x = outer.cx(i)
            val y = outer.cy(i)
            val radius = outer.cr(i)
            var j = -1
            while (j < inner.segments) {
                val dx = x - inner.cx(j)
                val dy = y - inner.cy(j)
                val distSq = dx * dx + dy * dy
                if (distSq > limitSq) {
                    if (distSq > skipThresholdSq) {
                        j += max(1, ((sqrt(distSq) - limit) / 6f).toInt())
                    } else {
                        j++
                    }
                    continue
                }
                val distance = sqrt(distSq)
                val overlap = radius + inner.cr(j) - distance
                if (overlap >= 0f && !biting) {
                    // 蛇头前方左右各 60° 才算咬中，侧擦、身体接触只分离。
                    val head = if (outer === big) i else j
                    if (head == -1 && distance > 0f) {
                        val forward = dx * bigCos + dy * bigSin
                        biting = (if (outer === big) -forward else forward) >= distance * .5f
                        if (biting) {
                            biteX = (x + inner.cx(j)) * 0.5f
                            biteY = (y + inner.cy(j)) * 0.5f
                        }
                    }
                }
                if (overlap >= 0f && overlap + .1f > depth) {
                    depth = overlap + .1f
                    val push = if (outer === a) depth * 0.5f else -depth * 0.5f
                    pushX = if (distance > 0f) dx / distance * push else push
                    pushY = if (distance > 0f) dy / distance * push else 0f
                }
                j++
            }
        }
        return depth > 0f
    }
}
