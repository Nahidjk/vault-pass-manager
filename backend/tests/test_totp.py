from app.crypto_utils import generate_totp


def test_totp_rfc6238_vector():
    # RFC 6238 Appendix B SHA-1 test secret: "12345678901234567890" -> Base32: GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ
    secret_b32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    # Timestamp 59 -> RFC 6238 8-digit = 94287082 -> 6-digit = 287082
    code, remaining = generate_totp(secret_b32, timestamp=59, period=30, digits=6)
    assert code == "287082"
    assert remaining == 1

    # Timestamp 1111111109 -> RFC 6238 8-digit = 07081804 -> 6-digit = 081804
    code2, remaining2 = generate_totp(secret_b32, timestamp=1111111109, period=30, digits=6)
    assert code2 == "081804"
    assert remaining2 == 21


def test_totp_handles_spaces_and_lowercase():
    code1, _ = generate_totp("jbsw y3dp ehp k3pxp", timestamp=1700000000)
    code2, _ = generate_totp("JBSWY3DPEHPK3PXP", timestamp=1700000000)
    assert code1 == code2
    assert len(code1) == 6
    assert code1.isdigit()
