package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Objects;

/**
 * Ce qu'une connexion à la base a le droit de voir : rien, un établissement, ou tout, pour un motif nommé.
 *
 * <p>Traduite par le {@link ContexteSession} du SGBD en deux valeurs de session ({@code telesoin.etablissement},
 * {@code telesoin.contournement}) que lisent les politiques de sécurité au niveau des lignes (Liquibase 130 sur
 * PostgreSQL, ADR-0090; 270 sur SQL Server, ADR-0223).
 */
public sealed interface PorteeDeLaBase {

    /** Valeur de {@code telesoin.etablissement} : code de l'établissement, ou vide. */
    String etablissement();

    /** Valeur de {@code telesoin.contournement} : motif nommé, ou vide. */
    String contournement();

    /** Vrai si la connexion garde les droits du propriétaire du schéma (migrations). */
    default boolean droitsDuProprietaire() {
        return false;
    }

    /** Aucun établissement : les tables cloisonnées ne rendent rien et refusent toute écriture. */
    record Aucune() implements PorteeDeLaBase {
        @Override
        public String etablissement() {
            return "";
        }

        @Override
        public String contournement() {
            return "";
        }
    }

    /** Un seul établissement : ses lignes, et les lignes communes à la plateforme. */
    record UnEtablissement(IdentifiantEtablissement code) implements PorteeDeLaBase {
        public UnEtablissement {
            Objects.requireNonNull(code, "établissement");
        }

        @Override
        public String etablissement() {
            return code.code();
        }

        @Override
        public String contournement() {
            return "";
        }
    }

    /** Hors cloisonnement, pour un motif de l'inventaire. */
    record HorsCloisonnement(MotifDeContournement motif) implements PorteeDeLaBase {
        public HorsCloisonnement {
            Objects.requireNonNull(motif, "motif");
        }

        @Override
        public String etablissement() {
            return "";
        }

        @Override
        public String contournement() {
            return motif.valeur();
        }

        @Override
        public boolean droitsDuProprietaire() {
            return motif.droitsDuProprietaire();
        }
    }
}
