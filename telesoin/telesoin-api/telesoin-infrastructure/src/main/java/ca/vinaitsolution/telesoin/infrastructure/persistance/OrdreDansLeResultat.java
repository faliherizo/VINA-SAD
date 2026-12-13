package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.io.Serializable;
import java.util.UUID;

/**
 * Clé composite d'un élément effacé par un résultat d'épuration (Liquibase 131) : la proposition, le rang du résultat
 * et l'ordre de l'élément effacé, à partir de 1.
 */
public record OrdreDansLeResultat(UUID proposition, int rang, int ordre) implements Serializable {
}
