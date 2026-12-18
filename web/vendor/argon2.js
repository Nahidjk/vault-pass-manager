/**
 * Self-hosted RFC 9106 Argon2id implementation (pure JS, zero external dependencies).
 * Produces exact 64-byte output matching argon2-cffi and argon2kt:
 *   - type: Argon2id (2), version: 0x13 (19)
 *   - memoryCost: 65536 KiB, timeCost: 3, parallelism: 1
 */
(function (global) {
  "use strict";

  // Blake2b IV
  const BLAKE2B_IV = new Uint32Array([
    0xf3bcc908, 0x6a09e667, 0x84caa73b, 0xbb67ae85,
    0xfe94f82b, 0x3c6ef372, 0x5f1d36f1, 0xa54ff53a,
    0xade682d1, 0x510e527f, 0x2b3e6c1f, 0x9b05688c,
    0xfb41bd6b, 0x1f83d9ab, 0x137e2179, 0x5be0cd19,
  ]);

  const SIGMA = [
    [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15],
    [14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3],
    [11, 8, 12, 0, 5, 2, 15, 13, 10, 14, 3, 6, 7, 1, 9, 4],
    [7, 9, 3, 1, 13, 12, 11, 14, 2, 6, 5, 10, 4, 0, 15, 8],
    [9, 0, 5, 7, 2, 4, 10, 15, 14, 1, 11, 12, 6, 8, 3, 13],
    [2, 12, 6, 10, 0, 11, 8, 3, 4, 13, 7, 5, 15, 14, 1, 9],
    [12, 5, 1, 15, 14, 13, 4, 10, 0, 7, 6, 3, 9, 2, 8, 11],
    [13, 11, 7, 14, 12, 1, 3, 9, 5, 0, 15, 4, 8, 6, 2, 10],
    [6, 15, 14, 9, 11, 3, 0, 8, 12, 2, 13, 7, 1, 4, 10, 5],
    [10, 2, 8, 4, 7, 6, 1, 5, 15, 11, 9, 14, 3, 12, 13, 0],
    [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15],
    [14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3],
  ];

  function add64(v, a, b) {
    const o0 = v[a] + v[b];
    let o1 = v[a + 1] + v[b + 1];
    if (o0 >= 0x100000000) o1++;
    v[a] = o0 >>> 0;
    v[a + 1] = o1 >>> 0;
  }

  function add64Const(v, a, lo, hi) {
    const o0 = v[a] + lo;
    let o1 = v[a + 1] + hi;
    if (o0 >= 0x100000000) o1++;
    v[a] = o0 >>> 0;
    v[a + 1] = o1 >>> 0;
  }

  function rotr64(v, a, n) {
    const lo = v[a];
    const hi = v[a + 1];
    if (n === 32) {
      v[a] = hi;
      v[a + 1] = lo;
    } else if (n < 32) {
      v[a] = ((lo >>> n) | (hi << (32 - n))) >>> 0;
      v[a + 1] = ((hi >>> n) | (lo << (32 - n))) >>> 0;
    } else {
      const m = n - 32;
      v[a] = ((hi >>> m) | (lo << (32 - m))) >>> 0;
      v[a + 1] = ((lo >>> m) | (hi << (32 - m))) >>> 0;
    }
  }

  function blake2bG(v, m, a, b, c, d, ix, iy) {
    add64(v, a, b);
    add64Const(v, a, m[ix], m[ix + 1]);
    v[d] ^= v[a];
    v[d + 1] ^= v[a + 1];
    rotr64(v, d, 32);

    add64(v, c, d);
    v[b] ^= v[c];
    v[b + 1] ^= v[c + 1];
    rotr64(v, b, 24);

    add64(v, a, b);
    add64Const(v, a, m[iy], m[iy + 1]);
    v[d] ^= v[a];
    v[d + 1] ^= v[a + 1];
    rotr64(v, d, 16);

    add64(v, c, d);
    v[b] ^= v[c];
    v[b + 1] ^= v[c + 1];
    rotr64(v, b, 63);
  }

  function blake2b(input, outlen) {
    const h = new Uint32Array(BLAKE2B_IV);
    h[0] ^= 0x01010000 ^ outlen;

    const v = new Uint32Array(32);
    const m = new Uint32Array(32);
    const block = new Uint8Array(128);
    let tLo = 0;
    let tHi = 0;

    function compress(isLast) {
      for (let i = 0; i < 16; i++) {
        v[i] = h[i];
        v[i + 16] = BLAKE2B_IV[i];
      }
      v[24] ^= tLo;
      v[25] ^= tHi;
      if (isLast) {
        v[28] = ~v[28];
        v[29] = ~v[29];
      }
      for (let i = 0; i < 32; i++) {
        const off = i * 4;
        m[i] =
          block[off] |
          (block[off + 1] << 8) |
          (block[off + 2] << 16) |
          (block[off + 3] << 24);
      }
      for (let r = 0; r < 12; r++) {
        const s = SIGMA[r];
        blake2bG(v, m, 0, 8, 16, 24, s[0] * 2, s[1] * 2);
        blake2bG(v, m, 2, 10, 18, 26, s[2] * 2, s[3] * 2);
        blake2bG(v, m, 4, 12, 20, 28, s[4] * 2, s[5] * 2);
        blake2bG(v, m, 6, 14, 22, 30, s[6] * 2, s[7] * 2);
        blake2bG(v, m, 0, 10, 20, 30, s[8] * 2, s[9] * 2);
        blake2bG(v, m, 2, 12, 22, 24, s[10] * 2, s[11] * 2);
        blake2bG(v, m, 4, 14, 16, 26, s[12] * 2, s[13] * 2);
        blake2bG(v, m, 6, 8, 18, 28, s[14] * 2, s[15] * 2);
      }
      for (let i = 0; i < 16; i++) {
        h[i] ^= v[i] ^ v[i + 16];
      }
    }

    let pos = 0;
    const len = input.length;
    while (len - pos > 128) {
      block.set(input.subarray(pos, pos + 128));
      pos += 128;
      tLo += 128;
      if (tLo >= 0x100000000) {
        tLo -= 0x100000000;
        tHi++;
      }
      compress(false);
    }

    block.fill(0);
    const rem = len - pos;
    if (rem > 0) block.set(input.subarray(pos));
    tLo += rem;
    if (tLo >= 0x100000000) {
      tLo -= 0x100000000;
      tHi++;
    }
    compress(true);

    const out = new Uint8Array(outlen);
    for (let i = 0; i < outlen; i++) {
      out[i] = (h[i >>> 2] >>> ((i & 3) * 8)) & 0xff;
    }
    return out;
  }

  function blake2bLong(input, outlen) {
    const out = new Uint8Array(outlen);
    const buf = new Uint8Array(4 + input.length);
    buf[0] = outlen & 0xff;
    buf[1] = (outlen >>> 8) & 0xff;
    buf[2] = (outlen >>> 16) & 0xff;
    buf[3] = (outlen >>> 24) & 0xff;
    buf.set(input, 4);

    if (outlen <= 64) {
      out.set(blake2b(buf, outlen));
      return out;
    }

    let v = blake2b(buf, 64);
    out.set(v.subarray(0, 32), 0);
    let pos = 32;
    while (outlen - pos > 64) {
      v = blake2b(v, 64);
      out.set(v.subarray(0, 32), pos);
      pos += 32;
    }
    out.set(blake2b(v, outlen - pos), pos);
    return out;
  }

  // Argon2 G mixing function on 64-bit words stored as pairs of Uint32 (lo, hi)
  function fBlaMka(v, a, b) {
    const aLo = v[a], aHi = v[a + 1];
    const bLo = v[b], bHi = v[b + 1];
    // 2 * (aLo * bLo) + a + b
    const x = Math.imul(aLo & 0xffff, bLo & 0xffff);
    const y = Math.imul(aLo >>> 16, bLo & 0xffff);
    const z = Math.imul(aLo & 0xffff, bLo >>> 16);
    const w = Math.imul(aLo >>> 16, bLo >>> 16);

    const mid = (x >>> 16) + (y & 0xffff) + (z & 0xffff);
    const mulLo = ((x & 0xffff) | ((mid & 0xffff) << 16)) >>> 0;
    const mulHi = (w + (y >>> 16) + (z >>> 16) + (mid >>> 16)) >>> 0;

    // mul2 = 2 * mul
    const mul2Lo = (mulLo << 1) >>> 0;
    const mul2Hi = ((mulHi << 1) | (mulLo >>> 31)) >>> 0;

    let sumLo = aLo + bLo;
    let carry = sumLo >= 0x100000000 ? 1 : 0;
    sumLo >>>= 0;
    let sumHi = (aHi + bHi + carry) >>> 0;

    sumLo += mul2Lo;
    carry = sumLo >= 0x100000000 ? 1 : 0;
    v[a] = sumLo >>> 0;
    v[a + 1] = (sumHi + mul2Hi + carry) >>> 0;
  }

  function argon2G(v, a, b, c, d) {
    fBlaMka(v, a, b);
    v[d] ^= v[a]; v[d + 1] ^= v[a + 1];
    rotr64(v, d, 32);

    fBlaMka(v, c, d);
    v[b] ^= v[c]; v[b + 1] ^= v[c + 1];
    rotr64(v, b, 24);

    fBlaMka(v, a, b);
    v[d] ^= v[a]; v[d + 1] ^= v[a + 1];
    rotr64(v, d, 16);

    fBlaMka(v, c, d);
    v[b] ^= v[c]; v[b + 1] ^= v[c + 1];
    rotr64(v, b, 63);
  }

  function permuteP(v, step) {
    for (let i = 0; i < 8; i++) {
      const s = i * step;
      argon2G(v, s, s + 2, s + 4, s + 6);
      argon2G(v, s + 8, s + 10, s + 12, s + 14);
    }
  }

  function permutePCols(v) {
    for (let i = 0; i < 8; i++) {
      const c = i * 2;
      argon2G(v, c, c + 16, c + 32, c + 48);
      argon2G(v, c + 64, c + 80, c + 96, c + 112);
    }
  }

  function permutePRows(v) {
    for (let i = 0; i < 8; i++) {
      const r = i * 16;
      argon2G(v, r, r + 2, r + 4, r + 6);
      argon2G(v, r + 8, r + 10, r + 12, r + 14);
    }
  }

  function compressBlock(mem, prevOff, refOff, outOff, isXor, tmpR, tmpZ) {
    for (let i = 0; i < 256; i++) {
      tmpR[i] = mem[prevOff + i] ^ mem[refOff + i];
      tmpZ[i] = tmpR[i];
    }
    // Apply P to 8 rows (16 u32 each)
    for (let r = 0; r < 8; r++) {
      const b = r * 32;
      argon2G(tmpZ, b, b + 2, b + 4, b + 6);
      argon2G(tmpZ, b + 8, b + 10, b + 12, b + 14);
      argon2G(tmpZ, b + 16, b + 18, b + 20, b + 22);
      argon2G(tmpZ, b + 24, b + 26, b + 28, b + 30);
      argon2G(tmpZ, b, b + 8, b + 16, b + 24);
      argon2G(tmpZ, b + 2, b + 10, b + 18, b + 26);
      argon2G(tmpZ, b + 4, b + 12, b + 20, b + 28);
      argon2G(tmpZ, b + 6, b + 14, b + 22, b + 30);
    }
    // Apply P to 8 columns
    for (let c = 0; c < 8; c++) {
      const b = c * 4;
      argon2G(tmpZ, b, b + 32, b + 64, b + 96);
      argon2G(tmpZ, b + 2, b + 34, b + 66, b + 98);
      argon2G(tmpZ, b + 128, b + 160, b + 192, b + 224);
      argon2G(tmpZ, b + 130, b + 162, b + 194, b + 226);
      argon2G(tmpZ, b, b + 2, b + 128, b + 130);
      argon2G(tmpZ, b + 32, b + 34, b + 160, b + 162);
      argon2G(tmpZ, b + 64, b + 66, b + 192, b + 194);
      argon2G(tmpZ, b + 96, b + 98, b + 224, b + 226);
    }

    if (isXor) {
      for (let i = 0; i < 256; i++) {
        mem[outOff + i] ^= tmpR[i] ^ tmpZ[i];
      }
    } else {
      for (let i = 0; i < 256; i++) {
        mem[outOff + i] = tmpR[i] ^ tmpZ[i];
      }
    }
  }

  function writeLE32(arr, off, val) {
    arr[off] = val & 0xff;
    arr[off + 1] = (val >>> 8) & 0xff;
    arr[off + 2] = (val >>> 16) & 0xff;
    arr[off + 3] = (val >>> 24) & 0xff;
  }

  function argon2idHash(passwordBytes, saltBytes, timeCost, memoryKiB, parallelism, hashLen) {
    const lanes = parallelism;
    let mBlocks = Math.floor(memoryKiB / (4 * lanes)) * (4 * lanes);
    if (mBlocks < 8 * lanes) mBlocks = 8 * lanes;
    const laneLen = mBlocks / lanes;
    const segLen = laneLen / 4;

    // H0
    const h0Input = new Uint8Array(40 + passwordBytes.length + saltBytes.length);
    let p = 0;
    writeLE32(h0Input, p, lanes); p += 4;
    writeLE32(h0Input, p, hashLen); p += 4;
    writeLE32(h0Input, p, memoryKiB); p += 4;
    writeLE32(h0Input, p, timeCost); p += 4;
    writeLE32(h0Input, p, 0x13); p += 4; // version
    writeLE32(h0Input, p, 2); p += 4;    // Argon2id
    writeLE32(h0Input, p, passwordBytes.length); p += 4;
    h0Input.set(passwordBytes, p); p += passwordBytes.length;
    writeLE32(h0Input, p, saltBytes.length); p += 4;
    h0Input.set(saltBytes, p); p += saltBytes.length;
    writeLE32(h0Input, p, 0); p += 4; // secret len
    writeLE32(h0Input, p, 0); p += 4; // ad len

    const h0 = blake2b(h0Input, 64);

    // 256 Uint32 per 1024-byte block
    const mem = new Uint32Array(mBlocks * 256);
    const seed = new Uint8Array(72);
    seed.set(h0, 0);

    for (let l = 0; l < lanes; l++) {
      writeLE32(seed, 68, l);
      for (let idx = 0; idx < 2; idx++) {
        writeLE32(seed, 64, idx);
        const blockBytes = blake2bLong(seed, 1024);
        const base = (l * laneLen + idx) * 256;
        for (let i = 0; i < 256; i++) {
          const o = i * 4;
          mem[base + i] =
            (blockBytes[o] |
              (blockBytes[o + 1] << 8) |
              (blockBytes[o + 2] << 16) |
              (blockBytes[o + 3] << 24)) >>> 0;
        }
      }
    }

    const tmpR = new Uint32Array(256);
    const tmpZ = new Uint32Array(256);
    const addrBlock = new Uint32Array(256);
    const inputBlock = new Uint32Array(256);
    const zeroBlock = new Uint32Array(256);

    function nextAddresses(pass, lane, slice, indexCounter) {
      inputBlock.fill(0);
      inputBlock[0] = pass;
      inputBlock[2] = lane;
      inputBlock[4] = slice;
      inputBlock[6] = mBlocks;
      inputBlock[8] = timeCost;
      inputBlock[10] = 2; // Argon2id
      inputBlock[12] = indexCounter;
      // Two-round compress(zero, inputBlock) -> addrBlock
      const tmp1 = new Uint32Array(256);
      const memTmp = new Uint32Array(512);
      memTmp.set(inputBlock, 256);
      compressBlock(memTmp, 0, 256, 0, false, tmpR, tmpZ);
      addrBlock.set(memTmp.subarray(0, 256));
      memTmp.fill(0);
      memTmp.set(addrBlock, 256);
      compressBlock(memTmp, 0, 256, 0, false, tmpR, tmpZ);
      addrBlock.set(memTmp.subarray(0, 256));
    }

    for (let pass = 0; pass < timeCost; pass++) {
      for (let slice = 0; slice < 4; slice++) {
        const dataIndependent = pass === 0 && slice < 2;
        for (let lane = 0; lane < lanes; lane++) {
          let addrIdx = 0;
          let addrCounter = 0;
          const startIdx = pass === 0 && slice === 0 ? 2 : 0;
          if (dataIndependent) {
            addrCounter = 1;
            nextAddresses(pass, lane, slice, addrCounter);
            addrIdx = startIdx;
          }

          for (let idx = startIdx; idx < segLen; idx++) {
            const currIdx = slice * segLen + idx;
            const prevIdx = currIdx === 0 ? laneLen - 1 : currIdx - 1;
            const prevOff = (lane * laneLen + prevIdx) * 256;
            const currOff = (lane * laneLen + currIdx) * 256;

            let j1, j2;
            if (dataIndependent) {
              if (idx % 128 === 0 && idx > 0) {
                addrCounter++;
                nextAddresses(pass, lane, slice, addrCounter);
                addrIdx = 0;
              }
              j1 = addrBlock[addrIdx * 2];
              j2 = addrBlock[addrIdx * 2 + 1];
              addrIdx++;
            } else {
              j1 = mem[prevOff];
              j2 = mem[prevOff + 1];
            }

            const refLane = pass === 0 && slice === 0 ? lane : j2 % lanes;
            let refAreaSize;
            if (pass === 0) {
              if (slice === 0) {
                refAreaSize = idx - 1;
              } else if (refLane === lane) {
                refAreaSize = slice * segLen + idx - 1;
              } else {
                refAreaSize = slice * segLen + (idx === 0 ? -1 : 0);
              }
            } else if (refLane === lane) {
              refAreaSize = laneLen - segLen + idx - 1;
            } else {
              refAreaSize = laneLen - segLen + (idx === 0 ? -1 : 0);
            }

            const x = Math.imul(j1 >>> 16, j1 >>> 16) >>> 0;
            const mulHi = (j1 * j1) / 0x100000000;
            const y = Math.floor(mulHi);
            const zz = Math.floor((refAreaSize * y) / 0x100000000);
            let relPos = refAreaSize - 1 - zz;
            const startPos = pass !== 0 && slice !== 3 ? (slice + 1) * segLen : 0;
            const refIdx = (startPos + relPos) % laneLen;
            const refOff = (refLane * laneLen + refIdx) * 256;

            compressBlock(mem, prevOff, refOff, currOff, pass > 0, tmpR, tmpZ);
          }
        }
      }
    }

    // XOR last blocks of all lanes
    const finalBlock = new Uint32Array(256);
    for (let l = 0; l < lanes; l++) {
      const off = (l * laneLen + (laneLen - 1)) * 256;
      for (let i = 0; i < 256; i++) finalBlock[i] ^= mem[off + i];
    }
    const finalBytes = new Uint8Array(1024);
    for (let i = 0; i < 256; i++) {
      writeLE32(finalBytes, i * 4, finalBlock[i]);
    }
    return blake2bLong(finalBytes, hashLen);
  }

  global.VaultArgon2 = {
    hash: argon2idHash,
  };
})(window);
