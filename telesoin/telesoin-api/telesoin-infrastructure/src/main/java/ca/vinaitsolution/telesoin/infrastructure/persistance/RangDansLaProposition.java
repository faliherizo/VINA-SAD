package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.io.Serializable;
import java.util.UUID;

/**
 * Clé composite d'un élément ou d'un résultat d'une proposition d'épuration (Liquibase 082) : la proposition et le rang
 * de l'élément, à partir de 1.
 */
public record RangDansLaProposition(UUID proposition, int rang) implements Serializable {
}
