package com.pataforma.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;

// validacion
@Component
public class JwtService {

    private final Algorithm algorithm;
    private final long horasExpiracion;

    public JwtService(@Value("${pataforma.jwt.secret}") String secret,
                      @Value("${pataforma.jwt.expiration-hours:8}") long horasExpiracion) {
        this.algorithm = Algorithm.HMAC256(secret);
        this.horasExpiracion = horasExpiracion;
    }

    public String generar(Long idUsuario, String roles) {
        Instant ahora = Instant.now();
        return JWT.create()
                .withClaim("id", idUsuario)
                .withClaim("roles", roles)
                .withIssuedAt(Date.from(ahora))
                .withExpiresAt(Date.from(ahora.plus(horasExpiracion, ChronoUnit.HOURS)))
                .sign(algorithm);
    }

    public DecodedJWT verificar(String token) throws JWTVerificationException {
        return JWT.require(algorithm).build().verify(token);
    }
}
