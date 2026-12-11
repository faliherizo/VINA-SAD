package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * PostgreSQL : variables de session {@code telesoin.etablissement} et {@code telesoin.contournement}, lues par la
 * politique {@code cloisonnement_par_etablissement} (Liquibase 130, ADR-0090), et rôle applicatif endossé par
 * {@code set role}.
 *
 * <p>La RLS de PostgreSQL ne vise pas le propriétaire des tables : chaque emprunt endosse donc un rôle non
 * propriétaire, sans {@code BYPASSRLS}, sauf pour les migrations, qui gardent les droits du propriétaire.
 */
public final class ContexteSessionPostgres implements ContexteSession {

    private static final String POSER = "select set_config('role', ?, false), "
            + "set_config('telesoin.etablissement', ?, false), set_config('telesoin.contournement', ?, false)";

    /* Rôle PostgreSQL de session sans changement : celui de la connexion. */
    private static final String ROLE_DE_CONNEXION = "none";

    private final String roleApplicatif;

    /**
     * @param roleApplicatif rôle endossé par chaque connexion de l'application ({@code set role}) : non
     *                       propriétaire des tables et sans {@code BYPASSRLS}; vide, la connexion garde le rôle
     *                       de connexion, qui doit alors être ce rôle non propriétaire
     */
    public ContexteSessionPostgres(String roleApplicatif) {
        this.roleApplicatif = roleApplicatif == null || roleApplicatif.isBlank() ? ROLE_DE_CONNEXION
                : roleApplicatif.trim();
    }

    @Override
    public Sgbd sgbd() {
        return Sgbd.POSTGRESQL;
    }

    @Override
    public void ouvrir(Connection connexion, PorteeDeLaBase portee) throws SQLException {
        try (PreparedStatement instruction = connexion.prepareStatement(POSER)) {
            instruction.setString(1, portee.droitsDuProprietaire() ? ROLE_DE_CONNEXION : roleApplicatif);
            instruction.setString(2, portee.etablissement());
            instruction.setString(3, portee.contournement());
            instruction.execute();
        }
    }
}
