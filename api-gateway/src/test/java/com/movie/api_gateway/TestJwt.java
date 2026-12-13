package com.movie.api_gateway;

import com.movie.api_gateway.util.JwtUtils;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.Key;
import java.util.Date;

public final class TestJwt {
    public static final String SECRET = "dGVzdC1zZWNyZXQtZm9yLWdhdGV3YXktdW5pdC10ZXN0cy0wMTIzNDU2Nzg5";
    public static final String OTHER_SECRET = "b3RoZXItc2VjcmV0LWZvci1nYXRld2F5LXVuaXQtdGVzdHMtOTg3NjU0MzIx";

    private TestJwt() {
    }

    public static JwtUtils jwtUtils() {
        JwtUtils utils = new JwtUtils();
        ReflectionTestUtils.setField(utils, "jwtSecret", SECRET);
        return utils;
    }

    public static String token(String userId, String username, String role) {
        return token(SECRET, userId, username, role, 60_000);
    }

    public static String token(String secret, String userId, String username, String role, long ttlMs) {
        Key key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setSubject(username)
                .claim("userId", userId)
                .claim("role", role)
                .setIssuedAt(new Date(now - 120_000))
                .setExpiration(new Date(now + ttlMs))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
