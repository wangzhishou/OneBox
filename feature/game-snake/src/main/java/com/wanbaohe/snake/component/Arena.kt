package com.wanbaohe.snake.component

import kotlin.math.*
import kotlin.random.Random

internal enum class Prize { Food, Shield, Magnet, Double }
internal class Drop(var x: Float, var y: Float, var prize: Prize)
internal class Swimmer(var x: Float, var y: Float, var angle: Float, var length: Int, val prize: Prize) {
    var target = angle
    var shield = 0f
    var magnet = 0f
    var bonus = 0f
    var alive = true
    val radius get() = 8f + min(12f, sqrt(length.toFloat()) * .55f)

    // 每走 6 个世界单位记录一个轨迹点，扩容时按头尾顺序复制。
    private var xs = FloatArray(max(64, length))
    private var ys = FloatArray(xs.size)
    private var first = 0
    private var count = length
    private var distance = 0f
    val segments get() = min(count, length)
    fun px(i: Int) = xs[(first + i) % xs.size]
    fun py(i: Int) = ys[(first + i) % ys.size]
    init {
        for (i in 0 until length) {
            xs[i] = x - cos(angle) * i * 6
            ys[i] = y - sin(angle) * i * 6
        }
    }

    fun bodyRadius(i: Int) = radius * (.57f + .38f * min(1f, (segments-i)/9f))
    fun cx(i: Int) = if (i < 0) x else px(i)
    fun cy(i: Int) = if (i < 0) y else py(i)
    fun cr(i: Int) = if (i < 0) radius else bodyRadius(i)

    fun repel(dx: Float, dy: Float) {
        x += dx
        y += dy
        for (i in 0 until segments) {
            val index = (first+i) % xs.size
            xs[index] += dx
            ys[index] += dy
        }
        angle = atan2(dy, dx)
        target = angle
    }

    fun move(dt: Float, speed: Float) {
        val turn = dt * 86 / radius
        val delta = target - angle
        angle += atan2(sin(delta), cos(delta)).coerceIn(-turn, turn)
        val step = dt * speed
        x += cos(angle) * step
        y += sin(angle) * step
        distance += step
        if (distance >= 6) {
            distance -= 6
            if (count == xs.size && length > count) {
                val nx = FloatArray(count * 2) { if (it < count) px(it) else 0f }
                ys = FloatArray(nx.size) { if (it < count) py(it) else 0f }
                xs = nx
                first = 0
            }
            first = (first + xs.lastIndex) % xs.size
            xs[first] = x - cos(angle) * distance
            ys[first] = y - sin(angle) * distance
            count = min(count + 1, length)
        }
        shield = max(0f, shield - dt)
        magnet = max(0f, magnet - dt)
        bonus = max(0f, bonus - dt)
    }
}

internal class Arena(val goal: Int, val points: Int) {
    val hero = Swimmer(0f, 0f, -.8f, 14, Prize.Food).apply { shield = 5f }
    val snakes = mutableListOf(hero)
    val drops = Array(230) { Drop(0f, 0f, Prize.Food).also { scatter(it, true) } }
    var elapsed = 0f
    var score = 0
    var foods = 0
    var reached = false
    var boost = 0f
    private var think = 0f
    private var debris = 0
    private val contact = SnakeContact()
    init { repeat(22) { snakes.add(spawn()) } }

    private fun spawn(): Swimmer {
        repeat(12) {
            val candidate = candidate()
            if (snakes.none { it.alive && contact.find(candidate, it) }) return candidate
        }
        return candidate().apply { alive = false }
    }

    private fun candidate(): Swimmer {
        val a = Random.nextFloat() * 6.283f
        val r = Random.nextInt(245, 830)
        val gift = Random.nextInt(5) == 0
        return Swimmer(hero.x + cos(a)*r, hero.y + sin(a)*r, a + 3f,
            if (gift) 9 else Random.nextInt(8, min(450, hero.length * 2 + 18)),
            if (gift) Prize.entries[Random.nextInt(1, 4)] else Prize.Food)
    }

    private fun scatter(d: Drop, initial: Boolean = false) {
        val a = Random.nextFloat() * 6.283f
        val r = if (initial) sqrt(Random.nextFloat()) * 900 else 160f + sqrt(Random.nextFloat()) * 740f
        d.x = hero.x + cos(a)*r
        d.y = hero.y + sin(a)*r
        d.prize = if (Random.nextInt(32) == 0) Prize.entries[Random.nextInt(1,4)] else Prize.Food
    }

    private fun steerBot(s: Swimmer) {
        var best = Float.MAX_VALUE
        fun seek(x: Float, y: Float, weight: Float, flee: Boolean = false) {
            val dx = x - s.x
            val dy = y - s.y
            val cost = (dx*dx + dy*dy) * weight
            if (cost < best) {
                best = cost
                s.target = atan2(dy, dx) + if (flee) 3.14159f else 0f
            }
        }
        for (d in drops) seek(d.x, d.y, 1f)
        for (other in snakes) {
            if (other === s || abs(other.x-s.x)>200 || abs(other.y-s.y)>200) continue
            if (other.length > s.length) seek(other.x, other.y, .045f, true)
            else if (s.length > other.length) seek(other.x, other.y, .15f)
        }
    }

    private fun grow(s: Swimmer, amount: Int, prize: Prize) {
        val gain = amount * if (s.bonus > 0) 2 else 1
        s.length += gain
        when (prize) {
            Prize.Shield -> s.shield = 8f
            Prize.Double -> s.bonus = 12f
            Prize.Magnet -> s.magnet = 10f
            Prize.Food -> Unit
        }
        if (s === hero) { score += 10 * gain; foods++ }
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
            hero.shield = 3f
        }
        if (!bite || small.shield > 0f) {
            a.repel(contact.pushX, contact.pushY)
            b.repel(-contact.pushX, -contact.pushY)
            return
        }
        small.alive = false
        grow(big, max(1,small.length/3), small.prize)
        for (i in 0 until min(small.segments, 48) step 3) {
            val d = drops[debris]
            debris = (debris+1)%drops.size
            d.x = small.px(i)
            d.y = small.py(i)
            d.prize = Prize.Food
        }
    }

    fun tick(dt: Float) {
        elapsed += dt
        think -= dt
        boost = max(0f, boost-dt)
        for (i in snakes.indices) {
            var s = snakes[i]
            if (!s.alive || abs(s.x-hero.x)>950 || abs(s.y-hero.y)>950) {
                s = spawn()
                snakes[i] = s
            }
            if (!s.alive) continue
            if (i>0 && think<=0) steerBot(s)
            s.move(dt, (if (i==0) 139f else 110f) - s.radius*2 + if (i==0 && boost>0) 95 else 0)
        }
        if (think<=0) think = .16f
        for (d in drops) {
            if (abs(d.x-hero.x)>950 || abs(d.y-hero.y)>950) scatter(d)
            for (s in snakes) {
                if (!s.alive) continue
                val dx = s.x-d.x
                val dy = s.y-d.y
                val r = if (s.magnet>0) 108f else s.radius+6
                if (dx*dx+dy*dy <= r*r) {
                    grow(s,1,d.prize)
                    scatter(d)
                    break
                }
            }
        }
        for (i in snakes.indices) for (j in i+1 until snakes.size) {
            if (snakes[i].alive && snakes[j].alive) collide(snakes[i], snakes[j])
        }
    }
}

// 头部索引为 -1。相邻轨迹点间距最多 6，按剩余间隙跳过不可能相撞的区间。
private class SnakeContact {
    var biting = false
    var pushX = 0f
    var pushY = 0f

    fun find(a: Swimmer, b: Swimmer): Boolean {
        biting = false
        val big = if (a.length > b.length) a else b
        val outer = if (a.segments <= b.segments) a else b
        val inner = if (outer === a) b else a
        val limit = outer.radius + inner.radius
        val reach = limit + 6f * (outer.segments + inner.segments)
        if (abs(a.x-b.x) > reach || abs(a.y-b.y) > reach) return false
        var depth = 0f
        for (i in -1 until outer.segments) {
            val x = outer.cx(i)
            val y = outer.cy(i)
            val radius = outer.cr(i)
            var j = -1
            while (j < inner.segments) {
                val dx = x - inner.cx(j)
                val dy = y - inner.cy(j)
                val distance = sqrt(dx*dx + dy*dy)
                if (distance > limit) {
                    j += max(1, ((distance-limit)/6f).toInt())
                    continue
                }
                val overlap = radius + inner.cr(j) - distance
                if (overlap >= 0f && !biting) {
                    // 蛇头前方左右各 60° 才算咬中，侧擦、身体接触只分离。
                    val head = if (outer === big) i else j
                    if (head == -1 && distance > 0f) {
                        val forward = dx*cos(big.angle) + dy*sin(big.angle)
                        biting = (if (outer === big) -forward else forward) >= distance*.5f
                    }
                }
                if (overlap >= 0f && overlap + .1f > depth) {
                    depth = overlap + .1f
                    val push = if (outer === a) depth/2 else -depth/2
                    pushX = if (distance > 0f) dx/distance*push else push
                    pushY = if (distance > 0f) dy/distance*push else 0f
                }
                j++
            }
        }
        return depth > 0f
    }
}
