package com.example.cinimana.dto.commercial.response;

public record SalleSimpleDTO(
        String id,
        String nom,
        int capacite,
        String type,
        boolean actif) {
}
