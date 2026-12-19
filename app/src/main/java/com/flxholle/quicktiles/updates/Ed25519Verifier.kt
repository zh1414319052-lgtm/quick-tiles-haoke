package com.flxholle.quicktiles.updates

import java.math.BigInteger
import java.security.MessageDigest
import java.util.Arrays

/**
 * Pure Kotlin/JVM RFC 8032 Ed25519 signature verifier.
 * Zero external dependencies; compatible with Android API 16+ and JVM unit tests.
 */
object Ed25519Verifier {
    private val TWO: BigInteger = BigInteger.valueOf(2)
    private val THREE: BigInteger = BigInteger.valueOf(3)
    private val FOUR: BigInteger = BigInteger.valueOf(4)
    private val FIVE: BigInteger = BigInteger.valueOf(5)
    private val SEVEN: BigInteger = BigInteger.valueOf(7)
    private val EIGHT: BigInteger = BigInteger.valueOf(8)

    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val L: BigInteger = BigInteger.ONE.shiftLeft(252)
        .add(BigInteger("27742317777372353535851937790883648493"))
    private val D: BigInteger = BigInteger.valueOf(-121665)
        .multiply(BigInteger.valueOf(121666).modInverse(P))
        .mod(P)
    private val D2: BigInteger = D.multiply(TWO).mod(P)
    private val P_MINUS_5_DIV_8: BigInteger = P.subtract(FIVE).divide(EIGHT)
    private val SQRT_MINUS_ONE: BigInteger = TWO.modPow(P.subtract(BigInteger.ONE).divide(FOUR), P)

    private val IDENTITY = ExtPoint(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
    private val BASE_POINT: ExtPoint = run {
        val y = FOUR.multiply(FIVE.modInverse(P)).mod(P)
        val x = recoverX(y, 0) ?: error("Invalid Ed25519 base point")
        ExtPoint(x, y, BigInteger.ONE, x.multiply(y).mod(P))
    }

    private class ExtPoint(
        val x: BigInteger,
        val y: BigInteger,
        val z: BigInteger,
        val t: BigInteger,
    )

    fun verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (publicKey.size != 32 || signature.size != 64) return false

        val rBytes = Arrays.copyOfRange(signature, 0, 32)
        val sBytes = Arrays.copyOfRange(signature, 32, 64)

        val s = fromLittleEndian(sBytes)
        if (s.signum() < 0 || s >= L) return false

        val rPoint = decodePoint(rBytes) ?: return false
        val aPoint = decodePoint(publicKey) ?: return false

        val digest = MessageDigest.getInstance("SHA-512")
        digest.update(rBytes)
        digest.update(publicKey)
        digest.update(message)
        val k = fromLittleEndian(digest.digest()).mod(L)

        // Strict verification matching OpenSSL/Node: [S]B == R + [k]A
        val lhs = scalarMul(BASE_POINT, s)
        val rhs = pointAdd(rPoint, scalarMul(aPoint, k))
        return Arrays.equals(encodePoint(lhs), encodePoint(rhs))
    }

    private fun recoverX(y: BigInteger, sign: Int): BigInteger? {
        if (y.signum() < 0 || y >= P) return null
        val y2 = y.multiply(y).mod(P)
        val u = y2.subtract(BigInteger.ONE).mod(P)
        val v = D.multiply(y2).add(BigInteger.ONE).mod(P)
        if (v.signum() == 0) return null

        val v3 = v.multiply(v).mod(P).multiply(v).mod(P)
        val v7 = v3.multiply(v3).mod(P).multiply(v).mod(P)
        val uv7 = u.multiply(v7).mod(P)
        var x = u.multiply(v3).mod(P).multiply(uv7.modPow(P_MINUS_5_DIV_8, P)).mod(P)

        val vx2 = v.multiply(x).mod(P).multiply(x).mod(P)
        val uMod = u.mod(P)
        if (vx2 != uMod) {
            if (vx2 == P.subtract(uMod).mod(P)) {
                x = x.multiply(SQRT_MINUS_ONE).mod(P)
            } else {
                return null
            }
        }
        if (x.signum() == 0 && sign == 1) return null
        val xBit = if (x.testBit(0)) 1 else 0
        if (xBit != sign) {
            x = P.subtract(x)
        }
        return x
    }

    private fun decodePoint(encoded: ByteArray): ExtPoint? {
        if (encoded.size != 32) return null
        val copy = encoded.copyOf()
        val sign = (copy[31].toInt() ushr 7) and 1
        copy[31] = (copy[31].toInt() and 0x7F).toByte()
        val y = fromLittleEndian(copy)
        if (y >= P) return null
        val x = recoverX(y, sign) ?: return null
        return ExtPoint(x, y, BigInteger.ONE, x.multiply(y).mod(P))
    }

    private fun encodePoint(point: ExtPoint): ByteArray {
        val zInv = point.z.modInverse(P)
        val x = point.x.multiply(zInv).mod(P)
        val y = point.y.multiply(zInv).mod(P)
        val out = toLittleEndian32(y)
        if (x.testBit(0)) {
            out[31] = (out[31].toInt() or 0x80).toByte()
        }
        return out
    }

    private fun pointAdd(p: ExtPoint, q: ExtPoint): ExtPoint {
        val a = p.y.subtract(p.x).multiply(q.y.subtract(q.x)).mod(P)
        val b = p.y.add(p.x).multiply(q.y.add(q.x)).mod(P)
        val c = p.t.multiply(D2).multiply(q.t).mod(P)
        val d = p.z.multiply(TWO).multiply(q.z).mod(P)
        val e = b.subtract(a).mod(P)
        val f = d.subtract(c).mod(P)
        val g = d.add(c).mod(P)
        val h = b.add(a).mod(P)
        return ExtPoint(
            x = e.multiply(f).mod(P),
            y = g.multiply(h).mod(P),
            z = f.multiply(g).mod(P),
            t = e.multiply(h).mod(P),
        )
    }

    private fun scalarMul(point: ExtPoint, scalar: BigInteger): ExtPoint {
        var result = IDENTITY
        var base = point
        var k = scalar
        while (k.signum() > 0) {
            if (k.testBit(0)) {
                result = pointAdd(result, base)
            }
            base = pointAdd(base, base)
            k = k.shiftRight(1)
        }
        return result
    }

    private fun fromLittleEndian(bytes: ByteArray): BigInteger {
        val be = ByteArray(bytes.size)
        for (i in bytes.indices) {
            be[bytes.size - 1 - i] = bytes[i]
        }
        return BigInteger(1, be)
    }

    private fun toLittleEndian32(value: BigInteger): ByteArray {
        val be = value.toByteArray()
        val out = ByteArray(32)
        var outIdx = 0
        for (i in be.size - 1 downTo 0) {
            if (outIdx >= 32) break
            out[outIdx++] = be[i]
        }
        return out
    }
}
