"""Print SHA-256 of the signing certificate(s) in an APK's v2/v3 signature block (read-only)."""
import hashlib, struct, sys

def lp(buf, off):
    n = struct.unpack_from('<I', buf, off)[0]
    return buf[off+4:off+4+n], off+4+n

def certs(path):
    data = open(path, 'rb').read()
    eocd = data.rfind(b'PK\x05\x06')
    cd_off = struct.unpack_from('<I', data, eocd+16)[0]
    assert data[cd_off-16:cd_off] == b'APK Sig Block 42', 'no signing block'
    size = struct.unpack_from('<Q', data, cd_off-24)[0]
    start = cd_off - size - 8
    pairs = data[start+8:cd_off-24]
    off, out = 0, {}
    while off < len(pairs):
        ln = struct.unpack_from('<Q', pairs, off)[0]
        bid = struct.unpack_from('<I', pairs, off+8)[0]
        val = pairs[off+12:off+8+ln]
        off += 8 + ln
        if bid in (0x7109871a, 0xf05368c0):
            signers, _ = lp(val, 0)
            so = 0
            while so < len(signers):
                signer, so = lp(signers, so)
                signed, _ = lp(signer, 0)
                _, o = lp(signed, 0)        # digests
                cs, _ = lp(signed, o)       # certificates
                co = 0
                while co < len(cs):
                    c, co = lp(cs, co)
                    out.setdefault(hex(bid), []).append(hashlib.sha256(c).hexdigest())
    return out

for p in sys.argv[1:]:
    print(p, certs(p))
