// Pure-TypeScript local ZIP reader/writer supporting:
// - STORE (0) and DEFLATE (8)
// - Legacy ZipCrypto (PKZIP traditional encryption) decrypt & encrypt
// - WinZip AES-128 / AES-192 / AES-256 (method 99) decrypt via Web Crypto API
// Zero external dependencies required.

export interface ZipEntryInfo {
  index: number;
  name: string;
  isDirectory: boolean;
  compressedSize: number;
  uncompressedSize: number;
  encrypted: boolean;
  encryptionType: 'none' | 'zipcrypto' | 'aes';
  compressionMethod: number;
  actualCompressionMethod: number;
  aesStrength?: 1 | 2 | 3; // 1=128, 2=192, 3=256
  localHeaderOffset: number;
  flags: number;
  crc32: number;
}

export interface ParsedZip {
  bytes: Uint8Array;
  entries: ZipEntryInfo[];
  hasEncryptedEntries: boolean;
}

const CRC32_TABLE = new Uint32Array(256);
for (let i = 0; i < 256; i++) {
  let c = i;
  for (let k = 0; k < 8; k++) {
    c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  }
  CRC32_TABLE[i] = c >>> 0;
}

function crc32Byte(crc: number, b: number): number {
  return (CRC32_TABLE[(crc ^ b) & 0xff] ^ (crc >>> 8)) >>> 0;
}

export function computeCrc32(data: Uint8Array): number {
  let crc = 0xffffffff;
  for (let i = 0; i < data.length; i++) {
    crc = CRC32_TABLE[(crc ^ data[i]) & 0xff] ^ (crc >>> 8);
  }
  return (crc ^ 0xffffffff) >>> 0;
}

function readU16(bytes: Uint8Array, offset: number): number {
  return bytes[offset] | (bytes[offset + 1] << 8);
}

function readU32(bytes: Uint8Array, offset: number): number {
  return (
    (bytes[offset] |
      (bytes[offset + 1] << 8) |
      (bytes[offset + 2] << 16) |
      (bytes[offset + 3] << 24)) >>>
    0
  );
}

function writeU16(view: DataView, offset: number, val: number) {
  view.setUint16(offset, val & 0xffff, true);
}

function writeU32(view: DataView, offset: number, val: number) {
  view.setUint32(offset, val >>> 0, true);
}

function sanitizeEntryName(raw: string): string {
  // Prevent Zip Slip traversal paths
  const normalized = raw.replace(/\\/g, '/').replace(/^\/+/, '');
  const parts = normalized.split('/').filter((p) => p !== '' && p !== '.' && p !== '..');
  return parts.join('/') || 'extracted_file';
}

export function parseZipBuffer(buffer: ArrayBuffer): ParsedZip {
  const bytes = new Uint8Array(buffer);
  const decoder = new TextDecoder('utf-8', { fatal: false });

  // Locate End of Central Directory (0x06054b50)
  const minOffset = Math.max(0, bytes.length - 65557);
  let eocdOffset = -1;
  for (let i = bytes.length - 22; i >= minOffset; i--) {
    if (
      bytes[i] === 0x50 &&
      bytes[i + 1] === 0x4b &&
      bytes[i + 2] === 0x05 &&
      bytes[i + 3] === 0x06
    ) {
      eocdOffset = i;
      break;
    }
  }
  if (eocdOffset === -1) {
    throw new Error('NOT_A_ZIP');
  }

  const totalEntries = readU16(bytes, eocdOffset + 10);
  const cdOffset = readU32(bytes, eocdOffset + 16);

  const entries: ZipEntryInfo[] = [];
  let ptr = cdOffset;

  for (let i = 0; i < totalEntries; i++) {
    if (ptr + 46 > bytes.length) break;
    const sig = readU32(bytes, ptr);
    if (sig !== 0x02014b50) break;

    const flags = readU16(bytes, ptr + 8);
    const compressionMethod = readU16(bytes, ptr + 10);
    const crc32 = readU32(bytes, ptr + 16);
    const compressedSize = readU32(bytes, ptr + 20);
    const uncompressedSize = readU32(bytes, ptr + 24);
    const nameLen = readU16(bytes, ptr + 28);
    const extraLen = readU16(bytes, ptr + 30);
    const commentLen = readU16(bytes, ptr + 32);
    const localHeaderOffset = readU32(bytes, ptr + 42);

    const rawName = decoder.decode(bytes.subarray(ptr + 46, ptr + 46 + nameLen));
    const extra = bytes.subarray(ptr + 46 + nameLen, ptr + 46 + nameLen + extraLen);

    let encryptionType: 'none' | 'zipcrypto' | 'aes' = 'none';
    let actualCompressionMethod = compressionMethod;
    let aesStrength: 1 | 2 | 3 | undefined;

    if (compressionMethod === 99) {
      // Parse WinZip AES extra field (header id 0x9901)
      let exPtr = 0;
      while (exPtr + 4 <= extra.length) {
        const headerId = readU16(extra, exPtr);
        const dataSize = readU16(extra, exPtr + 2);
        if (headerId === 0x9901 && dataSize >= 7 && exPtr + 4 + dataSize <= extra.length) {
          const strengthByte = extra[exPtr + 8];
          aesStrength = strengthByte === 1 ? 1 : strengthByte === 2 ? 2 : 3;
          actualCompressionMethod = readU16(extra, exPtr + 9);
          encryptionType = 'aes';
          break;
        }
        exPtr += 4 + dataSize;
      }
      if (encryptionType === 'none') {
        encryptionType = 'aes';
        aesStrength = 3;
      }
    } else if ((flags & 0x1) !== 0) {
      encryptionType = 'zipcrypto';
    }

    const isDirectory = rawName.endsWith('/');
    entries.push({
      index: i,
      name: isDirectory ? rawName : sanitizeEntryName(rawName),
      isDirectory,
      compressedSize,
      uncompressedSize,
      encrypted: encryptionType !== 'none' && !isDirectory,
      encryptionType: isDirectory ? 'none' : encryptionType,
      compressionMethod,
      actualCompressionMethod,
      aesStrength,
      localHeaderOffset,
      flags,
      crc32,
    });

    ptr += 46 + nameLen + extraLen + commentLen;
  }

  return {
    bytes,
    entries,
    hasEncryptedEntries: entries.some((e) => e.encrypted),
  };
}

// --- ZipCrypto stream cipher ---
class ZipCryptoState {
  private k0 = 0x12345678;
  private k1 = 0x23456789;
  private k2 = 0x34567890;

  constructor(passwordBytes: Uint8Array) {
    for (let i = 0; i < passwordBytes.length; i++) {
      this.updateKeys(passwordBytes[i]);
    }
  }

  private updateKeys(b: number) {
    this.k0 = crc32Byte(this.k0, b);
    this.k1 = Math.imul((this.k1 + (this.k0 & 0xff)) >>> 0, 134775813) + 1;
    this.k1 >>>= 0;
    this.k2 = crc32Byte(this.k2, (this.k1 >>> 24) & 0xff);
  }

  private decryptByteKey(): number {
    const temp = (this.k2 | 2) & 0xffff;
    return ((Math.imul(temp, temp ^ 1) >>> 8) & 0xff) >>> 0;
  }

  decrypt(data: Uint8Array): Uint8Array {
    const out = new Uint8Array(data.length);
    for (let i = 0; i < data.length; i++) {
      const c = data[i] ^ this.decryptByteKey();
      this.updateKeys(c);
      out[i] = c;
    }
    return out;
  }

  encrypt(data: Uint8Array): Uint8Array {
    const out = new Uint8Array(data.length);
    for (let i = 0; i < data.length; i++) {
      const t = this.decryptByteKey();
      this.updateKeys(data[i]);
      out[i] = data[i] ^ t;
    }
    return out;
  }
}

async function inflateRaw(compressed: Uint8Array): Promise<Uint8Array> {
  if (typeof DecompressionStream !== 'undefined') {
    const stream = new DecompressionStream('deflate-raw');
    const writer = stream.writable.getWriter();
    const slice = compressed.slice();
    writer.write(slice).catch(() => undefined);
    writer.close().catch(() => undefined);
    const ab = await new Response(stream.readable).arrayBuffer();
    return new Uint8Array(ab);
  }
  throw new Error('UNSUPPORTED_DEFLATE');
}

async function deflateRaw(data: Uint8Array): Promise<Uint8Array> {
  if (typeof CompressionStream !== 'undefined') {
    const stream = new CompressionStream('deflate-raw');
    const writer = stream.writable.getWriter();
    const slice = data.slice();
    writer.write(slice).catch(() => undefined);
    writer.close().catch(() => undefined);
    const ab = await new Response(stream.readable).arrayBuffer();
    return new Uint8Array(ab);
  }
  // Fallback: caller can store uncompressed
  throw new Error('UNSUPPORTED_DEFLATE');
}

function getLocalDataSlice(bytes: Uint8Array, entry: ZipEntryInfo): Uint8Array {
  const off = entry.localHeaderOffset;
  if (off + 30 > bytes.length || readU32(bytes, off) !== 0x04034b50) {
    throw new Error('CORRUPT_ZIP');
  }
  const nameLen = readU16(bytes, off + 26);
  const extraLen = readU16(bytes, off + 28);
  const dataStart = off + 30 + nameLen + extraLen;
  const dataEnd = dataStart + entry.compressedSize;
  if (dataEnd > bytes.length) {
    throw new Error('CORRUPT_ZIP');
  }
  return bytes.subarray(dataStart, dataEnd);
}

// WinZip AES CTR decryption (counter is 128-bit little-endian starting at 1)
async function decryptWinZipAes(
  payload: Uint8Array,
  password: string,
  strength: 1 | 2 | 3
): Promise<Uint8Array> {
  const keyLen = strength === 1 ? 16 : strength === 2 ? 24 : 32;
  const saltLen = keyLen / 2;
  const headerLen = saltLen + 2; // salt + 2-byte password verifier
  if (payload.length < headerLen + 10) {
    throw new Error('CORRUPT_ZIP');
  }

  const salt = payload.subarray(0, saltLen);
  const verifier = payload.subarray(saltLen, headerLen);
  const cipherText = payload.subarray(headerLen, payload.length - 10);
  const expectedMac = payload.subarray(payload.length - 10);

  const enc = new TextEncoder();
  const baseKey = await crypto.subtle.importKey(
    'raw',
    enc.encode(password),
    { name: 'PBKDF2' },
    false,
    ['deriveBits']
  );

  const derivedBits = await crypto.subtle.deriveBits(
    {
      name: 'PBKDF2',
      salt: salt.slice(),
      iterations: 1000,
      hash: 'SHA-1',
    },
    baseKey,
    (keyLen * 2 + 2) * 8
  );

  const derived = new Uint8Array(derivedBits);
  const aesKeyBytes = derived.subarray(0, keyLen);
  const macKeyBytes = derived.subarray(keyLen, keyLen * 2);
  const pwdCheck = derived.subarray(keyLen * 2, keyLen * 2 + 2);

  if (pwdCheck[0] !== verifier[0] || pwdCheck[1] !== verifier[1]) {
    throw new Error('WRONG_PASSWORD');
  }

  // Verify HMAC-SHA1 (first 10 bytes)
  const hmacKey = await crypto.subtle.importKey(
    'raw',
    macKeyBytes.slice(),
    { name: 'HMAC', hash: 'SHA-1' },
    false,
    ['sign']
  );
  const macFull = new Uint8Array(await crypto.subtle.sign('HMAC', hmacKey, cipherText.slice()));
  for (let i = 0; i < 10; i++) {
    if (macFull[i] !== expectedMac[i]) {
      throw new Error('WRONG_PASSWORD');
    }
  }

  // WinZip AES uses AES-ECB(little-endian 128-bit counter starting at 1) XOR ciphertext.
  // Emulate AES-ECB per 16-byte block using Web Crypto AES-CBC with zero IV on each counter block.
  const cbcKey = await crypto.subtle.importKey(
    'raw',
    aesKeyBytes.slice(),
    { name: 'AES-CBC' },
    false,
    ['encrypt']
  );

  const out = new Uint8Array(cipherText.length);
  const counter = new Uint8Array(16);
  const zeroIv = new Uint8Array(16);
  let blockIndex = 1;

  for (let offset = 0; offset < cipherText.length; offset += 16) {
    // Little-endian counter increment
    let c = blockIndex;
    for (let k = 0; k < 16; k++) {
      counter[k] = c & 0xff;
      c = Math.floor(c / 256);
    }
    const encryptedBlock = new Uint8Array(
      await crypto.subtle.encrypt({ name: 'AES-CBC', iv: zeroIv }, cbcKey, counter)
    );
    const take = Math.min(16, cipherText.length - offset);
    for (let j = 0; j < take; j++) {
      out[offset + j] = cipherText[offset + j] ^ encryptedBlock[j];
    }
    blockIndex++;
  }

  return out;
}

export async function extractZipEntry(
  zip: ParsedZip,
  entry: ZipEntryInfo,
  password: string
): Promise<Uint8Array> {
  if (entry.isDirectory) return new Uint8Array(0);
  const rawPayload = getLocalDataSlice(zip.bytes, entry);
  let compressedData = rawPayload;

  if (entry.encryptionType === 'aes') {
    if (!password) throw new Error('PASSWORD_REQUIRED');
    compressedData = await decryptWinZipAes(rawPayload, password, entry.aesStrength || 3);
  } else if (entry.encryptionType === 'zipcrypto') {
    if (!password) throw new Error('PASSWORD_REQUIRED');
    if (rawPayload.length < 12) throw new Error('CORRUPT_ZIP');
    const pwdBytes = new TextEncoder().encode(password);
    const state = new ZipCryptoState(pwdBytes);
    const decryptedAll = state.decrypt(rawPayload);
    const checkByte = decryptedAll[11];
    const hasDataDescriptor = (entry.flags & 0x08) !== 0;
    const expectedCheck = hasDataDescriptor
      ? (readU16(zip.bytes, entry.localHeaderOffset + 10) >>> 8) & 0xff
      : (entry.crc32 >>> 24) & 0xff;
    if (checkByte !== expectedCheck) {
      // Try strict CRC check later even if descriptor modtime differs
      if (!hasDataDescriptor) {
        throw new Error('WRONG_PASSWORD');
      }
    }
    compressedData = decryptedAll.subarray(12);
  }

  let plain: Uint8Array;
  if (entry.actualCompressionMethod === 0) {
    plain = compressedData;
  } else if (entry.actualCompressionMethod === 8) {
    try {
      plain = await inflateRaw(compressedData);
    } catch {
      if (entry.encrypted) throw new Error('WRONG_PASSWORD');
      throw new Error('DECOMPRESS_FAILED');
    }
  } else {
    throw new Error(`UNSUPPORTED_METHOD_${entry.actualCompressionMethod}`);
  }

  if (entry.encryptionType !== 'aes' && entry.crc32 !== 0) {
    const actualCrc = computeCrc32(plain);
    if (actualCrc !== entry.crc32) {
      throw new Error(entry.encrypted ? 'WRONG_PASSWORD' : 'CRC_MISMATCH');
    }
  }

  return plain;
}

export async function createZipArchive(
  files: Array<{ name: string; data: Uint8Array }>,
  password?: string
): Promise<Blob> {
  const enc = new TextEncoder();
  const hasPassword = Boolean(password && password.length > 0);
  const pwdBytes = hasPassword ? enc.encode(password) : null;

  const localParts: Uint8Array[] = [];
  const centralParts: Uint8Array[] = [];
  let offset = 0;

  for (const file of files) {
    const nameBytes = enc.encode(sanitizeEntryName(file.name));
    const crc = computeCrc32(file.data);

    let method = 8;
    let bodyBytes: Uint8Array;
    try {
      const deflated = await deflateRaw(file.data);
      if (deflated.length < file.data.length) {
        bodyBytes = deflated;
      } else {
        method = 0;
        bodyBytes = file.data;
      }
    } catch {
      method = 0;
      bodyBytes = file.data;
    }

    let flags = 0x0800; // UTF-8 filename flag
    let finalPayload = bodyBytes;
    if (pwdBytes) {
      flags |= 0x0001; // Encrypted (ZipCrypto)
      const state = new ZipCryptoState(pwdBytes);
      const header = new Uint8Array(12);
      crypto.getRandomValues(header.subarray(0, 11));
      header[11] = (crc >>> 24) & 0xff;
      const encHeader = state.encrypt(header);
      const encBody = state.encrypt(bodyBytes);
      finalPayload = new Uint8Array(encHeader.length + encBody.length);
      finalPayload.set(encHeader, 0);
      finalPayload.set(encBody, encHeader.length);
    }

    // Local File Header (30 bytes + name)
    const lfh = new Uint8Array(30 + nameBytes.length);
    const lfhView = new DataView(lfh.buffer);
    writeU32(lfhView, 0, 0x04034b50);
    writeU16(lfhView, 4, 20);
    writeU16(lfhView, 6, flags);
    writeU16(lfhView, 8, method);
    writeU16(lfhView, 10, 0);
    writeU16(lfhView, 12, 0x5421);
    writeU32(lfhView, 14, crc);
    writeU32(lfhView, 18, finalPayload.length);
    writeU32(lfhView, 22, file.data.length);
    writeU16(lfhView, 26, nameBytes.length);
    writeU16(lfhView, 28, 0);
    lfh.set(nameBytes, 30);

    // Central Directory Header (46 bytes + name)
    const cdh = new Uint8Array(46 + nameBytes.length);
    const cdhView = new DataView(cdh.buffer);
    writeU32(cdhView, 0, 0x02014b50);
    writeU16(cdhView, 4, 20);
    writeU16(cdhView, 6, 20);
    writeU16(cdhView, 8, flags);
    writeU16(cdhView, 10, method);
    writeU16(cdhView, 12, 0);
    writeU16(cdhView, 14, 0x5421);
    writeU32(cdhView, 16, crc);
    writeU32(cdhView, 20, finalPayload.length);
    writeU32(cdhView, 24, file.data.length);
    writeU16(cdhView, 28, nameBytes.length);
    writeU16(cdhView, 30, 0);
    writeU16(cdhView, 32, 0);
    writeU16(cdhView, 34, 0);
    writeU16(cdhView, 36, 0);
    writeU32(cdhView, 38, 0);
    writeU32(cdhView, 42, offset);
    cdh.set(nameBytes, 46);

    localParts.push(lfh, finalPayload);
    centralParts.push(cdh);
    offset += lfh.length + finalPayload.length;
  }

  const cdStart = offset;
  let cdSize = 0;
  for (const cp of centralParts) cdSize += cp.length;

  const eocd = new Uint8Array(22);
  const eocdView = new DataView(eocd.buffer);
  writeU32(eocdView, 0, 0x06054b50);
  writeU16(eocdView, 4, 0);
  writeU16(eocdView, 6, 0);
  writeU16(eocdView, 8, files.length);
  writeU16(eocdView, 10, files.length);
  writeU32(eocdView, 12, cdSize);
  writeU32(eocdView, 16, cdStart);
  writeU16(eocdView, 20, 0);

  const blobParts: BlobPart[] = [...localParts, ...centralParts, eocd].map(
    (part) => part.buffer.slice(part.byteOffset, part.byteOffset + part.byteLength) as ArrayBuffer
  );
  return new Blob(blobParts, { type: 'application/zip' });
}
