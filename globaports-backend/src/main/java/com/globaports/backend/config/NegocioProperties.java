package com.globaports.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.negocio")
public record NegocioProperties(
        @DefaultValue("0") BigDecimal porcentajeAdelantoProduccion,
        @DefaultValue("15") int diasValidezCotizacion) {
}
